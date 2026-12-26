package com.bd2germany.app.data.reminders

import android.content.Context
import com.bd2germany.app.domain.ReminderPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/** [done] holds the lead days (30, 14, 7, 1) already announced. */
data class Reminder(val key: String, val title: String, val date: LocalDate, val done: Set<Int> = emptySet())

/** Deadline reminders, stored on the phone. Plain preferences, so the alarm receiver can read them at once. */
class ReminderRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("deadline_reminders", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val reminders: StateFlow<List<Reminder>> = state

    @Synchronized
    fun toggle(key: String, title: String, date: LocalDate, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val on = state.value.none { it.key == key }
        write(if (on) state.value + Reminder(key, title, date, ReminderPlan.past(date, now)) else state.value.filterNot { it.key == key })
        return on
    }

    /** Returns the reminders to show now, marks them as announced and drops deadlines that have passed. */
    @Synchronized
    fun takeDue(now: LocalDateTime = LocalDateTime.now()): List<Reminder> {
        val current = state.value.filter { it.date >= now.toLocalDate() }
        val due = current.filter { ReminderPlan.isDue(it.date, it.done, now) }
        if (due.isNotEmpty() || current.size != state.value.size) {
            write(current.map { it.copy(done = it.done + ReminderPlan.past(it.date, now)) })
        }
        return due
    }

    private fun read(): List<Reminder> = runCatching {
        val arr = JSONArray(prefs.getString(KEY, null) ?: return emptyList())
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val done = o.getJSONArray("done")
            Reminder(o.getString("key"), o.getString("title"), LocalDate.parse(o.getString("date")), List(done.length()) { done.getInt(it) }.toSet())
        }
    }.getOrDefault(emptyList())

    private fun write(list: List<Reminder>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("key", it.key).put("title", it.title).put("date", it.date.toString()).put("done", JSONArray(it.done.toList()))) }
        prefs.edit().putString(KEY, arr.toString()).apply()
        state.value = list
    }

    private companion object {
        const val KEY = "reminders_json"
    }
}
