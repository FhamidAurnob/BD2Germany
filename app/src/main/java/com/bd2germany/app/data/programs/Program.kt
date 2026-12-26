package com.bd2germany.app.data.programs

enum class Degree { Bachelor, Master }
enum class Intake { Winter, Summer }

data class Program(
    val id: String,
    val university: String,
    val city: String,
    val state: String,
    val uniType: String,
    val name: String,
    val degree: Degree,
    val field: String,
    val language: String,
    val intakes: List<Intake>,
    val winterDeadline: String?,
    val summerDeadline: String?,
    val ieltsMin: Double?,
    val germanLevel: String?,
    /** Rough German grade (1.0 best, 4.0 pass) that past admits typically had. Null when unknown. */
    val competitiveGrade: Double?,
    val uniAssist: Boolean,
    val tuitionPerSemester: Int,
    val semesterContribution: Int,
    val durationSemesters: Int,
    val ects: Int,
    val requirements: String,
    val website: String,
) {
    /** DAAD allows this data if every use names it as the source and links to its database. */
    val fromDaad: Boolean get() = Regex("""^https?://([^/]+\.)?daad\.de(/|$)""").containsMatchIn(website)
    val isPrivate: Boolean get() = uniType.contains("private", ignoreCase = true)
}
