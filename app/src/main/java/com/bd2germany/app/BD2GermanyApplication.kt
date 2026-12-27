package com.bd2germany.app

import android.app.Application
import android.widget.Toast
import androidx.core.content.pm.PackageInfoCompat
import org.osmdroid.config.Configuration
import com.bd2germany.app.data.applications.ApplicationRepository
import com.bd2germany.app.data.costs.CostRepository
import com.bd2germany.app.data.account.AccountSync
import com.bd2germany.app.data.account.FirebaseSetup
import com.bd2germany.app.data.account.FirestoreCloud
import com.bd2germany.app.data.account.PrefsSyncMeta
import com.bd2germany.app.data.assistant.AssistantRepository
import com.bd2germany.app.data.auth.LocalAuthRepository
import com.bd2germany.app.data.auth.OnlineAuthRepository
import com.bd2germany.app.data.phrases.PhraseRepository
import com.bd2germany.app.data.profile.ProfileRepository
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.data.programs.ProgramRepository
import com.bd2germany.app.data.reminders.ReminderAlarm
import com.bd2germany.app.data.reminders.ReminderRepository
import com.bd2germany.app.data.guides.ChecklistRepository
import com.bd2germany.app.data.map.MapRepository
import com.bd2germany.app.data.guides.GuideContent
import com.bd2germany.app.data.remote.DataFiles
import com.bd2germany.app.data.remote.DataUpdater
import com.bd2germany.app.data.universities.UniversityRepository
import com.bd2germany.app.update.AppUpdater
import com.bd2germany.app.update.Http
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Simple manual dependency container, shared by every screen. */
class BD2GermanyApplication : Application() {
    lateinit var authRepository: OnlineAuthRepository
        private set
    lateinit var accountSync: AccountSync
        private set
    lateinit var profileRepository: ProfileRepository
        private set
    lateinit var programRepository: ProgramRepository
        private set
    lateinit var checklistRepository: ChecklistRepository
        private set
    lateinit var universityRepository: UniversityRepository
        private set
    lateinit var phraseRepository: PhraseRepository
        private set
    lateinit var applicationRepository: ApplicationRepository
        private set
    lateinit var reminderRepository: ReminderRepository
        private set
    lateinit var mapRepository: MapRepository
        private set
    lateinit var costRepository: CostRepository
        private set
    lateinit var assistantRepository: AssistantRepository
        private set
    lateinit var dataFiles: DataFiles
        private set
    lateinit var dataUpdater: DataUpdater
        private set
    lateinit var appUpdater: AppUpdater
        private set

    /** Lives as long as the app; used for update checks. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        val versionName = BuildConfigInfo.versionName(this)
        Http.userAgent = "BD2Germany-Android/$versionName"
        dataFiles = DataFiles(this)
        programRepository = ProgramRepository(this, dataFiles)
        checklistRepository = ChecklistRepository(this)
        universityRepository = UniversityRepository(programRepository, dataFiles)
        phraseRepository = PhraseRepository(dataFiles)
        applicationRepository = ApplicationRepository(this)
        reminderRepository = ReminderRepository(this)
        profileRepository = ProfileRepository(this)
        startAccounts()
        // Runs now and after every change, including reminders that arrive from another device.
        appScope.launch { reminderRepository.reminders.collect { ReminderAlarm.schedule(this@BD2GermanyApplication, reminderRepository) } }
        mapRepository = MapRepository(universityRepository, dataFiles)
        costRepository = CostRepository(this, dataFiles)
        assistantRepository = AssistantRepository(this, dataFiles, programRepository, appScope)
        // guides.json is small, so it is read right away and the guide screens can use it directly.
        GuideContent.replace(dataFiles.load(GUIDES_FILE) { GuideContent.parse(it) })

        dataUpdater = DataUpdater(
            files = dataFiles,
            appVersionCode = BuildConfigInfo.versionCode(this),
            validators = mapOf(
                ProgramRepository.FILE to { text: String -> check(programRepository.parse(text).isNotEmpty()) },
                ProgramDetails.FILE to { text: String -> check(ProgramDetails.parse(text).count > 0) },
                UniversityRepository.FILE to { text: String -> check(UniversityRepository.parse(text, emptyList()).isNotEmpty()) },
                PhraseRepository.FILE to { text: String -> check(PhraseRepository.parse(text).isNotEmpty()) },
                MapRepository.FILE to { text: String -> check(MapRepository.parse(text, emptyList()).places.isNotEmpty()) },
                CostRepository.FILE to { text: String -> check(CostRepository.parse(text).items.isNotEmpty()) },
                AssistantRepository.FILE to { text: String -> check(AssistantRepository.parse(text).isNotEmpty()) },
                GUIDES_FILE to { text: String -> check(GuideContent.parse(text).isNotEmpty()) },
            ),
            onUpdated = { changed -> reloadData(changed) },
        )
        appUpdater = AppUpdater(this, appScope)

        appScope.launch {
            // Let the splash animation finish first; both checks are quiet when nothing is new.
            delay(2_500)
            dataUpdater.check()
            appUpdater.check(manual = false)
        }

        // OpenStreetMap's tile servers require an app-specific user agent.
        Configuration.getInstance().apply {
            load(this@BD2GermanyApplication, getSharedPreferences("osmdroid", MODE_PRIVATE))
            // Keep the tile cache inside the app's own storage (no storage permission needed).
            osmdroidBasePath = java.io.File(cacheDir, "osmdroid")
            osmdroidTileCache = java.io.File(cacheDir, "osmdroid/tiles")
            userAgentValue = "$packageName/$versionName"
        }
    }

    /** Sign-in and syncing with the website. Guests never contact Firebase's servers. */
    private fun startAccounts() {
        FirebaseSetup.start(this)
        accountSync = AccountSync(
            stores = listOf(programRepository.syncedSaved, applicationRepository.synced, checklistRepository.synced) + profileRepository.synced + reminderRepository.synced,
            meta = PrefsSyncMeta(this),
            cloud = FirestoreCloud(FirebaseSetup.db),
            scope = appScope,
        )
        authRepository = OnlineAuthRepository(FirebaseSetup.auth, FirebaseSetup.db, LocalAuthRepository(this), accountSync)
        appScope.launch { authRepository.onlineUser.collect { accountSync.onUser(it?.uid) } }
    }

    /** Makes screens opened from now on use the newly downloaded data. */
    private suspend fun reloadData(changed: Set<String>) {
        programRepository.invalidate()
        universityRepository.invalidate()
        mapRepository.invalidate()
        phraseRepository.invalidate()
        costRepository.invalidate()
        if (GUIDES_FILE in changed) {
            withContext(Dispatchers.IO) { runCatching { GuideContent.replace(dataFiles.load(GUIDES_FILE) { GuideContent.parse(it) }) } }
        }
        withContext(Dispatchers.Main) {
            Toast.makeText(this@BD2GermanyApplication, "BD2Germany data updated", Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val GUIDES_FILE = "guides.json"
    }
}

private object BuildConfigInfo {
    fun versionName(app: Application): String =
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "1"

    fun versionCode(app: Application): Long =
        runCatching { PackageInfoCompat.getLongVersionCode(app.packageManager.getPackageInfo(app.packageName, 0)) }.getOrDefault(0L)
}
