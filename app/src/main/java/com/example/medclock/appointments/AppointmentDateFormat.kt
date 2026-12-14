package com.example.medclock.appointments

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Formats an ISO date string (`YYYY-MM-DD`) into a user-friendly display date label
 * (e.g., "Wednesday, December 2, 2026").
 *
 * @param value ISO date string formatted as `YYYY-MM-DD`.
 * @param locale Target locale for day and month names, defaulting to system locale.
 * @return Formatted human-readable date string, or the raw input value if parsing fails.
 */
fun displayAppointmentDate(
    value: String,
    locale: Locale = Locale.getDefault()
): String =
    try {
        LocalDate.parse(value.trim())
            .format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale))
    } catch (e: DateTimeParseException) {
        value
    }
