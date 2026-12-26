package com.bd2germany.app.ui.programs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.data.programs.ProgramRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProgramFilters(
    val query: String = "",
    val degree: Degree? = null,
    val intake: Intake? = null,
    val field: String? = null,
    val tuitionFreeOnly: Boolean = false,
    val savedOnly: Boolean = false,
)

data class ProgramsUiState(
    val loading: Boolean = true,
    val filters: ProgramFilters = ProgramFilters(),
    val fields: List<String> = emptyList(),
    val results: List<Program> = emptyList(),
    val savedIds: Set<String> = emptySet(),
    val details: ProgramDetails? = null,
    val total: Int = 0,
)

class ProgramsViewModel(private val repo: ProgramRepository) : ViewModel() {

    private val programs = MutableStateFlow<Pair<List<Program>, ProgramDetails>?>(null)
    private val filters = MutableStateFlow(ProgramFilters())

    val state: StateFlow<ProgramsUiState> = combine(programs, filters, repo.savedIds) { loaded, f, saved ->
        val (all, details) = loaded ?: return@combine ProgramsUiState(loading = true, filters = f)
        val q = f.query.trim().lowercase()
        val results = all.filter { p ->
            (q.isEmpty() || listOf(p.name, p.university, p.city, p.field, p.state).any { it.lowercase().contains(q) }) &&
                (f.degree == null || p.degree == f.degree) &&
                (f.intake == null || f.intake in details.factsFor(p).intakes) &&
                (f.field == null || p.field == f.field) &&
                (!f.tuitionFreeOnly || details.factsFor(p).tuitionPerSemester == 0) &&
                (!f.savedOnly || p.id in saved)
        }
        ProgramsUiState(
            loading = false,
            filters = f,
            fields = all.map { it.field }.distinct().sorted(),
            results = results,
            savedIds = saved,
            total = all.size,
            details = details,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramsUiState())

    init {
        viewModelScope.launch { programs.value = repo.all() to repo.details() }
    }

    fun onQuery(q: String) = filters.update { it.copy(query = q) }
    fun setDegree(d: Degree?) = filters.update { it.copy(degree = d) }
    fun setIntake(i: Intake?) = filters.update { it.copy(intake = i) }
    fun setField(f: String?) = filters.update { it.copy(field = f) }
    fun toggleTuitionFree() = filters.update { it.copy(tuitionFreeOnly = !it.tuitionFreeOnly) }
    fun toggleSavedOnly() = filters.update { it.copy(savedOnly = !it.savedOnly) }
    fun clearFilters() = filters.update { ProgramFilters(query = it.query) }
    fun toggleSaved(id: String) = viewModelScope.launch { repo.toggleSaved(id) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BD2GermanyApplication
                ProgramsViewModel(app.programRepository)
            }
        }
    }
}
