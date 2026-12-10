package com.example.medclock.appointments

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

sealed interface AppointmentRescheduleCheck {
    data class Valid(val dateTime: LocalDateTime) : AppointmentRescheduleCheck {
        val date: String get() = formatAppointmentRescheduleDate(dateTime.toLocalDate())
        val time: String get() = formatAppointmentRescheduleTime(dateTime.toLocalTime())
    }

    data object InvalidDate : AppointmentRescheduleCheck
    data object InvalidTime : AppointmentRescheduleCheck
    data object InPast : AppointmentRescheduleCheck
    data object Unchanged : AppointmentRescheduleCheck
}

private val rescheduleDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
private val rescheduleTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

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

fun appointmentRescheduleMessage(check: AppointmentRescheduleCheck): String? = when (check) {
    is AppointmentRescheduleCheck.Valid -> null
    AppointmentRescheduleCheck.InvalidDate -> "Choose a valid date."
    AppointmentRescheduleCheck.InvalidTime -> "Choose a valid time."
    AppointmentRescheduleCheck.InPast -> "Choose a date and time in the future."
    AppointmentRescheduleCheck.Unchanged -> "Pick a new date or time to reschedule."
}

fun parseAppointmentRescheduleDate(value: String): LocalDate? = try {
    LocalDate.parse(value.trim(), rescheduleDateFormat)
} catch (_: DateTimeParseException) {
    null
}

fun parseAppointmentRescheduleTime(value: String): LocalTime? = try {
    LocalTime.parse(value.trim(), rescheduleTimeFormat)
} catch (_: DateTimeParseException) {
    null
}

fun formatAppointmentRescheduleDate(date: LocalDate): String = date.format(rescheduleDateFormat)

fun formatAppointmentRescheduleTime(time: LocalTime): String = time.format(rescheduleTimeFormat)
