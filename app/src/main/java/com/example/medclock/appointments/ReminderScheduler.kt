package com.example.medclock.appointments

/**
 * Seam between appointment storage and the device notification system.
 * The notification owners (US-21 / US-22 tasks) implement this with AlarmManager /
 * WorkManager; this file only defines what the appointment code needs from them.
 */
interface ReminderScheduler {
    /** Schedule (or replace) the single pending reminder for [appointment] at its reminderTime. */
    fun scheduleAppointmentReminder(appointment: Appointment)

    /** Cancel any pending reminder for the appointment. Must be safe when none exists. */
    fun cancelAppointmentReminder(appointmentId: String)
}
