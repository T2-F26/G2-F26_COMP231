package com.example.medclock.appointments

import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class AppointmentRepositoryIntegrationTest {
    private val original = Appointment("one", "Dr. Old", "2030-02-02", "10:00", "Dr. Old", "Clinic A", "Notes")
    private val other = original.copy(id = "two")
    private val clock = Clock.fixed(Instant.parse("2030-02-01T09:00:00Z"), ZoneOffset.UTC)

    private class MemoryStore(vararg records: Appointment) : AppointmentPersistence {
        val values = records.associateBy { it.id }.toMutableMap()
        var rejectSave = false
        override fun getAppointment(appointmentId: String) = values[appointmentId]
        override fun saveAppointment(appointment: Appointment): Boolean {
            if (rejectSave) return false
            values[appointment.id] = appointment
            return true
        }
        override fun updateContactDetails(appointmentId: String, doctor: String, location: String, notes: String): Boolean {
            val old = getAppointment(appointmentId) ?: return false
            return saveAppointment(old.copy(
                title = if (old.title == old.doctor || old.title.isBlank()) doctor.trim() else old.title,
                doctor = doctor.trim(), location = location.trim(), notes = notes.trim()
            ))
        }
    }

    @Test fun rescheduleSavesOnlySelectedRecordBeforeRefresh() {
        val store = MemoryStore(original, other)
        val refreshed = mutableListOf<String>()
        val repo = AppointmentRepository(store, ReminderScheduler { id ->
            check(store.getAppointment(id)?.date == "2030-02-03")
            check(store.getAppointment(id)?.time == "11:15")
            refreshed.add(id)
            AppointmentReminderResult.SCHEDULED_EXACT
        }, clock)
        val result = repo.reschedule(original.id, "2030-02-03", "11:15") as AppointmentResult.Success
        check(result.appointment == original.copy(date = "2030-02-03", time = "11:15"))
        check(result.reminder == AppointmentReminderResult.SCHEDULED_EXACT)
        check(store.getAppointment(other.id) == other)
        check(refreshed == listOf(original.id))
    }

    @Test fun invalidPastAndUnchangedDatesDoNotSaveOrRefresh() {
        val store = MemoryStore(original)
        var calls = 0
        val repo = AppointmentRepository(store, ReminderScheduler { calls++; AppointmentReminderResult.SCHEDULED_EXACT }, clock)
        listOf("2030-02-30" to "10:00", "2030-02-02" to "25:00", "2030-01-31" to "10:00",
            original.date to original.time).forEach { (date, time) ->
            check(repo.reschedule(original.id, date, time) is AppointmentResult.Invalid)
            check(store.getAppointment(original.id) == original)
        }
        check(calls == 0)
    }

    @Test fun contactEditPreservesVisitAndRefreshesOnlySelectedRecord() {
        val store = MemoryStore(original, other)
        val refreshed = mutableListOf<String>()
        val repo = AppointmentRepository(store, ReminderScheduler { id ->
            check(store.getAppointment(id)?.doctor == "Dr. New")
            refreshed.add(id)
            AppointmentReminderResult.SCHEDULED_INEXACT
        }, clock)
        val result = repo.updateDetails(original.id, " Dr. New ", "Clinic B", "New notes") as AppointmentResult.Success
        check(result.appointment == original.copy(title = "Dr. New", doctor = "Dr. New", location = "Clinic B", notes = "New notes"))
        check(result.reminder == AppointmentReminderResult.SCHEDULED_INEXACT)
        check(store.getAppointment(other.id) == other)
        check(refreshed == listOf(original.id))
    }

    @Test fun invalidContactsAndMissingRecordDoNotRefresh() {
        val store = MemoryStore(original)
        var calls = 0
        val repo = AppointmentRepository(store, ReminderScheduler { calls++; AppointmentReminderResult.SCHEDULED_EXACT }, clock)
        check(repo.updateDetails(original.id, "", "Clinic", "") is AppointmentResult.Invalid)
        check(repo.updateDetails(original.id, "Dr. New", " ", "") is AppointmentResult.Invalid)
        check(repo.updateDetails("missing", "Dr. New", "Clinic", "") == AppointmentResult.NotFound)
        check(repo.reschedule("missing", "2030-02-03", "11:15") == AppointmentResult.NotFound)
        check(calls == 0)
        check(store.getAppointment(original.id) == original)
    }

    @Test fun failedSaveDoesNotChangeAlarm() {
        val store = MemoryStore(original).apply { rejectSave = true }
        var calls = 0
        val repo = AppointmentRepository(store, ReminderScheduler { calls++; AppointmentReminderResult.SCHEDULED_EXACT }, clock)
        check(repo.reschedule(original.id, "2030-02-03", "11:15") == AppointmentResult.SaveFailed)
        check(repo.updateDetails(original.id, "Dr. New", "Clinic B", "") == AppointmentResult.SaveFailed)
        check(calls == 0)
        check(store.getAppointment(original.id) == original)
    }

    @Test fun disabledReminderDoesNotInvalidateSuccessfulSave() {
        val store = MemoryStore(original)
        val repo = AppointmentRepository(store, ReminderScheduler { AppointmentReminderResult.REMINDER_DISABLED }, clock)
        val result = repo.reschedule(original.id, "2030-02-03", "11:15") as AppointmentResult.Success
        check(result.reminder == AppointmentReminderResult.REMINDER_DISABLED)
        check(store.getAppointment(original.id) == result.appointment)
    }

    @Test fun alarmFailureDoesNotMisreportSuccessfulPersistence() {
        val store = MemoryStore(original)
        val repo = AppointmentRepository(store, ReminderScheduler { error("Alarm unavailable") }, clock)
        val result = repo.reschedule(original.id, "2030-02-03", "11:15") as AppointmentResult.Success
        check(result.reminder == AppointmentReminderResult.SCHEDULING_FAILED)
        check(store.getAppointment(original.id) == result.appointment)
    }
}
