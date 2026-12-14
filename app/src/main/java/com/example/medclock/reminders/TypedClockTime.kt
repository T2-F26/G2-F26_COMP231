package com.example.medclock.reminders

import java.time.LocalTime

/**
 * Returns hour value formatted for 12-hour or 24-hour input fields.
 *
 * @param hour 24-hour integer (0–23).
 * @param is24Hour `true` for 24-hour mode; `false` for 12-hour mode.
 * @return Adjusted hour integer.
 */
internal fun displayInputHour(hour: Int, is24Hour: Boolean): Int =
    if (is24Hour) hour else (hour % 12).let { if (it == 0) 12 else it }

/**
 * Parses user typed hour and minute strings into a [LocalTime] without silently accepting invalid bounds.
 *
 * @param hour Hour string typed by user.
 * @param minute Minute string typed by user.
 * @param is24Hour `true` for 24-hour mode; `false` for 12-hour mode.
 * @param afternoon `true` if PM option selected in 12-hour mode; `false` if AM.
 * @return Validated [LocalTime] or `null` if input out of bounds.
 */
internal fun parseTypedClockTime(hour: String, minute: String, is24Hour: Boolean, afternoon: Boolean): LocalTime? {
    if (hour.length !in 1..2 || minute.length !in 1..2 ||
        !hour.all { it in '0'..'9' } || !minute.all { it in '0'..'9' }
    ) return null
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
