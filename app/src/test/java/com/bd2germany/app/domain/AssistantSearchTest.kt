package com.bd2germany.app.domain

import com.bd2germany.app.data.assistant.AssistantRepository
import com.bd2germany.app.data.guides.GuideContent
import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.Program
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The expected results are what docs/js/assistant-core.js gives for the same data. */
class AssistantSearchTest {
    private val facts = AssistantRepository.parse(File("src/main/assets/official-facts.json").readText())
    private val guides = GuideContent.parse(File("src/main/assets/guides.json").readText())
    private val programs = JSONObject(File("build/lists-for-tests/programs.json").readText()).getJSONArray("programs").let { a ->
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Program(
                o.getString("id"), o.getString("university"), o.getString("city"), o.getString("state"), "", o.getString("name"), Degree.valueOf(o.getString("degree")),
                o.getString("field"), "", emptyList(), null, null, null, null, null, false, 0, 0, 4, 0, o.getString("requirements"), o.getString("website"),
            )
        }
    }

    private fun ask(q: String, mode: AssistantMode = AssistantMode.Ask, limit: Int = 5) = AssistantSearch.findFacts(facts, mode, q, limit).map { it.id }

    @Test fun websiteAndAppUseTheSameFacts() =
        assertEquals(File("../docs/data/official-facts.json").readText(), File("src/main/assets/official-facts.json").readText())

    @Test fun questionsFindTheSameFactsAsTheWebsite() {
        assertEquals(listOf("visa-money"), ask("How much money do I need in the blocked account?"))
        assertEquals(listOf("work", "after-graduation"), ask("আমি কি পড়াশোনার পাশাপাশি কাজ করতে পারব?"))
        assertEquals(listOf("visa-documents", "visa-translations", "visa-csp", "visa-vfs", "visa-originals"), ask("What documents do I need for the student visa?"))
        assertEquals(emptyList<String>(), ask("the of and"))
    }

    @Test fun universityAndVisaRejectionsAreKeptApart() {
        assertEquals(listOf("formal-rejection", "ua-negative", "ua-result"), ask("Ihre Bewerbung wurde abgelehnt. Klage beim Verwaltungsgericht", AssistantMode.Rejection))
        assertEquals(
            listOf("visa-refused-options", "visa-refused-deadline", "visa-fee", "visa-csp", "visa-passport"),
            ask("Your application for a national visa has been refused", AssistantMode.Rejection),
        )
    }

    @Test fun guidesAreFoundByStep() = assertEquals(
        listOf("money:Sending money from Bangladesh", "money:How much?", "money:Open the account", "money:Other costs"),
        AssistantSearch.findGuideSteps(guides, "How much money do I need in the blocked account?", 4).map { "${it.guideId}:${it.title}" },
    )

    @Test fun programmesMatchTheSubjectAndDegree() {
        val found = AssistantSearch.findPrograms(programs.asReversed(), "Master's in textile engineering, CGPA 3.1, IELTS 6.5", 12)
        assertEquals("rwth-aachen-university-textile-engineering-4445", found.first().id)
        assertEquals(12, found.size)
        assertTrue(found.all { it.degree == Degree.Master })
        assertEquals("university-of-stuttgart-water-resources-engineering-and-management-warem-3678", found[9].id)
    }

    @Test fun personalDetailsAreRemovedButGradesStay() {
        val (text, removed) = AssistantSearch.redact("Name: Test Student\nPhone: +880 1712-345678\nReach me at test@example.com or +880 1712-345678, passport AB1234567.\nCGPA 3.45, IELTS 7.0, 2019-2023, €11,904, linkedin.com/in/test")
        assertEquals(
            "[personal detail removed]\n[personal detail removed]\nReach me at [email address removed] or [phone or ID number removed], passport [passport number removed].\n" +
                "CGPA 3.45, IELTS 7.0, 2019-2023, €11,904, [link removed]",
            text,
        )
        assertEquals("1 email address, 1 link, 2 personal details, 1 passport number, 1 phone or ID number", AssistantSearch.describe(removed))
    }
}
