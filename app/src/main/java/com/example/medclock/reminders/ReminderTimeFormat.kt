package com.example.medclock.reminders

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

private val STORED_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
    .withResolverStyle(ResolverStyle.STRICT)

/**
 * Parses a 24-hour time string (`HH:mm`) into a [LocalTime] instance.
 *
 * @param value Raw time string.
 * @return Parsed [LocalTime] or `null` if invalid.
 */
fun parseClockTime(value: String): LocalTime? =
    try {
        LocalTime.parse(value.trim(), STORED_TIME_FORMAT)
    } catch (e: DateTimeParseException) {
        null
    }

/**
 * Formats hour and minute integers into a 24-hour time string (`HH:mm`).
 *
 * @param hour Hour integer (0–23).
 * @param minute Minute integer (0–59).
 * @return Formatted 24-hour time string.
 */
fun formatClockTime(hour: Int, minute: Int): String =
    LocalTime.of(hour, minute).format(STORED_TIME_FORMAT)

/**
 * Formats a 24-hour time string (`HH:mm`) for UI display according to user 24-hour system setting.
 *
 * @param value Raw 24-hour time string.
 * @param is24Hour `true` for 24-hour format ("HH:mm"); `false` for 12-hour format ("h:mm a").
 * @param locale Target locale.
 * @return Formatted time string.
 */
fun displayClockTime(value: String, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
    val time = parseClockTime(value) ?: return value
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, locale))
}
