package com.bd2germany.app.data.guides

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bd2germany.app.data.account.StringSetStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.checklistStore: DataStore<Preferences> by preferencesDataStore(name = "checklist")

/** Remembers which checklist items the student has ticked. */
class ChecklistRepository(context: Context) {
    private val store = context.applicationContext.checklistStore
    val synced = StringSetStore("checklist", store, DONE)

    val done: Flow<Set<String>> = store.data.map { it[DONE] ?: emptySet() }

    suspend fun toggle(id: String) {
        store.edit {
            val current = it[DONE] ?: emptySet()
            it[DONE] = if (id in current) current - id else current + id
        }
    }

    private companion object {
        val DONE = stringSetPreferencesKey("done")
    }
}
