package com.bd2germany.app.domain

import com.bd2germany.app.data.programs.Intake
import com.bd2germany.app.data.programs.ProgramDeadline
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Turns the yearly dates universities publish into real dates (same rules as docs/js/facts.js). */
object Deadlines {

    data class IntakeYear(val semester: Intake, val year: Int) {
        val label: String get() = "${semester.name} $year"
    }

    data class Dated(
        val deadline: ProgramDeadline,
        val startYear: Int,
        val opens: LocalDate?,
        val closes: LocalDate,
        /** True when the university's page names this intake; otherwise it is the yearly date carried over. */
        val confirmed: Boolean,
    ) {
        val intake: String get() = "${deadline.semester.name} $startYear"
    }

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val ISO = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")
    private val DOTTED = Regex("""^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$""")
    private val DAY_FIRST = Regex("""^(\d{1,2})(?:st|nd|rd|th|\.)?\s+([a-z]{3,9})\.?,?\s*(\d{4})?$""")
    private val MONTH_FIRST = Regex("""^([a-z]{3,9})\.?\s+(\d{1,2})(?:st|nd|rd|th)?,?\s*(\d{4})?$""")
    private val LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun format(date: LocalDate): String = date.format(LONG)

    fun daysText(days: Long): String = when (days) {
        0L -> "today"
        1L -> "tomorrow"
        else -> "in $days days"
    }

    fun daysBetween(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)

    /** "15 Jul", "15 July 2027" or "2027-07-15" -> "07-15"; anything else -> null. */
    fun monthDay(text: String?): String? = parse(text, LocalDate.of(2024, 1, 1))?.toString()?.substring(5)

    /** Reads a deadline a student typed. Without a year it means the next time that day comes round. */
    fun parse(text: String?, today: LocalDate): LocalDate? {
        val s = text.orEmpty().trim().lowercase(Locale.ENGLISH)
        fun month(name: String) = MONTHS.indexOf(name.take(3)) + 1
        val (y, m, d) = ISO.find(s)?.destructured?.let { (y, m, d) -> Triple(y.toInt(), m.toInt(), d.toInt()) }
            ?: DOTTED.find(s)?.destructured?.let { (d, m, y) -> Triple(y.toInt(), m.toInt(), d.toInt()) }
            ?: DAY_FIRST.find(s)?.destructured?.let { (d, m, y) -> Triple(y.toIntOrNull(), month(m), d.toInt()) }
            ?: MONTH_FIRST.find(s)?.destructured?.let { (m, d, y) -> Triple(y.toIntOrNull(), month(m), d.toInt()) }
            ?: return null
        return runCatching {
            if (y != null) return LocalDate.of(y, m, d)
            val day = MonthDay.of(m, d)
            day.atYear(today.year).takeIf { it >= today } ?: day.atYear(today.year + 1)
        }.getOrNull()
    }

    /** Winter semesters start on 1 October and summer semesters on 1 April. */
    fun semesterStart(semester: Intake, year: Int): LocalDate = LocalDate.of(year, if (semester == Intake.Winter) 10 else 4, 1)

    private fun lastBefore(monthDay: String, limit: LocalDate, inclusive: Boolean): LocalDate {
        val day = MonthDay.parse("--$monthDay")
        val same = day.atYear(limit.year)
        return if (same < limit || (inclusive && same == limit)) same else day.atYear(limit.year - 1)
    }

    fun datesFor(d: ProgramDeadline, year: Int): Dated {
        val closes = lastBefore(d.closes, semesterStart(d.semester, year), inclusive = false)
        val opens = d.opens?.let { lastBefore(it, closes, inclusive = true) }
        return Dated(d, year, opens, closes, d.year == year)
    }

    /** The next closing date on or after [today], whichever intake it belongs to. */
    fun next(d: ProgramDeadline, today: LocalDate): Dated =
        generateSequence(today.year) { it + 1 }.map { datesFor(d, it) }.first { it.closes >= today }

    /** The next intakes that have not started yet, soonest first. */
    fun upcomingIntakes(today: LocalDate, count: Int = 3): List<IntakeYear> =
        generateSequence(today.year) { it + 1 }
            .flatMap { y -> sequenceOf(IntakeYear(Intake.Summer, y), IntakeYear(Intake.Winter, y)) }
            .filter { semesterStart(it.semester, it.year) > today }
            .take(count).toList()

    /** The next main deadline (optional early rounds don't count). */
    fun nextMain(deadlines: List<ProgramDeadline>, today: LocalDate, semester: Intake? = null): Dated? =
        deadlines.filter { it.label == null && (semester == null || it.semester == semester) }.map { next(it, today) }.minByOrNull { it.closes }
}
