package com.example.medclock.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

val EVERY_WEEKDAY: Set<Int> = (1..7).toSet()
fun validWeekdays(days: Set<Int>): Boolean = days.isNotEmpty() && days.all { it in EVERY_WEEKDAY }
fun weekdayDescription(days: Set<Int>): String = if (days == EVERY_WEEKDAY) "Every day" else
    days.sorted().joinToString(", ") { DayOfWeek.of(it).getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()) }

/** ISO weekday numbers, Monday = 1. One occurrence per selected day and time. */
fun nextScheduledTime(now: LocalDateTime, time: LocalTime, days: Set<Int>, inclusive: Boolean = false): LocalDateTime? {
    if (!validWeekdays(days)) return null
    return (0L..7L).asSequence().map { now.toLocalDate().plusDays(it) }
        .filter { it.dayOfWeek.value in days }.map { it.atTime(time) }
        .firstOrNull { it.isAfter(now) || (inclusive && it == now) }
}

/** Compare actual instants to handle DST gaps/overlaps consistently with Android alarms. */
fun nextScheduledAlarm(now: ZonedDateTime, time: LocalTime, days: Set<Int>): ZonedDateTime? {
    if (!validWeekdays(days)) return null
    return (0L..7L).asSequence().map { now.toLocalDate().plusDays(it) }
        .filter { it.dayOfWeek.value in days }.map { it.atTime(time).atZone(now.zone) }
        .firstOrNull { it.isAfter(now) }
}

/** Count selected dates in [start, end), using full weeks rather than looping over years. */
fun selectedDateCount(start: LocalDate, end: LocalDate, days: Set<Int>): Long {
    val length = ChronoUnit.DAYS.between(start, end).coerceAtLeast(0)
    return length / 7 * days.size + (0L until length % 7).count { start.plusDays(it).dayOfWeek.value in days }
}
