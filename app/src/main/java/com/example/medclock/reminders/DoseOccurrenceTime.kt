package com.example.medclock.reminders

import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Calculates epoch millisecond scheduled dose instant for an alarm on a specific calendar day.
 * Persisting this timestamp in the intent prevents delivery delays from shifting the assigned dose date.
 *
 * @param alarm ZonedDateTime of the scheduled alarm trigger.
 * @param doseTime 24-hour time string (`HH:mm`) of the dose.
 * @return Epoch milliseconds of the scheduled dose instant.
 */
internal fun scheduledDoseInstant(alarm: ZonedDateTime, doseTime: String): Long =
    alarm.toLocalDate().atTime(LocalTime.parse(doseTime)).atZone(alarm.zone).toInstant().toEpochMilli()

/**
 * Calculates epoch millisecond dose instant for legacy alarms where reminder time differed from dose time.
 *
 * @param now Current ZonedDateTime.
 * @param reminderTime 24-hour reminder time string.
 * @param doseTime 24-hour dose time string.
 * @return Epoch milliseconds of the dose instant.
 */
internal fun legacyDoseInstant(now: ZonedDateTime, reminderTime: String, doseTime: String): Long {
    var alarm = now.toLocalDate().atTime(LocalTime.parse(reminderTime)).atZone(now.zone)
    if (alarm.isAfter(now)) alarm = alarm.minusDays(1)
    return scheduledDoseInstant(alarm, doseTime)
}
