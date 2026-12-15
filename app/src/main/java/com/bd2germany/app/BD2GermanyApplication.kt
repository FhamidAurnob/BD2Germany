package com.bd2germany.app

import android.app.Application
import org.osmdroid.config.Configuration
import com.bd2germany.app.data.applications.ApplicationRepository
import com.bd2germany.app.data.auth.AuthRepository
import com.bd2germany.app.data.auth.LocalAuthRepository
import com.bd2germany.app.data.phrases.PhraseRepository
import com.bd2germany.app.data.programs.ProgramRepository
import com.bd2germany.app.data.guides.ChecklistRepository
import com.bd2germany.app.data.map.MapRepository
import com.bd2germany.app.data.universities.UniversityRepository

/** Simple manual dependency container, shared by every screen. */
class BD2GermanyApplication : Application() {
    lateinit var authRepository: AuthRepository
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
    lateinit var mapRepository: MapRepository
        private set

    override fun onCreate() {
        super.onCreate()
        authRepository = LocalAuthRepository(this)
        programRepository = ProgramRepository(this)
        checklistRepository = ChecklistRepository(this)
        universityRepository = UniversityRepository(this, programRepository)
        phraseRepository = PhraseRepository(this)
        applicationRepository = ApplicationRepository(this)
        mapRepository = MapRepository(this, universityRepository)

        // OpenStreetMap's tile servers require an app-specific user agent.
        Configuration.getInstance().apply {
            load(this@BD2GermanyApplication, getSharedPreferences("osmdroid", MODE_PRIVATE))
            // Keep the tile cache inside the app's own storage (no storage permission needed).
            osmdroidBasePath = java.io.File(cacheDir, "osmdroid")
            osmdroidTileCache = java.io.File(cacheDir, "osmdroid/tiles")
            userAgentValue = "$packageName/${BuildConfigInfo.versionName(this@BD2GermanyApplication)}"
        }
    }
}

private object BuildConfigInfo {
    fun versionName(app: Application): String =
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: "1"
}
