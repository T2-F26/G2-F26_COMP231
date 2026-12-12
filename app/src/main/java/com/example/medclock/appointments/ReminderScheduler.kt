package com.example.medclock.appointments

/** Scheduling contract backed by the Android appointment scheduler. */
fun interface ReminderScheduler {
    fun refreshAppointmentReminder(appointmentId: String): AppointmentReminderResult
}

/**
 * Results returned when attempting to schedule
 * an appointment reminder.
 */
enum class AppointmentReminderResult {
    SCHEDULED_EXACT,
    SCHEDULED_INEXACT,
    APPOINTMENT_NOT_FOUND,
    INVALID_APPOINTMENT_TIME,
    REMINDER_TIME_PASSED,
    REMINDER_DISABLED,
    SCHEDULING_FAILED
}

