package com.example.medclock.appointments

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/**
 * Represents validation check results when rescheduling an appointment.
 */
sealed interface AppointmentRescheduleCheck {
    /**
     * Reschedule inputs are valid and in the future.
     *
     * @property dateTime Target combined [LocalDateTime].
     */
    data class Valid(val dateTime: LocalDateTime) : AppointmentRescheduleCheck {
        /** Formatted ISO date string `YYYY-MM-DD`. */
        val date: String get() = formatAppointmentRescheduleDate(dateTime.toLocalDate())

        /** Formatted 24-hour time string `HH:mm`. */
        val time: String get() = formatAppointmentRescheduleTime(dateTime.toLocalTime())
    }

    /** Provided date string could not be parsed as a valid ISO date. */
    data object InvalidDate : AppointmentRescheduleCheck

    /** Provided time string could not be parsed as a valid 24-hour time. */
    data object InvalidTime : AppointmentRescheduleCheck

    /** Target date and time are in the past relative to current time. */
    data object InPast : AppointmentRescheduleCheck

    /** Selected date and time are identical to the currently saved date and time. */
    data object Unchanged : AppointmentRescheduleCheck
}

private val rescheduleDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)

private val rescheduleTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

/**
 * Validates new appointment reschedule date and time inputs against current saved values and system time.
 *
 * @param date Proposed date string (`YYYY-MM-DD`).
 * @param time Proposed time string (`HH:mm`).
 * @param currentDate Currently saved date string.
 * @param currentTime Currently saved time string.
 * @param now Current reference system timestamp.
 * @return [AppointmentRescheduleCheck] result.
 */
fun validateAppointmentReschedule(
    date: String,
    time: String,
    currentDate: String,
    currentTime: String,
    now: LocalDateTime
): AppointmentRescheduleCheck {
    val newDate = parseAppointmentRescheduleDate(date) ?: return AppointmentRescheduleCheck.InvalidDate
    val newTime = parseAppointmentRescheduleTime(time) ?: return AppointmentRescheduleCheck.InvalidTime
    val newDateTime = LocalDateTime.of(newDate, newTime)

    val savedDate = parseAppointmentRescheduleDate(currentDate)
    val savedTime = parseAppointmentRescheduleTime(currentTime)
    if (savedDate != null && savedTime != null && newDateTime == LocalDateTime.of(savedDate, savedTime)) {
        return AppointmentRescheduleCheck.Unchanged
    }
    if (!newDateTime.isAfter(now)) return AppointmentRescheduleCheck.InPast
    return AppointmentRescheduleCheck.Valid(newDateTime)
}

/**
 * Maps an [AppointmentRescheduleCheck] state to a user-facing validation error message.
 *
 * @param check Validation result state.
 * @return Localized description message, or `null` if valid.
 */
fun appointmentRescheduleMessage(check: AppointmentRescheduleCheck): String? = when (check) {
    is AppointmentRescheduleCheck.Valid -> null
    AppointmentRescheduleCheck.InvalidDate -> "Choose a valid date."
    AppointmentRescheduleCheck.InvalidTime -> "Choose a valid time."
    AppointmentRescheduleCheck.InPast -> "Choose a date and time in the future."
    AppointmentRescheduleCheck.Unchanged -> "Pick a new date or time to reschedule."
}

/**
 * Parses an ISO date string (`YYYY-MM-DD`) into a [LocalDate].
 *
 * @param value Raw date string.
 * @return Parsed [LocalDate] or `null` if parsing fails.
 */
fun parseAppointmentRescheduleDate(value: String): LocalDate? = try {
    LocalDate.parse(value.trim(), rescheduleDateFormat)
} catch (_: DateTimeParseException) {
    null
}

/**
 * Parses a 24-hour time string (`HH:mm`) into a [LocalTime].
 *
 * @param value Raw time string.
 * @return Parsed [LocalTime] or `null` if parsing fails.
 */
fun parseAppointmentRescheduleTime(value: String): LocalTime? = try {
    LocalTime.parse(value.trim(), rescheduleTimeFormat)
} catch (_: DateTimeParseException) {
    null
}

/**
 * Formats a [LocalDate] into an ISO date string (`YYYY-MM-DD`).
 *
 * @param date Target date.
 * @return Formatted date string.
 */
fun formatAppointmentRescheduleDate(date: LocalDate): String = date.format(rescheduleDateFormat)

/**
 * Formats a [LocalTime] into a 24-hour time string (`HH:mm`).
 *
 * @param time Target time.
 * @return Formatted time string.
 */
fun formatAppointmentRescheduleTime(time: LocalTime): String = time.format(rescheduleTimeFormat)
