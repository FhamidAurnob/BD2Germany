package com.bd2germany.app.data.account

import android.util.Log
import com.bd2germany.app.domain.SyncRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

enum class SyncStatus { Idle, Saving, Saved, Offline }

/**
 * Keeps the student's saved data the same on this phone and in their account.
 *
 * For each key, [SyncMeta.State] remembers the account copy we last had ("seen") and what the phone held then
 * ("base"). A key whose value differs from its base was changed here, also if the app was closed right after.
 */
class AccountSync(
    private val stores: List<SyncedStore>,
    private val meta: SyncMeta,
    private val cloud: AccountCloud,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var uid: String? = null
    private var watching: Job? = null
    private var lastPull = 0L

    private val _status = MutableStateFlow(SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status

    /** Call whenever the signed-in account changes; null when nobody is signed in. */
    fun onUser(newUid: String?) {
        if (newUid == uid) return
        uid = newUid
        watching?.cancel()
        watching = null
        _status.value = SyncStatus.Idle
        if (newUid != null) watching = scope.launch { start(newUid) }
    }

    @OptIn(FlowPreview::class)
    private suspend fun start(id: String) {
        mutex.withLock {
            val known = meta.load()
            // Another person's synced data must not flow into this account.
            if (known != null && known.uid != id) clearPhone()
            if (known?.uid != id) meta.save(SyncMeta.State(id))
        }
        sync(pull = true)
        merge(*stores.map { it.json }.toTypedArray()).debounce(EDIT_PAUSE_MS).collect { sync(pull = false) }
    }

    /** Looks for changes from other devices when the student comes back to the app. */
    fun onForeground() {
        if (uid != null && clock() - lastPull > PULL_EVERY_MS) scope.launch { sync(pull = true) }
    }

    /** [pull]: also look for changes from other devices. Returns true when everything is saved in the account. */
    suspend fun sync(pull: Boolean): Boolean = mutex.withLock {
        val id = uid ?: return@withLock false
        if (meta.load()?.uid != id) return@withLock false
        try {
            var todo = stores.filter { isDirty(it) }
            if (pull) {
                _status.value = SyncStatus.Saving
                lastPull = clock()
                val times = withTimeout(TIMEOUT_MS) { cloud.times(id) }
                val seen = state().seen
                todo = stores.filter { it in todo || (it.key in times && times[it.key] != seen[it.key]) }
            }
            if (todo.isEmpty() && !pull) return@withLock true
            _status.value = SyncStatus.Saving
            for (store in todo) {
                try {
                    withTimeout(TIMEOUT_MS) { syncKey(id, store) }
                } catch (e: RefusedException) {
                    // One key that the published rules don't know yet must not hold up the others.
                    Log.w(TAG, "Sync refused for ${store.key}", e)
                }
            }
            _status.value = SyncStatus.Saved
            stores.none { isDirty(it) }
        } catch (e: Exception) {
            if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
            Log.w(TAG, "Sync failed", e)
            _status.value = SyncStatus.Offline
            false
        }
    }

    private fun state() = checkNotNull(meta.load())

    private suspend fun isDirty(store: SyncedStore) = isDirty(store.key, store.json.first())

    private fun isDirty(key: String, local: String?) = local != null && SyncRules.canonical(local) != state().base[key]

    private suspend fun syncKey(id: String, store: SyncedStore) {
        val key = store.key
        val local = store.json.first()
        val dirty = isDirty(key, local)
        // If the phone's copy is gone, forget what we had seen, so the account's copy comes back.
        val seen = state().seen[key].takeIf { local != null }
        var decision: SyncRules.Decision? = null
        var at: Long? = null
        cloud.update(id, key) { remote ->
            at = remote?.at
            SyncRules.resolve(key, remote, local, seen, dirty).also { decision = it }.let { if (it.write) it.json else null }
        }
        val d = checkNotNull(decision)
        val json = d.json ?: return
        if (d.write) {
            // The server sets the time. If yet another device wrote in between, leave it unknown, so the next sync looks again.
            at = cloud.read(id, key)?.takeIf { it.json == json }?.at
        }
        // If the student changed it meanwhile, nothing is noted down and the next sync combines both.
        if (d.keep && !store.swap(local, json)) return
        val now = state()
        // Reading back would miss an edit made just now, so the base is exactly what was synced.
        meta.save(now.copy(seen = at?.let { now.seen + (key to it) } ?: (now.seen - key), base = now.base + (key to SyncRules.canonical(json)!!)))
    }

    /** After signing out, or when someone else signs in: their data stays in their account only. */
    suspend fun clearLocal() = mutex.withLock { clearPhone() }

    private suspend fun clearPhone() {
        for (store in stores) while (!store.swap(store.json.first(), null)) Unit
        meta.save(null)
    }

    /** Stops syncing but keeps the phone's copy, for when the account is deleted. */
    suspend fun stop() = mutex.withLock { meta.save(null) }

    private companion object {
        const val TAG = "AccountSync"
        const val EDIT_PAUSE_MS = 1_500L
        const val PULL_EVERY_MS = 60_000L
        const val TIMEOUT_MS = 30_000L
    }
}
