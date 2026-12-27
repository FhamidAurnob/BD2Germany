package com.bd2germany.app.data.account

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.bd2germany.app.domain.SyncRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray

/** Syncs a set of ids kept in a DataStore, as a JSON list like the website's. */
class StringSetStore(override val key: String, private val store: DataStore<Preferences>, private val pref: Preferences.Key<Set<String>>) : SyncedStore {
    override val json: Flow<String?> = store.data.map { it.json() }.distinctUntilChanged()

    override suspend fun swap(expected: String?, new: String?): Boolean {
        var ok = false
        store.edit {
            ok = SyncRules.canonical(it.json()) == SyncRules.canonical(expected)
            if (ok) if (new == null) it.remove(pref) else it[pref] = SyncRules.strings(new).toSet()
        }
        return ok
    }

    private fun Preferences.json(): String? = this[pref]?.let { JSONArray(it.sorted()).toString() }
}

/** Syncs a JSON text kept in a DataStore. */
class JsonStore(override val key: String, private val store: DataStore<Preferences>, private val pref: Preferences.Key<String>) : SyncedStore {
    override val json: Flow<String?> = store.data.map { it[pref]?.ifBlank { null } }.distinctUntilChanged()

    override suspend fun swap(expected: String?, new: String?): Boolean {
        var ok = false
        store.edit {
            ok = SyncRules.canonical(it[pref]?.ifBlank { null }) == SyncRules.canonical(expected)
            if (ok) if (new == null) it.remove(pref) else it[pref] = new
        }
        return ok
    }
}
