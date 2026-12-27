package com.bd2germany.app.data.account

import android.content.Context
import org.json.JSONObject

/** Remembers which account this phone's data belongs to and what was last synced. */
interface SyncMeta {
    data class State(
        val uid: String,
        /** Time of the account's copy we last had, per key. */
        val seen: Map<String, Long> = emptyMap(),
        /** What this phone held at that moment, per key (SyncRules.canonical). */
        val base: Map<String, String> = emptyMap(),
    )

    fun load(): State?
    fun save(state: State?)
}

class PrefsSyncMeta(context: Context) : SyncMeta {
    private val prefs = context.applicationContext.getSharedPreferences("account_sync", Context.MODE_PRIVATE)
    private var cache: SyncMeta.State? = read()

    @Synchronized
    override fun load() = cache

    @Synchronized
    override fun save(state: SyncMeta.State?) {
        cache = state
        val edit = prefs.edit()
        if (state == null) edit.clear() else edit.putString(KEY, JSONObject().put("uid", state.uid).put("seen", JSONObject(state.seen)).put("base", JSONObject(state.base)).toString())
        edit.apply()
    }

    private fun read(): SyncMeta.State? = runCatching {
        val o = JSONObject(prefs.getString(KEY, null) ?: return null)
        val seen = o.getJSONObject("seen")
        val base = o.getJSONObject("base")
        SyncMeta.State(o.getString("uid"), seen.keys().asSequence().associateWith { seen.getLong(it) }, base.keys().asSequence().associateWith { base.getString(it) })
    }.getOrNull()

    private companion object {
        const val KEY = "state"
    }
}
