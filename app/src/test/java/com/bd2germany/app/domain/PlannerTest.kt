package com.bd2germany.app.domain

import com.bd2germany.app.data.programs.Degree
import com.bd2germany.app.data.programs.FactStatus
import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramDeadline
import com.bd2germany.app.data.programs.ProgramDetails
import com.bd2germany.app.data.programs.ProgramFacts
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class PlannerTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val details = ProgramDetails.parse(File("src/main/assets/program-details.json").readText())

    private fun program(id: String, ects: Int = 120, requirements: String = "x") = Program(
        id, "Uni", "Bonn", "NRW", "University", "M.Sc. Computer Science", Degree.Master, "Computer Science", "English", listOf(Intake.Winter),
        "15 Jul", null, 6.5, null, null, false, 0, 0, 4, ects, requirements, "https://example.org",
    )

    @Test fun datesBelongToTheRightIntake() {
        val (winter, summer) = details.factsFor(program("ubonn-cs")).deadlines
        Deadlines.next(winter, today).let { assertEquals("2027-05-01", it.closes.toString()); assertTrue(it.confirmed) }
        // Summer 2027 already closed, so the next one is for 2028 and only expected.
        Deadlines.next(summer, today).let { assertEquals("2027-11-01", it.closes.toString()); assertEquals("Summer 2028", it.intake); assertFalse(it.confirmed) }
        val early = ProgramDeadline(Intake.Winter, "10-01", "11-15", null, null)
        Deadlines.next(early, today).let { assertEquals("2027-10-01", it.opens.toString()); assertEquals("2027-11-15", it.closes.toString()); assertEquals("Winter 2028", it.intake) }
        val acrossNewYear = ProgramDeadline(Intake.Summer, "11-01", "01-15", null, 2027)
        Deadlines.next(acrossNewYear, today).let { assertEquals("2026-11-01", it.opens.toString()); assertEquals("2027-01-15", it.closes.toString()) }
        assertEquals(listOf("Summer 2027", "Winter 2027", "Summer 2028"), Deadlines.upcomingIntakes(today).map { it.label })
    }

    @Test fun readsTypedDates() {
        assertEquals("2027-01-15", Deadlines.parse("15 Jan", today).toString())
        assertEquals("2027-07-05", Deadlines.parse("July 5, 2027", today).toString())
        assertEquals("2027-03-15", Deadlines.parse("15.03.2027", today).toString())
        assertNull(Deadlines.parse("31 Feb", today))
        assertNull(Deadlines.parse("Rolling (check website)", today))
        assertEquals("07-15", Deadlines.monthDay("15 Jul"))
    }

    @Test fun placeholdersAreUnknown() {
        val listing = details.factsFor(program("not-checked", ects = 0, requirements = ""))
        assertEquals(FactStatus.Listing, listing.status)
        assertNull(listing.tuitionPerSemester)
        assertNull(listing.applyVia)
        assertEquals(FactStatus.Estimate, details.factsFor(program("not-checked")).status)
    }

    @Test fun daadFactsAreCreditedAndUsed() {
        val json = """{"note":"","subjects":[],"details":[{"id":"d","origin":"daad","source":"https://www2.daad.de/x","lastChecked":"2027-01-02","ieltsMin":6.5,"deadlines":[]}]}"""
        val f = ProgramDetails.parse(json).factsFor(program("d", ects = 0, requirements = ""))
        assertEquals(FactStatus.Daad, f.status)
        assertTrue(f.isSourced)
        assertEquals(listOf(Intake.Winter), f.intakes)
        assertNull(f.tuitionPerSemester)
        assertTrue(program("d").copy(website = "https://www2.daad.de/x").fromDaad)
        assertFalse(program("d").copy(website = "https://notdaad.de/x").fromDaad)
    }

    @Test fun matchesRequirements() {
        val f = details.factsFor(program("ubonn-cs"))
        val s = ProgramMatcher.Student(1.8, ProgramMatcher.Test.Ielts, 6.5, 160.0, mapOf("math" to 16.0, "cs" to 10.0))
        val checks = ProgramMatcher.check(s, f)
        assertEquals(ProgramMatcher.State.No, checks.first { it.label == "English" }.state) // Bonn needs 7.0
        assertEquals(ProgramMatcher.State.Ok, checks.first { it.text.startsWith("Mathematics") }.state) // 16 credits = 18 ECTS
        assertEquals(ProgramMatcher.State.No, checks.first { it.text.startsWith("Programming") }.state)
        assertEquals(ProgramMatcher.Verdict.Gap, ProgramMatcher.verdict(f, checks))
    }

    @Test fun fullerEntriesComeFirstAmongEqualMatches() {
        val facts = mapOf(
            "a" to ProgramFacts(FactStatus.Verified, emptyList()),
            "b" to ProgramFacts(FactStatus.Verified, emptyList(), tuitionPerSemester = 0, semesterContribution = 300),
        )
        assertEquals(2, facts.getValue("b").knownPoints)
        val student = ProgramMatcher.Student(null, ProgramMatcher.Test.Ielts, null, 160.0, emptyMap())
        val found = ProgramMatcher.find(listOf(program("a"), program("b")), { facts.getValue(it.id) }, student, ProgramMatcher.Filters(Degree.Master, null, null, null, null))
        assertEquals(listOf("b", "a"), found.map { it.program.id })
    }

    @Test fun everyCheckedProgrammeExistsAndHasASource() {
        val programs = JSONObject(File("src/main/assets/programs.json").readText()).getJSONArray("programs")
        val ids = List(programs.length()) { programs.getJSONObject(it).getString("id") }.toSet()
        val rows = JSONObject(File("src/main/assets/program-details.json").readText()).getJSONArray("details")
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            assertTrue(o.getString("id"), o.getString("id") in ids)
            assertTrue(o.getString("source").startsWith("http"))
            LocalDate.parse(o.getString("lastChecked"))
        }
        // The website and the app must show the same facts.
        assertEquals(File("src/main/assets/program-details.json").readText(), File("../docs/data/program-details.json").readText())
    }

    @Test fun remindersComeUpOnce() {
        val date = LocalDate.of(2027, 1, 15)
        val now = LocalDateTime.of(2026, 12, 26, 12, 0)
        assertEquals(setOf(30), ReminderPlan.past(date, now))
        assertEquals(LocalDateTime.of(2027, 1, 1, 9, 0), ReminderPlan.next(listOf(date), now))
        val later = LocalDateTime.of(2027, 1, 1, 9, 5)
        assertTrue(ReminderPlan.isDue(date, setOf(30), later))
        assertFalse(ReminderPlan.isDue(date, setOf(30, 14), later))
        assertFalse(ReminderPlan.isDue(date, setOf(30), LocalDateTime.of(2027, 1, 16, 9, 0)))
    }
}
