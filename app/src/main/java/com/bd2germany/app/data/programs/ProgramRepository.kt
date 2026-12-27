package com.bd2germany.app.data.programs

import android.content.Context
import com.bd2germany.app.data.account.StringSetStore
import com.bd2germany.app.data.remote.DataFiles
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.userPrefs: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

/** Reads programs.json (bundled, or the newer downloaded copy) and keeps the student's saved programs. */
class ProgramRepository(context: Context, private val dataFiles: DataFiles) {

    private val appContext = context.applicationContext
    private val prefs = appContext.userPrefs
    val syncedSaved = StringSetStore("saved", prefs, SAVED)
    private val mutex = Mutex()
    private var cache: List<Program>? = null
    private var detailsCache: ProgramDetails? = null

    suspend fun all(): List<Program> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            dataFiles.load(FILE) { parse(it) }
        }.also { cache = it }
    }

    /** Checked requirements, fees and deadlines from program-details.json. */
    suspend fun details(): ProgramDetails = mutex.withLock {
        detailsCache ?: withContext(Dispatchers.IO) {
            dataFiles.load(ProgramDetails.FILE) { ProgramDetails.parse(it) }
        }.also { detailsCache = it }
    }

    /** Forgets the loaded list, so the next screen reads the updated file. */
    suspend fun invalidate() = mutex.withLock {
        cache = null
        detailsCache = null
    }

    suspend fun byId(id: String): Program? = all().firstOrNull { it.id == id }

    val savedIds: Flow<Set<String>> = prefs.data.map { it[SAVED] ?: emptySet() }

    suspend fun toggleSaved(id: String) {
        prefs.edit {
            val current = it[SAVED] ?: emptySet()
            it[SAVED] = if (id in current) current - id else current + id
        }
    }

    fun parse(text: String): List<Program> {
        val arr = JSONObject(text).getJSONArray("programs")
        return List(arr.length()) { i -> arr.getJSONObject(i).toProgram() }
    }

    private fun JSONObject.toProgram() = Program(
        id = getString("id"),
        university = getString("university"),
        city = getString("city"),
        state = getString("state"),
        uniType = getString("uniType"),
        name = getString("name"),
        degree = Degree.valueOf(getString("degree")),
        field = getString("field"),
        language = getString("language"),
        intakes = getJSONArray("intakes").strings().map { Intake.valueOf(it) },
        winterDeadline = optStringOrNull("winterDeadline"),
        summerDeadline = optStringOrNull("summerDeadline"),
        ieltsMin = optDoubleOrNull("ieltsMin"),
        germanLevel = optStringOrNull("germanLevel"),
        competitiveGrade = optDoubleOrNull("competitiveGrade"),
        uniAssist = getBoolean("uniAssist"),
        tuitionPerSemester = getInt("tuitionPerSemester"),
        semesterContribution = getInt("semesterContribution"),
        durationSemesters = getInt("durationSemesters"),
        ects = getInt("ects"),
        requirements = getString("requirements"),
        website = getString("website"),
    )

    private fun JSONArray.strings() = List(length()) { getString(it) }
    private fun JSONObject.optStringOrNull(key: String) = if (isNull(key)) null else optString(key)
    private fun JSONObject.optDoubleOrNull(key: String) = if (isNull(key)) null else optDouble(key)

    companion object {
        const val FILE = "programs.json"
        private val SAVED = stringSetPreferencesKey("saved_programs")
    }
}
