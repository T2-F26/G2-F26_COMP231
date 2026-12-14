package com.example.medclock.appointments

import java.time.LocalDateTime
import java.time.ZoneId

/** Sentinel value representing disabled appointment reminders (-1 minutes). */
internal const val NO_APPOINTMENT_REMINDER = -1

/** Maximum allowable appointment reminder lead time (7 days = 10,080 minutes). */
internal const val MAX_APPOINTMENT_LEAD_MINUTES = 10080

/** Option string indicating no reminder notification. */
internal const val REMINDER_NONE = "No reminder"

/** Option string indicating reminder notification deliverable at the exact appointment visit time. */
internal const val REMINDER_AT_VISIT = "At appointment time"

/** Supported list of appointment lead units and options. */
internal val reminderLeadUnits = listOf("minutes", "hours", "days", REMINDER_AT_VISIT, REMINDER_NONE)

/**
 * Converts a user-entered reminder lead interval and unit into total lead minutes.
 *
 * @param amount Numeric interval string entered by the user.
 * @param unit Selected reminder unit option ("minutes", "hours", "days", "At appointment time", "No reminder").
 * @return Total lead time in minutes, -1 if disabled ([REMINDER_NONE]), or `null` if input is invalid/out of bounds.
 */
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

/**
 * Converts a saved reminder lead time in minutes into editable form values (amount and unit).
 *
 * @param minutes Saved lead time in minutes.
 * @return A [Pair] containing the editable amount string and unit label.
 */
internal fun appointmentReminderDraft(minutes: Int): Pair<String, String> = when {
    minutes == NO_APPOINTMENT_REMINDER -> "30" to REMINDER_NONE
    minutes == 0 -> "30" to REMINDER_AT_VISIT
    minutes % 1440 == 0 -> (minutes / 1440).toString() to "days"
    minutes % 60 == 0 -> (minutes / 60).toString() to "hours"
    else -> minutes.toString() to "minutes"
}

/**
 * Formats a saved reminder lead time in minutes into a human-readable display label.
 *
 * @param minutes Saved lead time in minutes.
 * @return Formatted string suitable for UI display (e.g., "30 minutes before", "At appointment time").
 */
internal fun appointmentReminderLabel(minutes: Int): String {
    if (minutes == NO_APPOINTMENT_REMINDER) return REMINDER_NONE
    if (minutes == 0) return REMINDER_AT_VISIT
    val (amount, unit) = appointmentReminderDraft(minutes)
    return "$amount ${if (amount == "1") unit.removeSuffix("s") else unit} before"
}

/**
 * Determines whether a calculated reminder time for a visit is valid and strictly in the future relative to `now`.
 *
 * @param visit Scheduled visit time.
 * @param minutes Reminder lead minutes before the visit.
 * @param now Current timestamp.
 * @param zone Target time zone, defaulting to system default.
 * @return `true` if reminder is disabled or scheduled in the future; `false` if time has passed.
 */
internal fun appointmentReminderIsFuture(
    visit: LocalDateTime,
    minutes: Int,
    now: LocalDateTime,
    zone: ZoneId = ZoneId.systemDefault()
): Boolean =
    minutes == NO_APPOINTMENT_REMINDER || (minutes in 0..MAX_APPOINTMENT_LEAD_MINUTES &&
            visit.minusMinutes(minutes.toLong()).atZone(zone).toInstant().isAfter(now.atZone(zone).toInstant()))
