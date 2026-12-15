package com.bd2germany.app.data.remote

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

/**
 * Gives each repository the newest copy of a data file (programs.json, guides.json, ...):
 * the one downloaded from the website if there is one, otherwise the one bundled in the APK.
 *
 * Downloaded copies are thrown away when the app itself is updated, because the new APK
 * already carries data that is at least as new; DataUpdater then fetches anything newer again.
 */
class DataFiles(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.filesDir, "data-updates")
    private val prefs = app.getSharedPreferences("data_updates", Context.MODE_PRIVATE)

    init {
        val versionCode = runCatching {
            PackageInfoCompat.getLongVersionCode(app.packageManager.getPackageInfo(app.packageName, 0))
        }.getOrDefault(0L)
        if (prefs.getLong(KEY_APP_VERSION, -1L) != versionCode) {
            dir.deleteRecursively()
            prefs.edit().putLong(KEY_APP_VERSION, versionCode).remove(KEY_UPDATED_AT).apply()
        }
    }

    private fun downloaded(name: String) = File(dir, name)

    fun bundledBytes(name: String): ByteArray = app.assets.open(name).use { it.readBytes() }

    /** The bytes the app uses now for this file. */
    fun activeBytes(name: String): ByteArray {
        val f = downloaded(name)
        if (f.isFile) runCatching { return f.readBytes() }
        return bundledBytes(name)
    }

    /**
     * Reads and parses a data file. If a downloaded copy can't be parsed (it never should, since
     * it was checked before saving), it is deleted and the bundled copy is used instead.
     */
    fun <T> load(name: String, parse: (String) -> T): T {
        val f = downloaded(name)
        if (f.isFile) {
            runCatching { return parse(f.readText()) }
            f.delete()
        }
        return parse(String(bundledBytes(name), Charsets.UTF_8))
    }

    /** Saves a checked download so it replaces the bundled copy (written atomically). */
    fun save(name: String, bytes: ByteArray) {
        dir.mkdirs()
        val tmp = File(dir, "$name.tmp")
        tmp.writeBytes(bytes)
        val target = downloaded(name)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    /** Goes back to the bundled copy (when the website's file equals the bundled one again). */
    fun removeDownloaded(name: String) {
        downloaded(name).delete()
    }

    var lastUpdatedAt: Long
        get() = prefs.getLong(KEY_UPDATED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_UPDATED_AT, value).apply()

    var lastCheckedAt: Long
        get() = prefs.getLong(KEY_CHECKED_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_CHECKED_AT, value).apply()

    private companion object {
        const val KEY_APP_VERSION = "app_version_code"
        const val KEY_UPDATED_AT = "updated_at"
        const val KEY_CHECKED_AT = "checked_at"
    }
}
