package com.example.medclock.reminders

import java.time.LocalTime
import java.time.ZonedDateTime

// Daily clock reminders refer to the dose on that scheduled alarm's calendar day.
// Persist this instant in the alarm so delayed delivery cannot change its date.
internal fun scheduledDoseInstant(alarm: ZonedDateTime, doseTime: String): Long =
    alarm.toLocalDate().atTime(LocalTime.parse(doseTime)).atZone(alarm.zone).toInstant().toEpochMilli()

internal fun legacyDoseInstant(now: ZonedDateTime, reminderTime: String, doseTime: String): Long {
    var alarm = now.toLocalDate().atTime(LocalTime.parse(reminderTime)).atZone(now.zone)
    if (alarm.isAfter(now)) alarm = alarm.minusDays(1)
    return scheduledDoseInstant(alarm, doseTime)
}
