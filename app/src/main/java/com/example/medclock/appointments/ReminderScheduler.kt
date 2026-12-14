package com.example.medclock.appointments

/** Scheduling contract implemented by appointment reminder alarm managers. */
fun interface ReminderScheduler {
    /**
     * Refreshes or reschedules an appointment reminder alarm following record modifications.
     *
     * @param appointmentId Unique identifier of the target appointment.
     * @return [AppointmentReminderResult] outcome of the scheduling attempt.
     */
    fun refreshAppointmentReminder(appointmentId: String): AppointmentReminderResult
}

/**
 * Result status enumeration returned when attempting to schedule or refresh an appointment reminder.
 */
enum class AppointmentReminderResult {
    /** Exact alarm permission granted; alarm scheduled to fire precisely on time. */
    SCHEDULED_EXACT,

    /** Inexact alarm fallback used because exact alarm permission is not held; delivery may be delayed. */
    SCHEDULED_INEXACT,

    /** Target appointment record was not found in persistence storage. */
    APPOINTMENT_NOT_FOUND,

    /** Appointment date or time parsing failed or was malformed. */
    INVALID_APPOINTMENT_TIME,

    /** Calculated reminder time has already passed; cannot schedule alarm in the past. */
    REMINDER_TIME_PASSED,

    /** Reminder is explicitly disabled by the user for this appointment. */
    REMINDER_DISABLED,

    /** System [android.app.AlarmManager] call or pending intent creation failed. */
    SCHEDULING_FAILED
}
