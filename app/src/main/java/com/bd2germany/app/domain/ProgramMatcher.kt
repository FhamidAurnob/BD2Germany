package com.bd2germany.app.domain

import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.FactStatus
import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramFacts
import java.util.Locale

/** Compares a student with a programme's stated requirements (same rules as docs/js/finder-logic.js). */
object ProgramMatcher {

    enum class Test(val label: String) { Ielts("IELTS Academic"), Toefl("TOEFL iBT (0 to 120)"), None("No test yet") }

    enum class State { Ok, No, Ask }

    enum class Verdict { Fits, Unknown, Gap }

    /** Subject areas a student can enter credits for, by the group name used in program-details.json. */
    val AREAS = listOf(
        "math" to "Mathematics and statistics",
        "cs" to "Programming and computing",
        "cs-theory" to "Algorithms and theory of computing",
        "cs-hw" to "Computer hardware and engineering",
        "ee" to "Electrical and electronics",
        "physics" to "Physics",
        "subject" to "Your main subject",
    )

    data class Student(
        val germanGrade: Double?,
        val test: Test,
        val score: Double?,
        val totalCredits: Double?,
        val credits: Map<String, Double> = emptyMap(),
    )

    /** [countsForFit] is false for the 180 ECTS total, which every bachelor's meets. */
    data class Check(val state: State, val label: String, val text: String, val countsForFit: Boolean = true)

    data class Filters(
        val degree: Degree? = null,
        val subject: Regex? = null,
        val intake: Intake? = null,
        val privateOnly: Boolean? = null,
        val maxTuition: Int? = null,
    )

    data class Match(val program: Program, val facts: ProgramFacts, val checks: List<Check>, val verdict: Verdict)

    private fun fmt(n: Double): String {
        val rounded = Math.round(n * 10) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
    }

    private fun grade(n: Double) = String.format(Locale.ENGLISH, "%.1f", n)

    fun check(student: Student, f: ProgramFacts): List<Check> {
        if (f.status == FactStatus.Listing) return emptyList()
        val out = mutableListOf<Check>()

        f.minGermanGrade?.let { min ->
            val own = student.germanGrade
            out += if (own == null) Check(State.Ask, "Grade", "Needs ${grade(min)} or better on the German scale")
            else Check(if (own <= min + 1e-9) State.Ok else State.No, "Grade", "Needs ${grade(min)} or better; yours is about ${grade(own)}")
        }

        val name = if (student.test == Test.Toefl) "TOEFL iBT" else "IELTS"
        val need = if (student.test == Test.Toefl) f.toeflMin else f.ieltsMin
        val wanted = listOfNotNull(f.ieltsMin?.let { "IELTS ${fmt(it)}" }, f.toeflMin?.let { "TOEFL iBT ${fmt(it)}" })
        when {
            student.test == Test.None -> {
                val text = wanted.joinToString(" or ").ifEmpty { f.englishLevel?.let { "English at $it" }.orEmpty() }
                if (text.isNotEmpty()) out += Check(State.No, "English", "Needs $text")
            }
            need != null && student.score == null -> out += Check(State.Ask, "English", "Needs $name ${fmt(need)}")
            need != null && student.score != null ->
                out += Check(if (student.score >= need) State.Ok else State.No, "English", "Needs $name ${fmt(need)}; yours is ${fmt(student.score)}")
            f.englishLevel != null -> out += Check(State.Ask, "English", "Needs level ${f.englishLevel}; check which scores the university accepts")
            wanted.isNotEmpty() -> out += Check(State.Ask, "English", "Needs ${wanted.first()}; no $name score is given")
        }

        val factor = EctsCalculator.factor(student.totalCredits)
        f.ectsRequired.forEach { r ->
            val text = "${r.area}: ${fmt(r.ects)} ECTS"
            if (r.group == "total") {
                // Germany counts a Bangladeshi bachelor's as 180 ECTS whatever its length.
                out += Check(if (r.ects <= EctsCalculator.BACHELOR_ECTS) State.Ok else State.Ask, "ECTS", "$text; your bachelor's counts as 180", countsForFit = false)
                return@forEach
            }
            val inCredits = factor?.let { " (about ${fmt(r.ects / it)} of your credits)" }.orEmpty()
            val own = student.credits[r.group]
            out += if (own == null || factor == null) Check(State.Ask, "ECTS", text + inCredits)
            else Check(if (own * factor + 1e-9 >= r.ects) State.Ok else State.No, "ECTS", "$text$inCredits; you have ${fmt(own * factor)}")
        }
        return out
    }

    fun verdict(f: ProgramFacts, checks: List<Check>): Verdict = when {
        !f.isSourced -> Verdict.Unknown
        checks.any { it.state == State.No } -> Verdict.Gap
        checks.any { it.state == State.Ok && it.countsForFit } -> Verdict.Fits
        else -> Verdict.Unknown
    }

    fun passes(p: Program, f: ProgramFacts, filters: Filters): Boolean {
        if (f.discontinued) return false
        if (filters.degree != null && p.degree != filters.degree) return false
        if (filters.subject != null && !filters.subject.containsMatchIn("${p.field} ${f.currentName ?: p.name}".lowercase(Locale.ENGLISH))) return false
        if (filters.intake != null && filters.intake !in f.intakes) return false
        if (filters.privateOnly != null && p.isPrivate != filters.privateOnly) return false
        // Unknown tuition stays in the list and is labelled, so a missing value never hides a programme.
        val floor = f.tuitionFloor
        return filters.maxTuition == null || floor == null || floor <= filters.maxTuition
    }

    fun find(programs: List<Program>, factsFor: (Program) -> ProgramFacts, student: Student, filters: Filters): List<Match> =
        programs.map { it to factsFor(it) }
            .filter { (p, f) -> passes(p, f, filters) }
            .map { (p, f) -> check(student, f).let { Match(p, f, it, verdict(f, it)) } }
            .sortedWith(
                compareBy<Match> { it.facts.status }
                    .thenBy { it.verdict }
                    .thenBy { m -> m.checks.count { it.state == State.No } }
                    .thenByDescending { m -> m.checks.count { it.state == State.Ok } }
                    .thenByDescending { it.facts.knownPoints }
                    .thenBy { it.program.name },
            )
}
