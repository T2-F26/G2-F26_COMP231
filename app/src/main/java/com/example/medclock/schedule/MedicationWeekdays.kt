package com.example.medclock.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Constant set representing all seven ISO weekdays (1 = Monday through 7 = Sunday). */
val EVERY_WEEKDAY: Set<Int> = (1..7).toSet()

/**
 * Validates whether a set of weekday integers contains valid ISO weekday numbers (1..7) and is non-empty.
 *
 * @param days Set of day integers.
 * @return `true` if valid; `false` otherwise.
 */
fun validWeekdays(days: Set<Int>): Boolean = days.isNotEmpty() && days.all { it in EVERY_WEEKDAY }

/**
 * Returns a human-readable summary description of active weekdays (e.g., "Every day" or "Mon, Wed, Fri").
 *
 * @param days Set of active ISO weekday numbers.
 * @return Formatted summary string.
 */
fun weekdayDescription(days: Set<Int>): String = if (days == EVERY_WEEKDAY) "Every day" else
    days.sorted().joinToString(", ") {
        DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
    }

/**
 * ============================================================================
 * ALGORITHM: Next Scheduled Time Calculation Algorithm
 * ============================================================================
 * Calculates the next upcoming occurrence of a dose time based on active weekdays.
 *
 * Steps:
 * 1. Checks that [days] contains valid ISO weekdays.
 * 2. Scans forward up to 7 calendar days starting from [now]'s date.
 * 3. Filters for dates matching selected weekdays (`dayOfWeek.value in days`).
 * 4. Combines matching date with dose [time].
 * 5. Returns the first datetime strictly after [now] (or inclusive if [inclusive] is true).
 * ============================================================================
 *
 * @param now Reference current [LocalDateTime].
 * @param time Daily dose [LocalTime].
 * @param days Active ISO weekdays set.
 * @param inclusive Whether to include exact current time matches.
 * @return Next [LocalDateTime] occurrence or `null`.
 */
fun nextScheduledTime(now: LocalDateTime, time: LocalTime, days: Set<Int>, inclusive: Boolean = false): LocalDateTime? {
    if (!validWeekdays(days)) return null
    return (0L..7L).asSequence().map { now.toLocalDate().plusDays(it) }
        .filter { it.dayOfWeek.value in days }.map { it.atTime(time) }
        .firstOrNull { it.isAfter(now) || (inclusive && it == now) }
}

/**
 * Calculates the next scheduled alarm instant as a zoned timestamp, handling DST transitions consistently.
 *
 * @param now Reference [ZonedDateTime].
 * @param time Target daily [LocalTime].
 * @param days Active ISO weekdays set.
 * @return Next zoned alarm instant or `null`.
 */
fun nextScheduledAlarm(now: ZonedDateTime, time: LocalTime, days: Set<Int>): ZonedDateTime? {
    if (!validWeekdays(days)) return null
    return (0L..7L).asSequence().map { now.toLocalDate().plusDays(it) }
        .filter { it.dayOfWeek.value in days }.map { it.atTime(time).atZone(now.zone) }
        .firstOrNull { it.isAfter(now) }
}

/**
 * Counts total selected active weekday occurrences between [start] (inclusive) and [end] (exclusive).
 * Uses full-week mathematical division to bound execution time over large date ranges.
 *
 * @param start Start date (inclusive).
 * @param end End date (exclusive).
 * @param days Active weekdays set.
 * @return Total occurrence count.
 */
fun selectedDateCount(start: LocalDate, end: LocalDate, days: Set<Int>): Long {
    val length = ChronoUnit.DAYS.between(start, end).coerceAtLeast(0)
    return length / 7 * days.size + (0L until length % 7).count { start.plusDays(it).dayOfWeek.value in days }
}
