package com.bd2germany.app.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** A newer APK published on GitHub Releases. */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val pageUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val file: File) : UpdateState
    /** Android needs the student to allow "Install unknown apps" for BD2Germany once. */
    data class NeedsPermission(val release: ReleaseInfo, val file: File) : UpdateState
    data class Failed(val message: String, val release: ReleaseInfo?) : UpdateState
}

/**
 * Checks GitHub Releases for a newer APK, downloads it inside the app and opens Android's
 * installer. The release's tag must be the new versionName, for example v0.4.0, and the
 * release must have the .apk file attached. Android only installs it over the current app
 * if both were signed with the same key (see README, "Publishing an update").
 */
class AppUpdater(context: Context, private val scope: CoroutineScope) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val updatesDir = File(app.cacheDir, "updates")
    private val currentVersion: String =
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "0"

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null

    /** [manual] is true when the student pressed "Check for updates": then every result is shown. */
    fun check(manual: Boolean) {
        if (job?.isActive == true) return
        if (!manual && System.currentTimeMillis() - prefs.getLong(KEY_CHECKED_AT, 0L) < UpdateConfig.APP_CHECK_INTERVAL_MS) return
        job = scope.launch {
            if (manual) _state.value = UpdateState.Checking
            val result = withContext(Dispatchers.IO) { runCatching { latestRelease() } }
            result.onSuccess { prefs.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply() }
            val release = result.getOrNull()
            _state.value = when {
                result.isFailure -> {
                    Log.w(TAG, "Update check failed", result.exceptionOrNull())
                    if (manual) UpdateState.Failed(checkFailedMessage(result.exceptionOrNull()), null) else UpdateState.Idle
                }
                release == null || !Versions.isNewer(release.version, currentVersion) -> if (manual) UpdateState.UpToDate else UpdateState.Idle
                !manual && prefs.getString(KEY_SKIPPED, null) == release.version -> UpdateState.Idle
                else -> UpdateState.Available(release)
            }
        }
    }

    fun download() {
        val release = when (val s = _state.value) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release ?: return
            else -> return
        }
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Downloading(release, 0f)
            val file = withContext(Dispatchers.IO) {
                runCatching { downloadApk(release) { p -> _state.value = UpdateState.Downloading(release, p) } }
            }
            file.onSuccess { install(it, release) }
                .onFailure {
                    Log.w(TAG, "Download failed", it)
                    _state.value = UpdateState.Failed("The download stopped. Check your internet connection and try again.", release)
                }
        }
    }

    /** Opens Android's installer for the downloaded APK (or the permission screen first). */
    fun install() {
        when (val s = _state.value) {
            is UpdateState.ReadyToInstall -> install(s.file, s.release)
            is UpdateState.NeedsPermission -> install(s.file, s.release)
            else -> Unit
        }
    }

    private fun install(file: File, release: ReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission(release, file)
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { app.startActivity(settings) }
            return
        }
        _state.value = UpdateState.ReadyToInstall(release, file)
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            _state.value = UpdateState.Failed("This phone has no app that can install the update.", release)
        }
    }

    /** Hides the dialog. With [skipVersion] the automatic check stops offering this version. */
    fun dismiss(skipVersion: Boolean = false) {
        val s = _state.value
        if (skipVersion && s is UpdateState.Available) prefs.edit().putString(KEY_SKIPPED, s.release.version).apply()
        if (s !is UpdateState.Downloading) _state.value = UpdateState.Idle
    }

    /**
     * The newest release, or null if the repository has none yet. GitHub's API allows only 60
     * checks an hour per IP address, and mobile networks in Bangladesh put many phones behind one
     * address, so when the API refuses we read the release from github.com itself instead.
     */
    private fun latestRelease(): ReleaseInfo? {
        val apiError = try {
            return latestReleaseFromApi()
        } catch (e: HttpStatusException) {
            if (e.code == 404) return null // no release published yet
            e
        } catch (e: IOException) {
            e
        } catch (e: org.json.JSONException) {
            IOException("GitHub sent an unexpected answer", e)
        }
        Log.w(TAG, "GitHub API check failed, trying the releases page", apiError)
        return try {
            latestReleaseFromWebsite()
        } catch (e: IOException) {
            e.addSuppressed(apiError)
            throw e
        }
    }

    private fun latestReleaseFromApi(): ReleaseInfo? {
        val json = JSONObject(
            Http.getText("https://api.github.com/repos/${UpdateConfig.GITHUB_REPO}/releases/latest", accept = "application/vnd.github+json", noCache = true),
        )
        val assets = json.optJSONArray("assets") ?: return null
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) } ?: return null
        return ReleaseInfo(
            version = json.getString("tag_name").trim().removePrefix("v").removePrefix("V"),
            notes = json.optString("body").trim(),
            apkUrl = apk.getString("browser_download_url"),
            apkSize = apk.optLong("size", -1L),
            pageUrl = json.optString("html_url"),
        )
    }

    /**
     * github.com/<repo>/releases/latest redirects to …/releases/tag/v0.5.0. The APK must then be
     * attached as BD2Germany-0.5.0.apk (see README, "Publishing an update"). No release notes here.
     */
    private fun latestReleaseFromWebsite(): ReleaseInfo? {
        val latest = "https://github.com/${UpdateConfig.GITHUB_REPO}/releases/latest"
        val page = Http.redirectTarget(latest) ?: return null // no redirect: no release yet
        val version = Versions.fromReleaseUrl(page) ?: return null
        val tag = page.substringAfter("/releases/tag/").substringBefore('?').substringBefore('#').trimEnd('/')
        val apkUrl = "https://github.com/${UpdateConfig.GITHUB_REPO}/releases/download/$tag/BD2Germany-$version.apk"
        val size = Http.contentLength(apkUrl)
        return ReleaseInfo(version = version, notes = "", apkUrl = apkUrl, apkSize = size, pageUrl = page)
    }

    private fun checkFailedMessage(error: Throwable?): String = when {
        error is UnknownHostException || error is ConnectException || error is SocketTimeoutException ->
            "Couldn't reach GitHub. Check your internet connection and try again."
        error is HttpStatusException && (error.code == 403 || error.code == 429) ->
            "GitHub is limiting update checks from your network right now. Try again in an hour, or open the download page."
        error is HttpStatusException && error.code == 404 ->
            "The newest release has no BD2Germany APK attached yet. Open the download page to check."
        error is HttpStatusException ->
            "GitHub answered with error ${error.code}. Try again later, or open the download page."
        else ->
            "Couldn't check for updates (${error?.javaClass?.simpleName ?: "unknown error"}). Try again, or open the download page."
    }

    private fun downloadApk(release: ReleaseInfo, onProgress: (Float) -> Unit): File {
        updatesDir.mkdirs()
        updatesDir.listFiles()?.forEach { it.delete() } // only keep the newest download
        val target = File(updatesDir, "BD2Germany-${release.version}.apk")
        val part = File(updatesDir, "${target.name}.part")
        val conn = Http.open(release.apkUrl)
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            var done = 0L
            var lastShown = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0 && done - lastShown > 256 * 1024) {
                            lastShown = done
                            onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("Incomplete download: $done of $total bytes")
        } finally {
            conn.disconnect()
        }
        if (!part.renameTo(target)) throw IOException("Couldn't save the update")
        onProgress(1f)
        return target
    }

    companion object {
        private const val TAG = "AppUpdater"
        private const val KEY_CHECKED_AT = "checked_at"
        private const val KEY_SKIPPED = "skipped_version"
    }
}
