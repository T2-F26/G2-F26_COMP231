package com.example.medclock.schedule

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Schedule definition for ordering medication reminder cards on the main medication list.
 *
 * @property medicationId Target medication identifier.
 * @property alertTimes List of 24-hour alert times (`HH:mm`).
 * @property weekdays Set of active ISO weekday numbers (1 = Monday, 7 = Sunday).
 * @property enabled Whether reminders are enabled for this medication.
 */
data class MedicationReminderSchedule(
    val medicationId: String,
    val alertTimes: List<String>,
    val weekdays: Set<Int> = EVERY_WEEKDAY,
    val enabled: Boolean = true
)

/**
 * Represents a row item ordering result on the medication list.
 *
 * @property medicationId Target medication identifier.
 * @property enabled Reminder enablement status.
 * @property nextReminder Calculated next reminder [ZonedDateTime], or `null` if unscheduled/disabled.
 */
data class MedicationReminderRow(
    val medicationId: String,
    val enabled: Boolean,
    val nextReminder: ZonedDateTime?
)

/**
 * Calculates the earliest upcoming reminder timestamp for a medication schedule.
 *
 * @param schedule [MedicationReminderSchedule] instance.
 * @param now Current reference [ZonedDateTime].
 * @return Earliest upcoming [ZonedDateTime] or `null` if none found/disabled.
 */
fun nextMedicationReminder(schedule: MedicationReminderSchedule, now: ZonedDateTime): ZonedDateTime? {
    if (!schedule.enabled) return null
    return schedule.alertTimes.asSequence()
        .mapNotNull { runCatching { LocalTime.parse(it) }.getOrNull() }
        .mapNotNull { nextScheduledAlarm(now, it, schedule.weekdays) }
        .minByOrNull { it.toInstant() }
}

/**
 * ============================================================================
 * ALGORITHM: Medication List Sorting Algorithm
 * ============================================================================
 * Orders medication list cards such that medications with upcoming reminders
 * appear first in chronological order, followed by unscheduled or disabled medications.
 *
 * Steps:
 * 1. Computes `nextMedicationReminder` for each medication schedule.
 * 2. Sorts items primary by `nextReminder == null` (upcoming items first).
 * 3. Sorts secondary by `nextReminder` instant value.
 * ============================================================================
 *
 * @param schedules List of medication schedules.
 * @param now Reference current timestamp.
 * @return Sorted list of [MedicationReminderRow] items.
 */
fun orderMedicationReminders(
    schedules: List<MedicationReminderSchedule>,
    now: ZonedDateTime
): List<MedicationReminderRow> =
    schedules.map { MedicationReminderRow(it.medicationId, it.enabled, nextMedicationReminder(it, now)) }
        .sortedWith(
            compareBy<MedicationReminderRow> { it.nextReminder == null }
                .thenBy { it.nextReminder?.toInstant() }
        )

/**
 * Formats a reminder timestamp into a user-friendly label (e.g., "Today, 8:00 AM", "Tomorrow, 8:00 AM").
 *
 * @param time Target reminder [ZonedDateTime].
 * @param now Current reference [ZonedDateTime].
 * @param locale Target locale.
 * @return Formatted reminder string.
 */
fun formatMedicationReminder(time: ZonedDateTime, now: ZonedDateTime, locale: Locale = Locale.getDefault()): String {
    val local = time.withZoneSameInstant(now.zone)
    val day = when (local.toLocalDate()) {
        now.toLocalDate() -> "Today"
        now.toLocalDate().plusDays(1) -> "Tomorrow"
        else -> local.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    }
    return "$day, ${local.format(DateTimeFormatter.ofPattern("h:mm a", locale))}"
}
