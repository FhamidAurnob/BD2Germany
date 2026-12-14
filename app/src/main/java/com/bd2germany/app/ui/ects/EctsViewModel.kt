package com.bd2germany.app.ui.ects

import androidx.lifecycle.ViewModel
import com.bd2germany.app.domain.EctsCalculator
import com.bd2germany.app.domain.EctsCalculator.Category
import com.bd2germany.app.domain.EctsCalculator.Course
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EctsTemplate(val name: String, val categories: List<Pair<String, Double>>)

val ectsTemplates = listOf(
    EctsTemplate("Computer Science", listOf("Mathematics" to 30.0, "Programming & Software" to 30.0, "Theoretical CS" to 15.0, "Systems & Networks" to 15.0)),
    EctsTemplate("Electrical Eng.", listOf("Mathematics" to 30.0, "Circuits & Electronics" to 30.0, "Signals & Systems" to 15.0, "Physics" to 10.0)),
    EctsTemplate("Mechanical Eng.", listOf("Mathematics" to 25.0, "Mechanics" to 25.0, "Thermodynamics & Fluids" to 15.0, "Design & Manufacturing" to 15.0)),
    EctsTemplate("Data Science", listOf("Mathematics & Statistics" to 40.0, "Programming" to 20.0, "Databases & Data" to 10.0)),
)

data class EctsUiState(
    val totalCredits: String = "160",
    val years: String = "4",
    val categories: List<Category> = emptyList(),
    val courses: List<Course> = emptyList(),
) {
    val factor: Double? get() = EctsCalculator.factor(totalCredits.toDoubleOrNull(), years.toDoubleOrNull())
    val matches: List<EctsCalculator.CategoryMatch> get() = factor?.let { EctsCalculator.match(categories, courses, it) } ?: emptyList()
    val overallPercent: Int get() = EctsCalculator.overallPercent(matches)
}

class EctsViewModel : ViewModel() {
    private var nextId = 1L
    private val _state = MutableStateFlow(EctsUiState())
    val state: StateFlow<EctsUiState> = _state.asStateFlow()

    fun setTotalCredits(v: String) = _state.update { it.copy(totalCredits = v) }
    fun setYears(v: String) = _state.update { it.copy(years = v) }

    fun applyTemplate(t: EctsTemplate) = _state.update { s ->
        s.copy(
            categories = t.categories.map { (name, ects) -> Category(nextId++, name, ects) },
            courses = s.courses.map { it.copy(categoryId = null) },
        )
    }

    fun addCategory(name: String, required: Double) = _state.update {
        it.copy(categories = it.categories + Category(nextId++, name.trim(), required))
    }

    fun removeCategory(id: Long) = _state.update { s ->
        s.copy(
            categories = s.categories.filterNot { it.id == id },
            courses = s.courses.map { if (it.categoryId == id) it.copy(categoryId = null) else it },
        )
    }

    fun addCourse(name: String, credits: Double, categoryId: Long?) = _state.update {
        it.copy(courses = it.courses + Course(nextId++, name.trim(), credits, categoryId))
    }

    fun removeCourse(id: Long) = _state.update { s -> s.copy(courses = s.courses.filterNot { it.id == id }) }
}
