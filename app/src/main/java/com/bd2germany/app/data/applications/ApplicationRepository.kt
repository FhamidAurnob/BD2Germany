package com.bd2germany.app.data.applications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bd2germany.app.data.account.JsonStore
import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramFacts
import com.bd2germany.app.domain.Deadlines
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

private val Context.applicationsStore: DataStore<Preferences> by preferencesDataStore(name = "applications")

enum class AppStatus(val label: String) {
    Shortlisted("Shortlisted"),
    Preparing("Preparing"),
    Applied("Applied"),
    Admitted("Admitted"),
    Rejected("Rejected"),
}

/** The steps every application goes through; the student ticks them off. */
val APPLICATION_STEPS = listOf(
    "Checked requirements and deadline",
    "Documents and translations ready",
    "VPD / uni-assist (if needed)",
    "Motivation letter and CV written",
    "Language certificate ready",
    "Application submitted",
    "Application fee paid",
    "Interview or test (if any)",
    "Decision received",
)

data class TrackedApplication(
    val id: String,
    val university: String,
    val program: String,
    val programId: String?,
    val intake: String,
    val deadline: String,
    val status: AppStatus,
    val favourite: Boolean,
    val notes: String,
    val doneSteps: Set<Int>,
    val createdAt: Long,
) {
    val progress: Float get() = doneSteps.size.toFloat() / APPLICATION_STEPS.size
}

/** The student's own list of universities and programs to apply to, in the website's format. */
class ApplicationRepository(context: Context) {
    private val store = context.applicationContext.applicationsStore
    val synced = JsonStore("apps", store, KEY)

    val applications: Flow<List<TrackedApplication>> = store.data.map { prefs ->
        parse(prefs[KEY]).sortedWith(
            compareByDescending<TrackedApplication> { it.favourite }
                .thenBy { it.status == AppStatus.Rejected }
                .thenBy { it.createdAt },
        )
    }

    suspend fun add(university: String, program: String, intake: String, deadline: String, programId: String? = null) = update { list ->
        list + TrackedApplication(
            id = UUID.randomUUID().toString(),
            university = university.trim(),
            program = program.trim(),
            programId = programId,
            intake = intake,
            deadline = deadline.trim(),
            status = AppStatus.Shortlisted,
            favourite = false,
            notes = "",
            doneSteps = emptySet(),
            createdAt = System.currentTimeMillis(),
        )
    }

    /** Plans for the next deadline. Estimated dates are left out; the student can add others. */
    suspend fun addProgram(p: Program, facts: ProgramFacts) {
        val next = Deadlines.nextMain(facts.deadlines, LocalDate.now())
        val intake = next?.deadline?.semester ?: facts.intakes.firstOrNull() ?: Intake.Winter
        val deadline = next?.takeIf { facts.isSourced }?.let { Deadlines.format(it.closes) }
        add(p.university, p.name, intake.name, deadline.orEmpty(), p.id)
    }

    suspend fun remove(id: String) = update { list -> list.filterNot { it.id == id } }

    suspend fun setStatus(id: String, status: AppStatus) = edit(id) { it.copy(status = status) }

    suspend fun toggleFavourite(id: String) = edit(id) { it.copy(favourite = !it.favourite) }

    suspend fun toggleStep(id: String, step: Int) = edit(id) {
        it.copy(doneSteps = if (step in it.doneSteps) it.doneSteps - step else it.doneSteps + step)
    }

    suspend fun setNotes(id: String, notes: String) = edit(id) { it.copy(notes = notes) }

    suspend fun setDeadline(id: String, deadline: String) = edit(id) { it.copy(deadline = deadline) }

    private suspend fun edit(id: String, change: (TrackedApplication) -> TrackedApplication) =
        update { list -> list.map { if (it.id == id) change(it) else it } }

    private suspend fun update(change: (List<TrackedApplication>) -> List<TrackedApplication>) {
        store.edit { prefs -> prefs[KEY] = serialize(change(parse(prefs[KEY]))) }
    }

    private fun parse(text: String?): List<TrackedApplication> {
        if (text.isNullOrBlank()) return emptyList()
        val arr = JSONArray(text)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val steps = o.optJSONArray("doneSteps") ?: JSONArray()
            TrackedApplication(
                id = o.getString("id"),
                university = o.getString("university"),
                program = o.optString("program"),
                programId = if (o.isNull("programId")) null else o.optString("programId"),
                intake = o.optString("intake", "Winter"),
                deadline = o.optString("deadline"),
                status = runCatching { AppStatus.valueOf(o.getString("status")) }.getOrDefault(AppStatus.Shortlisted),
                favourite = o.optBoolean("favourite"),
                notes = o.optString("notes"),
                doneSteps = List(steps.length()) { steps.getInt(it) }.toSet(),
                createdAt = o.optLong("createdAt"),
            )
        }
    }

    private fun serialize(list: List<TrackedApplication>): String = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject()
                    .put("id", a.id)
                    .put("university", a.university)
                    .put("program", a.program)
                    .put("programId", a.programId ?: JSONObject.NULL)
                    .put("intake", a.intake)
                    .put("deadline", a.deadline)
                    .put("status", a.status.name)
                    .put("favourite", a.favourite)
                    .put("notes", a.notes)
                    .put("doneSteps", JSONArray(a.doneSteps.sorted()))
                    .put("createdAt", a.createdAt),
            )
        }
    }.toString()

    private companion object {
        val KEY = stringPreferencesKey("applications_json")
    }
}
