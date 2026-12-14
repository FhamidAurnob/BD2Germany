package com.bd2germany.app

import android.app.Application
import com.bd2germany.app.data.applications.ApplicationRepository
import com.bd2germany.app.data.auth.AuthRepository
import com.bd2germany.app.data.auth.LocalAuthRepository
import com.bd2germany.app.data.phrases.PhraseRepository
import com.bd2germany.app.data.programs.ProgramRepository
import com.bd2germany.app.data.guides.ChecklistRepository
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

    override fun onCreate() {
        super.onCreate()
        authRepository = LocalAuthRepository(this)
        programRepository = ProgramRepository(this)
        checklistRepository = ChecklistRepository(this)
        universityRepository = UniversityRepository(this, programRepository)
        phraseRepository = PhraseRepository(this)
        applicationRepository = ApplicationRepository(this)
    }
}
