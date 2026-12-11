package com.example.medclock.appointments

import com.example.medclock.data.KeyValueStore
import com.example.medclock.data.RecordCodec
import java.time.Clock
import java.time.LocalDateTime

/**
 * Local storage for appointments.
 *
 * Sean's Iteration 2 tasks:
 *  - US-18: [reschedule] - save the new date/time and reschedule its future reminder.
 *  - US-19: [updateDetails] - save corrected doctor / location / notes.
 *
 * [add] is a minimal stand-in so this class is usable on its own; if the team's
 * Iteration 1 US-17 storage is merged, keep one repository and move these methods onto it.
 */
class AppointmentRepository(
    private val store: KeyValueStore,
    private val scheduler: ReminderScheduler,
    private val clock: Clock = Clock.systemDefaultZone()
) {

    /** US-15: appointments in chronological order. */
    fun getAll(): List<Appointment> = load().sortedBy { it.dateTime }

    fun get(id: String): Appointment? = load().firstOrNull { it.id == id }

    fun add(appointment: Appointment): AppointmentResult {
        val errors = validateDetails(appointment.doctor, appointment.location)
        if (errors.isNotEmpty()) return AppointmentResult.Invalid(errors)
        val clean = appointment.copy(
            doctor = appointment.doctor.trim(),
            location = appointment.location.trim(),
            notes = appointment.notes.trim()
        )
        persist(load() + clean)
        syncReminder(clean)
        return AppointmentResult.Success(clean)
    }

    /**
     * US-18. Rejects missing or past date/times and keeps the previous appointment intact.
     * On success the old pending reminder is replaced so it follows the new time only.
     */
    fun reschedule(id: String, newDateTime: LocalDateTime): AppointmentResult {
        val existing = get(id) ?: return AppointmentResult.NotFound
        if (!newDateTime.isAfter(LocalDateTime.now(clock))) {
            return AppointmentResult.Invalid(
                mapOf(FIELD_DATE_TIME to "Choose a date and time in the future.")
            )
        }
        return replace(existing.copy(dateTime = newDateTime))
    }

    /**
     * US-19. Doctor and location are required; notes are optional.
     * Invalid input saves nothing, so the previous valid record is preserved.
     * The reminder is refreshed because the notification text includes the doctor.
     */
    fun updateDetails(
        id: String,
        doctor: String,
        location: String,
        notes: String
    ): AppointmentResult {
        val existing = get(id) ?: return AppointmentResult.NotFound
        val errors = validateDetails(doctor, location)
        if (errors.isNotEmpty()) return AppointmentResult.Invalid(errors)
        return replace(
            existing.copy(doctor = doctor.trim(), location = location.trim(), notes = notes.trim())
        )
    }

    // ---- internals ----

    private fun replace(updated: Appointment): AppointmentResult {
        persist(load().map { if (it.id == updated.id) updated else it })
        syncReminder(updated)
        return AppointmentResult.Success(updated)
    }

    /** Always cancel first so the old time can never fire, then schedule only if still useful. */
    private fun syncReminder(appointment: Appointment) {
        scheduler.cancelAppointmentReminder(appointment.id)
        val trigger = appointment.reminderTime
        if (appointment.reminderEnabled && trigger.isAfter(LocalDateTime.now(clock))) {
            scheduler.scheduleAppointmentReminder(appointment)
        }
    }

    private fun validateDetails(doctor: String, location: String): Map<String, String> =
        buildMap {
            if (doctor.isBlank()) put(FIELD_DOCTOR, "Doctor is required.")
            if (location.isBlank()) put(FIELD_LOCATION, "Location is required.")
        }

    private fun load(): List<Appointment> =
        RecordCodec.decode(store.getString(KEY)).mapNotNull { f ->
            runCatching {
                if (f.size != 7) return@runCatching null
                Appointment(
                    id = f[0],
                    doctor = f[1],
                    location = f[2],
                    notes = f[3],
                    dateTime = LocalDateTime.parse(f[4]),
                    reminderEnabled = f[5].toBooleanStrict(),
                    reminderLeadMinutes = f[6].toLong()
                )
            }.getOrNull()
        }

    private fun persist(list: List<Appointment>) {
        store.putString(
            KEY,
            RecordCodec.encode(list.map {
                listOf(
                    it.id, it.doctor, it.location, it.notes, it.dateTime.toString(),
                    it.reminderEnabled.toString(), it.reminderLeadMinutes.toString()
                )
            })
        )
    }

    companion object {
        const val FIELD_DOCTOR = "doctor"
        const val FIELD_LOCATION = "location"
        const val FIELD_DATE_TIME = "dateTime"
        private const val KEY = "appointments"
    }
}
