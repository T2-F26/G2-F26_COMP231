package com.example.medclock.appointments

import java.time.Clock
import java.time.LocalDateTime

/** Persistence contract abstraction for reading and mutating appointment records. */
interface AppointmentPersistence {
    /** Retrieves an appointment record by its unique ID. */
    fun getAppointment(appointmentId: String): Appointment?

    /** Persists or updates an appointment record. */
    fun saveAppointment(appointment: Appointment): Boolean

    /** Updates doctor, location, and notes contact details for an appointment. */
    fun updateContactDetails(appointmentId: String, doctor: String, location: String, notes: String): Boolean
}

/**
 * Business repository managing appointment rescheduling and details modifications.
 * Coordinates persistence storage updates with alarm refresh actions.
 *
 * @property store Persistence store implementing [AppointmentPersistence].
 * @property scheduler Alarm scheduler contract implementing [ReminderScheduler].
 * @property clock System time provider, default to system default zone.
 */
class AppointmentRepository(
    private val store: AppointmentPersistence,
    private val scheduler: ReminderScheduler,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    /**
     * Reschedules an existing appointment to a new date and time.
     *
     * @param id Unique appointment identifier.
     * @param date New target visit date (`YYYY-MM-DD`).
     * @param time New target visit time (`HH:mm`).
     * @return [AppointmentResult] indicating outcome success or validation error details.
     */
    fun reschedule(id: String, date: String, time: String): AppointmentResult {
        val existing = store.getAppointment(id) ?: return AppointmentResult.NotFound
        val check = validateAppointmentReschedule(date, time, existing.date, existing.time, LocalDateTime.now(clock))
        if (check !is AppointmentRescheduleCheck.Valid) {
            return AppointmentResult.Invalid(
                mapOf(
                    FIELD_DATE_TIME to (appointmentRescheduleMessage(check) ?: "Invalid appointment date or time.")
                )
            )
        }
        val updated = existing.copy(date = check.date, time = check.time)
        if (!store.saveAppointment(updated)) return AppointmentResult.SaveFailed
        return finish(updated)
    }

    /**
     * Updates doctor, location, and notes for an existing appointment record.
     *
     * @param id Target appointment ID.
     * @param doctor Updated doctor name.
     * @param location Updated clinic/location.
     * @param notes Updated notes text.
     * @return [AppointmentResult] outcome.
     */
    fun updateDetails(id: String, doctor: String, location: String, notes: String): AppointmentResult {
        val existing = store.getAppointment(id) ?: return AppointmentResult.NotFound
        val errors = AppointmentValidator.validate(doctor, location, existing.date, existing.time)
        if (errors.isNotEmpty()) return AppointmentResult.Invalid(errors)
        if (!store.updateContactDetails(id, doctor, location, notes)) return AppointmentResult.SaveFailed
        val updated = store.getAppointment(id) ?: return AppointmentResult.NotFound
        return finish(updated)
    }

    private fun finish(updated: Appointment): AppointmentResult.Success {
        // Record persistence success is separate from reminder scheduling success.
        val reminder = runCatching { scheduler.refreshAppointmentReminder(updated.id) }
            .getOrDefault(AppointmentReminderResult.SCHEDULING_FAILED)
        return AppointmentResult.Success(updated, reminder)
    }

    companion object {
        /** Map error field key for combined date and time validation messages. */
        const val FIELD_DATE_TIME = "dateTime"
    }
}
