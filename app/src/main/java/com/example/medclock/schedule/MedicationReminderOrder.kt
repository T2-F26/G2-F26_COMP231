package com.example.medclock.schedule

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The configured alert times, not the prescribed dose times. */
data class MedicationReminderSchedule(
    val medicationId: String,
    val alertTimes: List<String>,
    val weekdays: Set<Int> = EVERY_WEEKDAY,
    val enabled: Boolean = true
)

data class MedicationReminderRow(
    val medicationId: String,
    val enabled: Boolean,
    val nextReminder: ZonedDateTime?
)

fun nextMedicationReminder(schedule: MedicationReminderSchedule, now: ZonedDateTime): ZonedDateTime? {
    if (!schedule.enabled) return null
    return schedule.alertTimes.asSequence()
        .mapNotNull { runCatching { LocalTime.parse(it) }.getOrNull() }
        .mapNotNull { nextScheduledAlarm(now, it, schedule.weekdays) }
        .minByOrNull { it.toInstant() }
}

/** One row per medication. Keep unscheduled and disabled records accessible at the end. */
fun orderMedicationReminders(schedules: List<MedicationReminderSchedule>, now: ZonedDateTime): List<MedicationReminderRow> =
    schedules.map { MedicationReminderRow(it.medicationId, it.enabled, nextMedicationReminder(it, now)) }
        .sortedWith(compareBy<MedicationReminderRow> { it.nextReminder == null }
            .thenBy { it.nextReminder?.toInstant() })

fun formatMedicationReminder(time: ZonedDateTime, now: ZonedDateTime, locale: Locale = Locale.getDefault()): String {
    val local = time.withZoneSameInstant(now.zone)
    val day = when (local.toLocalDate()) {
        now.toLocalDate() -> "Today"
        now.toLocalDate().plusDays(1) -> "Tomorrow"
        else -> local.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    }
    return "$day, ${local.format(DateTimeFormatter.ofPattern("h:mm a", locale))}"
}
