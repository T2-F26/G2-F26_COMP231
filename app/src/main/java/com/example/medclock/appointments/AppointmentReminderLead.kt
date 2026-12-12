package com.example.medclock.appointments

import java.time.LocalDateTime
import java.time.ZoneId

internal const val NO_APPOINTMENT_REMINDER = -1
internal const val MAX_APPOINTMENT_LEAD_MINUTES = 10080
internal const val REMINDER_NONE = "No reminder"
internal const val REMINDER_AT_VISIT = "At appointment time"
internal val reminderLeadUnits = listOf("minutes", "hours", "days", REMINDER_AT_VISIT, REMINDER_NONE)

internal fun appointmentReminderMinutes(amount: String, unit: String): Int? {
    if (unit == REMINDER_NONE) return NO_APPOINTMENT_REMINDER
    if (unit == REMINDER_AT_VISIT) return 0
    val value = amount.trim().toLongOrNull() ?: return null
    val multiplier = when (unit) {
        "minutes" -> 1L
        "hours" -> 60L
        "days" -> 1440L
        else -> return null
    }
    if (value < 1 || value > MAX_APPOINTMENT_LEAD_MINUTES / multiplier) return null
    return (value * multiplier).toInt()
}

internal fun appointmentReminderDraft(minutes: Int): Pair<String, String> = when {
    minutes == NO_APPOINTMENT_REMINDER -> "30" to REMINDER_NONE
    minutes == 0 -> "30" to REMINDER_AT_VISIT
    minutes % 1440 == 0 -> (minutes / 1440).toString() to "days"
    minutes % 60 == 0 -> (minutes / 60).toString() to "hours"
    else -> minutes.toString() to "minutes"
}

internal fun appointmentReminderLabel(minutes: Int): String {
    if (minutes == NO_APPOINTMENT_REMINDER) return REMINDER_NONE
    if (minutes == 0) return REMINDER_AT_VISIT
    val (amount, unit) = appointmentReminderDraft(minutes)
    return "$amount ${if (amount == "1") unit.removeSuffix("s") else unit} before"
}

internal fun appointmentReminderIsFuture(visit: LocalDateTime, minutes: Int, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    minutes == NO_APPOINTMENT_REMINDER || (minutes in 0..MAX_APPOINTMENT_LEAD_MINUTES &&
        visit.minusMinutes(minutes.toLong()).atZone(zone).toInstant().isAfter(now.atZone(zone).toInstant()))
