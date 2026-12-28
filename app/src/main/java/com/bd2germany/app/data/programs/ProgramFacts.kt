package com.bd2germany.app.data.programs

import com.bd2germany.app.domain.Deadlines
import org.json.JSONArray
import org.json.JSONObject

/** How much we know about a programme. */
enum class FactStatus {
    /** Read from the university's own page, with a source link and a date. */
    Verified,

    /** Read from the programme's page in DAAD's database, with a source link and a date. */
    Daad,

    /** A starter value that nobody has checked yet. */
    Estimate,

    /** Only the name and a link are known; the zeros in programs.json are placeholders. */
    Listing,
}

/** A yearly closing date. [opens] and [closes] are "MM-dd"; [year] is set when the page names that intake. */
data class ProgramDeadline(
    val semester: Intake,
    val opens: String?,
    val closes: String,
    val via: String?,
    val year: Int?,
    /** Set for optional early rounds, such as "Early deadline". */
    val label: String? = null,
)

data class EctsRequirement(val area: String, val group: String, val ects: Double)

/**
 * What is known about a programme (same rules as docs/js/facts.js on the website).
 * Anything unknown is null and must be shown as unknown, never as 0 or "none".
 */
data class ProgramFacts(
    val status: FactStatus,
    val intakes: List<Intake>,
    val currentName: String? = null,
    /** "uni-assist", "direct" or "vpd" (a VPD from uni-assist, then the university portal). */
    val applyVia: String? = null,
    val deadlines: List<ProgramDeadline> = emptyList(),
    val ieltsMin: Double? = null,
    val toeflMin: Double? = null,
    val englishLevel: String? = null,
    val minGermanGrade: Double? = null,
    val ectsRequired: List<EctsRequirement> = emptyList(),
    val background: String? = null,
    val tuitionPerSemester: Int? = null,
    /** Lowest possible tuition when the exact amount isn't known. */
    val tuitionMin: Int? = null,
    val tuitionNote: String? = null,
    val semesterContribution: Int? = null,
    val applicationFee: Int? = null,
    val discontinued: Boolean = false,
    val note: String? = null,
    val source: String? = null,
    val lastChecked: String? = null,
) {
    /** Lowest tuition a non-EU student can expect, or null when unknown. */
    val tuitionFloor: Int? get() = tuitionPerSemester ?: tuitionMin

    val tuitionText: String
        get() = when {
            tuitionPerSemester == 0 -> "No tuition"
            tuitionPerSemester != null -> "€$tuitionPerSemester per semester"
            tuitionMin != null -> "From €$tuitionMin per semester"
            else -> "Not known"
        }

    /** How many of the main points are known. Among equal matches, the finder shows fuller entries first. */
    val knownPoints: Int
        get() = listOfNotNull(deadlines.firstOrNull(), tuitionFloor ?: tuitionNote, semesterContribution, applyVia, ieltsMin ?: toeflMin ?: englishLevel).size

    /** True when the facts were read from a page we can link to, not estimated or missing. */
    val isSourced: Boolean get() = status == FactStatus.Verified || status == FactStatus.Daad

    val viaText: String get() = viaLabel(applyVia) ?: "Not known"

    companion object {
        fun viaLabel(via: String?): String? = when (via) {
            "uni-assist" -> "uni-assist"
            "direct" -> "University portal"
            "vpd" -> "VPD from uni-assist, then university portal"
            else -> null
        }
    }
}

/** A subject area for the filters; [match] is searched in the programme's field and name. */
data class Subject(val id: String, val label: String, val match: Regex)

/** Everything in program-details.json. */
class ProgramDetails(
    val note: String,
    val subjects: List<Subject>,
    private val byId: Map<String, ProgramFacts>,
) {
    val count: Int get() = byId.size

    fun factsFor(p: Program): ProgramFacts {
        byId[p.id]?.let { return if (it.intakes.isEmpty()) it.copy(intakes = p.intakes) else it }
        if (p.ects == 0 && p.requirements.isBlank()) return ProgramFacts(FactStatus.Listing, p.intakes)
        val via = if (p.uniAssist) "uni-assist" else "direct"
        return ProgramFacts(
            status = FactStatus.Estimate,
            intakes = p.intakes,
            applyVia = via,
            ieltsMin = p.ieltsMin,
            tuitionPerSemester = p.tuitionPerSemester,
            semesterContribution = p.semesterContribution.takeIf { it > 0 },
            background = p.requirements.ifBlank { null },
            deadlines = listOf(Intake.Winter to p.winterDeadline, Intake.Summer to p.summerDeadline).mapNotNull { (semester, text) ->
                val closes = Deadlines.monthDay(text)
                if (closes == null || semester !in p.intakes) null else ProgramDeadline(semester, null, closes, via, null)
            },
        )
    }

    companion object {
        const val FILE = "program-details.json"

        fun parse(text: String): ProgramDetails {
            val root = JSONObject(text)
            val subjects = root.optJSONArray("subjects").objects().map { Subject(it.getString("id"), it.getString("label"), Regex(it.getString("match"))) }
            val facts = root.getJSONArray("details").objects().associate { it.getString("id") to it.toFacts() }
            return ProgramDetails(root.optString("note"), subjects, facts)
        }

        private fun JSONObject.toFacts() = ProgramFacts(
            status = if (text("origin") == "daad") FactStatus.Daad else FactStatus.Verified,
            intakes = optJSONArray("intakes")?.let { a -> List(a.length()) { Intake.valueOf(a.getString(it)) } } ?: emptyList(),
            currentName = text("currentName"),
            applyVia = text("applyVia"),
            deadlines = optJSONArray("deadlines").objects().map {
                ProgramDeadline(Intake.valueOf(it.getString("semester")), it.text("opens"), it.getString("closes"), it.text("via"), it.number("year")?.toInt(), it.text("label"))
            },
            ieltsMin = number("ieltsMin"),
            toeflMin = number("toeflMin"),
            englishLevel = text("englishLevel"),
            minGermanGrade = number("minGermanGrade"),
            ectsRequired = optJSONArray("ectsRequired").objects().map { EctsRequirement(it.getString("area"), it.getString("group"), it.getDouble("ects")) },
            background = text("background"),
            tuitionPerSemester = number("tuitionPerSemester")?.toInt(),
            tuitionMin = number("tuitionMin")?.toInt(),
            tuitionNote = text("tuitionNote"),
            semesterContribution = number("semesterContribution")?.toInt(),
            applicationFee = number("applicationFee")?.toInt(),
            discontinued = optBoolean("discontinued"),
            note = text("note"),
            source = text("source"),
            lastChecked = text("lastChecked"),
        )

        private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else List(length()) { getJSONObject(it) }
        private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key).ifBlank { null }
        private fun JSONObject.number(key: String): Double? = if (isNull(key)) null else getDouble(key)
    }
}
