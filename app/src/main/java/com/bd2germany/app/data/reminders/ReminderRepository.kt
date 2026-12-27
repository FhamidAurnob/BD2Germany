package com.bd2germany.app.data.reminders

import android.content.Context
import com.bd2germany.app.data.account.SyncedStore
import com.bd2germany.app.domain.ReminderPlan
import com.bd2germany.app.domain.SyncRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * A deadline the student wants to hear about, or a reminder they wrote themselves ([isOwn]).
 * [done] holds the lead days (30, 14, 7, 1) already announced on this phone; it is not synced.
 */
data class Reminder(
    val key: String,
    val title: String,
    val date: LocalDate,
    val done: Set<Int> = emptySet(),
    /** How to apply and where, for reminder emails and calendar files. */
    val via: String? = null,
    val url: String = "",
    /** The date is carried over from last year, not confirmed for this intake. */
    val expected: Boolean = false,
) {
    val isOwn: Boolean get() = key.startsWith(OWN)

    companion object {
        const val OWN = "own|"
    }
}

/** Reminders, stored on the phone. Plain preferences, so the alarm receiver can read them at once. */
class ReminderRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("deadline_reminders", Context.MODE_PRIVATE)

    /** Null while the student has never set a reminder of that kind, which syncing treats differently from an empty list. */
    private data class Lists(val deadlines: List<Reminder>?, val own: List<Reminder>?) {
        val all: List<Reminder> get() = deadlines.orEmpty() + own.orEmpty()
    }

    private var lists = Lists(read(KEY), read(OWN_KEY))
    private val state = MutableStateFlow(lists.all)
    val reminders: StateFlow<List<Reminder>> = state

    /** The website keeps both kinds apart, so they are two entries in the account. */
    val synced: List<SyncedStore> = listOf(Synced("deadlineReminders", own = false), Synced("reminders", own = true))

    /** Turns [reminder] on or off and returns whether it is on now. */
    @Synchronized
    fun toggle(reminder: Reminder, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val on = lists.all.none { it.key == reminder.key }
        val change: (List<Reminder>?) -> List<Reminder> = { old ->
            if (on) old.orEmpty() + reminder.copy(done = ReminderPlan.past(reminder.date, now)) else old.orEmpty().filterNot { it.key == reminder.key }
        }
        write(if (reminder.isOwn) lists.copy(own = change(lists.own)) else lists.copy(deadlines = change(lists.deadlines)))
        return on
    }

    fun addOwn(text: String, date: LocalDate) = toggle(Reminder("${Reminder.OWN}${System.currentTimeMillis()}", text, date))

    /** Returns the reminders to show now and marks them as announced. */
    @Synchronized
    fun takeDue(now: LocalDateTime = LocalDateTime.now()): List<Reminder> {
        val due = lists.all.filter { ReminderPlan.isDue(it.date, it.done, now) }
        if (due.isNotEmpty()) {
            val mark: (Reminder) -> Reminder = { it.copy(done = it.done + ReminderPlan.past(it.date, now)) }
            write(Lists(lists.deadlines?.map(mark), lists.own?.map(mark)))
        }
        return due
    }

    private inner class Synced(override val key: String, private val own: Boolean) : SyncedStore {
        override val json: Flow<String?> = state.map { current() }.distinctUntilChanged()

        private fun current(): String? = synchronized(this@ReminderRepository) { (if (own) lists.own else lists.deadlines)?.let { toSync(it) } }

        override suspend fun swap(expected: String?, new: String?): Boolean = synchronized(this@ReminderRepository) {
            if (SyncRules.canonical(current()) != SyncRules.canonical(expected)) return@synchronized false
            val now = LocalDateTime.now()
            val known = lists.all.associateBy { it.key }
            val list = new?.let { fromSync(it) }?.map { r ->
                // Alerts whose day has passed already don't go off when a reminder arrives from another device.
                r.copy(done = known[r.key]?.takeIf { it.date == r.date }?.done ?: ReminderPlan.past(r.date, now))
            }
            write(if (own) lists.copy(own = list) else lists.copy(deadlines = list))
            true
        }
    }

    private fun read(pref: String): List<Reminder>? = prefs.getString(pref, null)?.let { text ->
        objects(text).mapNotNull { o ->
            runCatching {
                val done = o.optJSONArray("done") ?: JSONArray()
                parse(o).copy(done = List(done.length()) { done.getInt(it) }.toSet())
            }.getOrNull()
        }
    }

    private fun write(new: Lists) {
        fun text(list: List<Reminder>?) = list?.let { l -> JSONArray(l.map { toJson(it).put("done", JSONArray(it.done.sorted())) }).toString() }
        prefs.edit().putString(KEY, text(new.deadlines)).putString(OWN_KEY, text(new.own)).apply()
        lists = new
        state.value = new.all
    }

    internal companion object {
        private const val KEY = "reminders_json"
        private const val OWN_KEY = "own_reminders_json"

        // Up to version 0.5.5 the app wrote "id|Winter 2027|date"; the website and reminder emails use "id|Winter2027|date".
        private val OLD_KEY = Regex("""\|(Winter|Summer) (\d{4})\|""")

        private fun objects(text: String): List<JSONObject> = runCatching { JSONArray(text).let { a -> List(a.length()) { a.optJSONObject(it) } } }.getOrDefault(emptyList()).filterNotNull()

        private fun parse(o: JSONObject) = Reminder(
            key = o.getString("key").replace(OLD_KEY, "|$1$2|"),
            title = o.getString("title"),
            date = LocalDate.parse(o.getString("date")),
            via = if (o.isNull("via")) null else o.getString("via"),
            url = o.optString("url"),
            expected = o.optBoolean("expected"),
        )

        private fun toJson(r: Reminder): JSONObject = JSONObject().put("key", r.key).put("title", r.title).put("date", r.date.toString())
            .put("via", r.via ?: JSONObject.NULL).put("url", r.url).put("expected", r.expected)

        /** The website's format: a deadline as above, an own reminder as { id, text, date }. */
        fun toSync(list: List<Reminder>): String = JSONArray(
            list.map { if (it.isOwn) JSONObject().put("id", it.key.removePrefix(Reminder.OWN)).put("text", it.title).put("date", it.date.toString()) else toJson(it) },
        ).toString()

        fun fromSync(json: String): List<Reminder> = objects(json).mapNotNull { o ->
            runCatching {
                if (o.has("id")) Reminder(Reminder.OWN + o.getString("id"), o.getString("text"), LocalDate.parse(o.getString("date"))) else parse(o)
            }.getOrNull()
        }
    }
}
