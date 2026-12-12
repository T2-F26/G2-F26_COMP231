package com.example.medclock.appointments

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Exercises the real app store and Android alarm registry with isolated record IDs. */
@RunWith(AndroidJUnit4::class)
class AppointmentRepositoryDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = AppointmentStore(context)
    private val scheduler get() = AppointmentReminderScheduler(context)
    private val timing get() = AppointmentTimingStore(context)
    private val ids = mutableListOf<String>()

    private fun seed(): Appointment {
        val id = UUID.randomUUID().toString().also { ids.add(it) }
        val record = Appointment(id, "Dr. Test", LocalDate.now().plusDays(4).toString(),
            "10:30", "Dr. Test", "Clinic A", "Original notes")
        assertTrue(store.saveAppointment(record))
        assertTrue(timing.saveLeadTime(id, 45))
        return record
    }

    @After fun cleanup() {
        ids.forEach { id ->
            scheduler.setReminderEnabled(id, true)
            scheduler.cancelReminder(id)
            store.deleteAppointment(id)
            timing.removeLeadTime(id)
        }
    }

    @Test fun realReschedulePreservesLeadTimeAndRejectsOldAlarm() {
        val original = seed()
        val other = seed()
        val oldTrigger = requireNotNull(timing.calculateReminderTime(original, 45))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scheduler.scheduleReminder(original.id)
        scheduler.scheduleReminder(other.id)
        assertTrue(scheduler.isReminderScheduled(original.id))
        assertTrue(scheduler.isReminderScheduled(other.id))
        val newDate = LocalDate.now().plusDays(5).toString()
        val result = AppointmentRepository(store, scheduler).reschedule(original.id, newDate, "12:00")
            as AppointmentResult.Success
        assertTrue(result.reminder == AppointmentReminderResult.SCHEDULED_EXACT ||
            result.reminder == AppointmentReminderResult.SCHEDULED_INEXACT)
        assertEquals(original.copy(date = newDate, time = "12:00"), AppointmentStore(context).getAppointment(original.id))
        assertEquals(45, timing.getLeadTime(original.id))
        // Simulate a previously queued broadcast; it must not consume the new alarm.
        AppointmentReminderReceiver().onReceive(context, Intent("com.example.medclock.appointments.APPOINTMENT_REMINDER")
            .putExtra("appointment_id", original.id).putExtra("appointment_reminder_time", oldTrigger))
        assertTrue(scheduler.isReminderScheduled(original.id))
        assertTrue(scheduler.isReminderScheduled(other.id))
        assertEquals(other, store.getAppointment(other.id))
    }

    @Test fun disabledReminderRemainsDisabledAcrossRescheduleAndContactEdit() {
        val original = seed()
        assertTrue(scheduler.setReminderEnabled(original.id, false))
        val repo = AppointmentRepository(store, scheduler)
        val changedDate = LocalDate.now().plusDays(5).toString()
        val rescheduled = repo.reschedule(original.id, changedDate, "12:00") as AppointmentResult.Success
        assertEquals(AppointmentReminderResult.REMINDER_DISABLED, rescheduled.reminder)
        val edited = repo.updateDetails(original.id, "Dr. New", "Clinic B", "Updated notes") as AppointmentResult.Success
        assertEquals(AppointmentReminderResult.REMINDER_DISABLED, edited.reminder)
        val reopened = AppointmentReminderScheduler(context)
        reopened.restoreReminders()
        assertFalse(reopened.isReminderEnabled(original.id))
        assertFalse(reopened.isReminderScheduled(original.id))
        assertEquals(45, AppointmentTimingStore(context).getLeadTime(original.id))
        assertEquals(original.copy(title = "Dr. New", doctor = "Dr. New", location = "Clinic B", notes = "Updated notes",
            date = changedDate, time = "12:00"), AppointmentStore(context).getAppointment(original.id))
    }
}
