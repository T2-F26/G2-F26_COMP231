package com.example.medclock.reminders

import java.time.LocalTime

internal fun displayInputHour(hour: Int, is24Hour: Boolean): Int =
    if (is24Hour) hour else (hour % 12).let { if (it == 0) 12 else it }

/** Convert a user's keyboard input without silently accepting invalid time values. */
internal fun parseTypedClockTime(hour: String, minute: String, is24Hour: Boolean, afternoon: Boolean): LocalTime? {
    if (hour.length !in 1..2 || minute.length !in 1..2 ||
        !hour.all { it in '0'..'9' } || !minute.all { it in '0'..'9' }) return null
    val h = hour.toIntOrNull() ?: return null
    val m = minute.toIntOrNull() ?: return null
    if (m !in 0..59) return null
    if (is24Hour) {
        if (h !in 0..23) return null
        return LocalTime.of(h, m)
    }
    if (h !in 1..12) return null
    return LocalTime.of(h % 12 + if (afternoon) 12 else 0, m)
}
