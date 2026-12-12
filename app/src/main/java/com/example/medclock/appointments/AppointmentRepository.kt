package com.example.medclock.appointments

import java.time.Clock
import java.time.LocalDateTime

/** Shared storage contract; the production implementation is AppointmentStore. */
interface AppointmentPersistence {
    fun getAppointment(appointmentId: String): Appointment?
    fun saveAppointment(appointment: Appointment): Boolean
    fun updateContactDetails(appointmentId: String, doctor: String, location: String, notes: String): Boolean
}

/**
 * Updates existing appointment records using the shared persistence contract.
 * Reminder enablement and lead time remain owned by the existing scheduler and timing store.
 * No second preference store or data format is introduced.
 */
class AppointmentRepository(
    private val store: AppointmentPersistence,
    private val scheduler: ReminderScheduler,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    fun reschedule(id: String, date: String, time: String): AppointmentResult {
        val existing = store.getAppointment(id) ?: return AppointmentResult.NotFound
        val check = validateAppointmentReschedule(date, time, existing.date, existing.time, LocalDateTime.now(clock))
        if (check !is AppointmentRescheduleCheck.Valid) {
            return AppointmentResult.Invalid(mapOf(FIELD_DATE_TIME to
                (appointmentRescheduleMessage(check) ?: "Invalid appointment date or time.")))
        }
        val updated = existing.copy(date = check.date, time = check.time)
        if (!store.saveAppointment(updated)) return AppointmentResult.SaveFailed
        return finish(updated)
    }

    fun updateDetails(id: String, doctor: String, location: String, notes: String): AppointmentResult {
        val existing = store.getAppointment(id) ?: return AppointmentResult.NotFound
        val errors = AppointmentValidator.validate(doctor, location, existing.date, existing.time)
        if (errors.isNotEmpty()) return AppointmentResult.Invalid(errors)
        if (!store.updateContactDetails(id, doctor, location, notes)) return AppointmentResult.SaveFailed
        val updated = store.getAppointment(id) ?: return AppointmentResult.NotFound
        return finish(updated)
    }

    private fun finish(updated: Appointment): AppointmentResult.Success {
        // Save success is distinct from scheduling success: never imply that a failed alarm rolled back the record.
        val reminder = runCatching { scheduler.refreshAppointmentReminder(updated.id) }
            .getOrDefault(AppointmentReminderResult.SCHEDULING_FAILED)
        return AppointmentResult.Success(updated, reminder)
    }

    companion object {
        const val FIELD_DATE_TIME = "dateTime"
    }
}
