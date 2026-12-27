package com.bd2germany.app.domain

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Combines what this phone has with what the account has. Same rules as docs/js/sync.js on the website,
 * so both must change together. Values are JSON texts, stored the way the website stores them.
 */
object SyncRules {
    /** Everything that follows the student to other devices. Keep in step with firebase/firestore.rules. */
    val KEYS = listOf("saved", "apps", "checklist", "profile", "reminders", "deadlineReminders", "germanGrade")

    data class Remote(val json: String, val at: Long)

    /** [write]: send [json] to the account. [keep]: store [json] on this phone. */
    data class Decision(val json: String?, val write: Boolean, val keep: Boolean)

    /** [seen] is the time of the account's copy we last synced; [dirty] means changed here since then. */
    fun resolve(key: String, remote: Remote?, local: String?, seen: Long?, dirty: Boolean): Decision = when {
        remote == null -> Decision(local, write = local != null, keep = false)
        remote.at == seen -> Decision(local, write = dirty && local != null, keep = false)
        !dirty || local == null -> Decision(remote.json, write = false, keep = true)
        else -> Decision(merge(key, remote.json, local), write = true, keep = true)
    }

    /**
     * Used only when both sides changed. Nothing a student added is dropped: lists are joined,
     * and where both have the same entry this phone's version is kept.
     */
    fun merge(key: String, remote: String, local: String): String = when (key) {
        "saved", "checklist" -> JSONArray((strings(remote) + strings(local)).distinct()).toString()
        "apps", "reminders" -> join("id", remote, local)
        "deadlineReminders" -> join("key", remote, local)
        "profile" -> {
            val both = JSONObject(remote)
            val mine = JSONObject(local)
            mine.keys().forEach { both.put(it, mine.get(it)) }
            both.toString()
        }
        else -> local
    }

    fun strings(json: String): List<String> = JSONArray(json).let { a -> List(a.length()) { a.getString(it) } }

    private fun join(field: String, remote: String, local: String): String {
        val byId = LinkedHashMap<String, JSONObject>()
        for (text in listOf(remote, local)) {
            val list = JSONArray(text)
            for (i in 0 until list.length()) list.optJSONObject(i)?.let { byId[it.optString(field)] = it }
        }
        return JSONArray(byId.values).toString()
    }

    /** The same text for the same content, whatever the order of fields or of a list of ids. */
    fun canonical(json: String?): String? = json?.let { write(JSONTokener(it).nextValue()) }

    private fun write(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { "${JSONObject.quote(it)}:${write(value.get(it))}" }
        is JSONArray -> {
            val items = List(value.length()) { value.get(it) }
            val texts = items.map { write(it) }
            (if (items.all { it is String }) texts.sorted() else texts).joinToString(",", "[", "]")
        }
        is Number -> JSONObject.numberToString(value)
        is String -> JSONObject.quote(value)
        else -> value.toString()
    }
}
