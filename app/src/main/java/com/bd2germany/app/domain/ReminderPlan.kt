package com.bd2germany.app.domain

import java.time.LocalDate
import java.time.LocalDateTime

/** Decides when a deadline reminder is due: 30, 14, 7 and 1 days before, at 9:00 on the phone's clock. */
object ReminderPlan {
    val LEAD_DAYS = listOf(30, 14, 7, 1)
    private const val HOUR = 9

    fun alertAt(date: LocalDate, lead: Int): LocalDateTime = date.minusDays(lead.toLong()).atTime(HOUR, 0)

    /** Alerts that are already behind us. They are marked as done when a reminder is created. */
    fun past(date: LocalDate, now: LocalDateTime): Set<Int> = LEAD_DAYS.filter { alertAt(date, it) <= now }.toSet()

    /** True if an alert has come up that hasn't been shown, and the deadline is still ahead. */
    fun isDue(date: LocalDate, done: Set<Int>, now: LocalDateTime): Boolean =
        date >= now.toLocalDate() && (past(date, now) - done).isNotEmpty()

    /** The next alert after [now] for all reminders, or null when nothing is left to announce. */
    fun next(dates: List<LocalDate>, now: LocalDateTime): LocalDateTime? =
        dates.flatMap { d -> LEAD_DAYS.map { alertAt(d, it) } }.filter { it > now }.minOrNull()
}
