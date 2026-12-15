package com.bd2germany.app.data.remote

import android.util.Log
import com.bd2germany.app.update.Http
import com.bd2germany.app.update.UpdateConfig
import com.bd2germany.app.update.sha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Downloads newer data files from the website, so students get new programs, universities,
 * phrases, map places and guides without installing a new APK.
 *
 * The website publishes app-data/manifest.json with the SHA-256 of every file. The app only
 * downloads a file whose hash differs from the copy it has, checks the download against that
 * hash, makes sure it parses, and only then saves it. Without internet nothing changes: the app
 * keeps using the last good copy (or the bundled one).
 */
class DataUpdater(
    private val files: DataFiles,
    private val appVersionCode: Long,
    /** Data file name to a function that fully parses it and throws if it is broken. */
    private val validators: Map<String, (String) -> Unit>,
    /** Called with the names of the files that changed, so caches can be reloaded. */
    private val onUpdated: suspend (Set<String>) -> Unit,
) {
    sealed interface Result {
        data class Updated(val files: Set<String>) : Result
        data object UpToDate : Result
        data object Skipped : Result
        data class Failed(val message: String) : Result
    }

    private val mutex = Mutex()

    suspend fun check(force: Boolean = false): Result = mutex.withLock {
        if (!force && System.currentTimeMillis() - files.lastCheckedAt < UpdateConfig.DATA_CHECK_INTERVAL_MS) {
            return@withLock Result.Skipped
        }
        val result = withContext(Dispatchers.IO) { runCatching { download() } }
            .getOrElse { e ->
                Log.w(TAG, "Data update failed", e)
                Result.Failed(e.message ?: e.javaClass.simpleName)
            }
        if (result !is Result.Failed) files.lastCheckedAt = System.currentTimeMillis()
        if (result is Result.Updated) {
            files.lastUpdatedAt = System.currentTimeMillis()
            onUpdated(result.files)
        }
        result
    }

    private fun download(): Result {
        val manifest = JSONObject(Http.getText(UpdateConfig.DATA_BASE_URL + "manifest.json", noCache = true))
        if (manifest.optInt("format", 1) > SUPPORTED_FORMAT) return Result.UpToDate
        // Lets the website stop sending data that older app versions can't read.
        if (appVersionCode < manifest.optLong("minAppVersionCode", 0L)) return Result.UpToDate

        val entries = manifest.getJSONObject("files")
        val changed = mutableSetOf<String>()
        for ((name, validate) in validators) {
            val entry = entries.optJSONObject(name) ?: continue
            val wanted = entry.getString("sha256").lowercase()
            if (files.activeBytes(name).sha256() == wanted) continue
            // The website went back to what the APK already has: just drop the download.
            if (files.bundledBytes(name).sha256() == wanted) {
                files.removeDownloaded(name)
                changed += name
                continue
            }
            val path = entry.optString("path").ifBlank { name }
            val bytes = Http.getBytes(UpdateConfig.DATA_BASE_URL + path, noCache = true)
            if (bytes.sha256() != wanted) {
                Log.w(TAG, "$name: download didn't match the manifest, skipped")
                continue
            }
            val ok = runCatching { validate(String(bytes, Charsets.UTF_8)) }
                .onFailure { Log.w(TAG, "$name: downloaded file is broken, skipped", it) }
                .isSuccess
            if (ok) {
                files.save(name, bytes)
                changed += name
            }
        }
        return if (changed.isEmpty()) Result.UpToDate else Result.Updated(changed)
    }

    private companion object {
        const val TAG = "DataUpdater"
        const val SUPPORTED_FORMAT = 1
    }
}
