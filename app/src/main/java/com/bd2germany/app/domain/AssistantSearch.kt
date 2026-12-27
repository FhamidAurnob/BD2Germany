package com.bd2germany.app.domain

import com.bd2germany.app.data.guides.Guide
import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.Program
import java.text.Normalizer
import kotlin.math.ln

/** What a student can ask the study assistant for. [id] is the name the server knows. */
enum class AssistantMode(val id: String, val label: String, val needsDoc: Boolean) {
    Ask("ask", "Ask a question", false),
    Cv("cv", "Review my CV", true),
    Letter("letter", "Review my motivation letter", true),
    Rejection("rejection", "Explain a rejection", true),
    Programs("programs", "Suggest programmes", false),
}

/** A checked statement from an official page, shown word for word. */
data class OfficialFact(val id: String, val title: String, val text: String, val publisher: String, val url: String, val checked: String, val keywords: String)

/** One guide step, so that it can be found on its own. */
data class GuideHit(val guideId: String, val guide: String, val title: String, val body: String)

/**
 * Search and privacy helpers for the study assistant. Same rules as docs/js/assistant-core.js on the website,
 * so both must change together.
 */
object AssistantSearch {
    const val MAX_QUESTION = 1000
    const val MAX_DOC = 12000
    const val MAX_TURNS = 3
    const val MAX_TURN_TEXT = 1500

    private val STOP = (
        "a an and are as at be but by can do does for from germany german have how i if in into is it me my need of on or should so " +
            "student students study that the their them there this to university want was what when where which who why will with would you your about get tell please much many long"
        ).split(" ").toSet()
    private val WORD = Regex("""[\p{L}\p{M}\p{N}]+""")
    private val PLURAL = Regex("^[a-z]{4,}s$")

    fun words(text: String): List<String> = WORD.findAll(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFC))
        .map { m -> m.value.let { if (PLURAL.matches(it) && !it.endsWith("ss")) it.dropLast(1) else it } }
        .filter { it.length > 1 && it !in STOP }.toList()

    /** Ranks items by how many rare query words they contain. [fields] gives texts with their weights. */
    fun <T> search(items: List<T>, query: String, limit: Int, fields: (T) -> List<Pair<String, Int>>): List<T> {
        val q = words(query).distinct()
        if (q.isEmpty()) return emptyList()
        val docs = items.map { item -> fields(item).map { (text, weight) -> words(text).toSet() to weight } }
        val rarity = q.associateWith { w ->
            val n = docs.count { d -> d.any { w in it.first } }
            if (n > 0) ln(1 + items.size.toDouble() / n) else 0.0
        }
        return items.indices
            .map { i -> i to q.sumOf { w -> rarity.getValue(w) * (docs[i].maxOfOrNull { (set, weight) -> if (w in set) weight else 0 } ?: 0) } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { items[it.first] }
    }

    // Facts that always matter for a kind of request, whatever the student typed.
    private val PINNED = mapOf(
        AssistantMode.Cv to listOf("visa-cv"),
        AssistantMode.Letter to listOf("visa-motivation", "visa-translations"),
        AssistantMode.Rejection to listOf("formal-rejection", "ua-negative", "ua-result", "visa-refused-options", "visa-refused-deadline"),
    )
    private val ABOUT_VISA = Regex("""\bvisa|visum|embassy|botschaft|remonstrat|ভিসা|দূতাবাস""", RegexOption.IGNORE_CASE)

    fun findFacts(facts: List<OfficialFact>, mode: AssistantMode, query: String, limit: Int): List<OfficialFact> {
        // A university's rejection and a visa refusal have different rules and courts, so each gets only its own facts.
        val visa = ABOUT_VISA.containsMatchIn(query)
        val allowed = facts.filter { f ->
            when (mode) {
                AssistantMode.Cv -> visa || !f.id.startsWith("visa-")
                AssistantMode.Rejection -> if (visa) !f.id.startsWith("ua-") && !f.id.startsWith("formal-") else !f.id.startsWith("visa-")
                else -> true
            }
        }
        val pinned = PINNED[mode].orEmpty().mapNotNull { id -> allowed.firstOrNull { it.id == id } }
        val found = search(allowed, query, limit) { listOf(it.title to 3, it.keywords to 2, it.text to 1) }
        return (pinned + found).distinct().take(limit)
    }

    fun findGuideSteps(guides: List<Guide>, query: String, limit: Int): List<GuideHit> =
        search(guides.flatMap { g -> g.steps.map { GuideHit(g.id, g.title, it.title, it.body) } }, query, limit) { listOf(it.title to 2, it.guide to 2, it.body to 1) }

    private val MASTER = Regex("""\bmaster|\bm\.?sc\b|মাস্টার""")
    private val BACHELOR = Regex("""\bafter hsc\b|\bbachelor'?s? (program|in)|ব্যাচেলর""")

    // Words about the student's level say nothing about the subject, but appear in many programme names.
    private val LEVEL = Regex("""\b(bachelor|master|degree|graduated|graduate|programme|program|course|cgpa|gpa|ielts|toefl|intake|winter|summer|fit|suit|best)('?s)?\b|\b[bm]\.?\s?(sc|a|eng)\b\.?|[\d.]+""")

    fun findPrograms(programs: List<Program>, query: String, limit: Int): List<Program> {
        val q = query.lowercase()
        // "bachelor" usually describes the degree a student already has, so only trust it without "master".
        val degree = if (MASTER.containsMatchIn(q)) Degree.Master else if (BACHELOR.containsMatchIn(q)) Degree.Bachelor else null
        return search(programs.filter { degree == null || it.degree == degree }, LEVEL.replace(q, " "), limit) {
            listOf(it.name to 3, it.field to 2, "${it.city} ${it.state} ${it.university}" to 1, it.requirements to 1)
        }
    }

    private val PRIVATE = listOf(
        "email address" to Regex("""[\w.+\-]+@[\w\-]+(?:\.[\w\-]+)+"""),
        "link" to Regex("""\b(?:https?://|www\.)\S+|\b(?:linkedin|facebook|github)\.com/\S+""", RegexOption.IGNORE_CASE),
        "personal detail" to Regex(
            """^[ \t]*(?:full name|name|address|present address|permanent address|date of birth|dob|birth date|passport(?: no| number)?|nid(?: no| number)?|father'?s name|mother'?s name|phone|mobile|নাম|ঠিকানা|জন্ম তারিখ)[ \t]*[:：].*$""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
        ),
        "passport number" to Regex("""\b[A-Z]{1,2}\d{7,8}\b"""),
        "phone or ID number" to Regex("""(?<![\d.])\+?\(?\d(?:[ ()\-]?\d){9,16}(?![\d.])"""),
    )

    /** Removes contact and identity details before text leaves the phone. Returns the text and what was removed. */
    fun redact(text: String): Pair<String, Map<String, Int>> {
        val removed = linkedMapOf<String, Int>()
        var out = text
        for ((label, regex) in PRIVATE) {
            out = regex.replace(out) {
                removed.merge(label, 1, Int::plus)
                "[$label removed]"
            }
        }
        return out to removed
    }

    /** "2 email addresses, 1 link" */
    fun describe(removed: Map<String, Int>): String = removed.entries.joinToString(", ") { (label, n) -> "$n $label${if (n == 1) "" else if (label.endsWith("s")) "es" else "s"}" }
}
