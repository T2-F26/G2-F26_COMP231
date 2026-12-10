package com.example.medclock.appointments

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

/** Test with an emulator. Only these unique test records are created or removed. */
@RunWith(AndroidJUnit4::class)
class AppointmentMaintenanceTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = AppointmentStore(context)
    private val timing get() = AppointmentTimingStore(context)
    private val scheduler get() = AppointmentReminderScheduler(context)
    private val ids = mutableListOf<String>()

    private fun seed(): Appointment {
        val id = UUID.randomUUID().toString()
        ids.add(id)
        val doctor = "Dr. Test ${id.take(8)}"
        val appointment = Appointment(id, doctor, LocalDate.now().plusDays(2).toString(),
                "10:00", doctor, "Clinic A", "Bring records")
        assertTrue(store.saveAppointment(appointment))
        assertTrue(timing.saveLeadTime(id, 60))
        return appointment
    }

    private fun open(appointment: Appointment) {
        compose.setContent { MedClockTheme { AppointmentWorkflowScreen() } }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(appointment.doctor))
        compose.onNodeWithText(appointment.doctor).performClick()
    }

    @After
    fun cleanup() {
        ids.forEach { id ->
                store.deleteAppointment(id)
            scheduler.cancelReminder(id)
            timing.removeLeadTime(id)
        }
    }

    @Test
    fun editLoadsSavedValuesAndCancelKeepsRecordAndReminder() {
        val original = seed()
        val result = scheduler.scheduleReminder(original.id)
        assertTrue(result == AppointmentReminderResult.SCHEDULED_EXACT ||
                result == AppointmentReminderResult.SCHEDULED_INEXACT)
        open(original)
        compose.onNodeWithText("Edit Appointment").performScrollTo().performClick()
        compose.onNodeWithTag("appointmentEditDoctor").assertTextContains(original.doctor)
        compose.onNodeWithTag("appointmentEditLocation").assertTextContains(original.location)
        compose.onNodeWithTag("appointmentEditNotes").assertTextContains(original.notes)
        compose.onNodeWithTag("appointmentEditDoctor").performTextReplacement("Dr. Unsaved")
        compose.onNodeWithTag("appointmentEditLocation").performTextReplacement("Unsaved clinic")
        compose.onNodeWithTag("appointmentEditNotes").performTextReplacement("Unsaved notes")
        compose.onNodeWithText("Cancel").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(original, store.getAppointment(original.id))
            assertEquals(60, timing.getLeadTime(original.id))
            assertTrue(scheduler.isReminderScheduled(original.id))
        }
        compose.onNodeWithText("Edit Appointment").performScrollTo().performClick()
        compose.onNodeWithTag("appointmentEditDoctor").assertTextContains(original.doctor)
    }

    @Test
    fun savingContactChangesPreservesIdDateTimeAndTiming() {
        val original = seed()
        assertFalse(store.updateContactDetails(original.id, "", "Clinic B", ""))
        assertFalse(store.updateContactDetails(original.id, "Dr. New", "", ""))
        assertEquals(original, store.getAppointment(original.id))
        assertTrue(store.updateContactDetails(original.id, "Dr. New", "Clinic B", ""))
        assertEquals(original.copy(title = "Dr. New", doctor = "Dr. New", location = "Clinic B", notes = ""),
                store.getAppointment(original.id))
        assertEquals(60, timing.getLeadTime(original.id))
    }

    @Test
    fun deletionCancelPreservesRecordAndConfirmRemovesOnlySelectedAppointment() {
        val original = seed()
        val other = seed()
        val result = scheduler.scheduleReminder(original.id)
        assertTrue(result == AppointmentReminderResult.SCHEDULED_EXACT ||
                result == AppointmentReminderResult.SCHEDULED_INEXACT)
        open(original)
        compose.onNodeWithText("Delete Appointment").performScrollTo().performClick()
        compose.onNodeWithText("Delete appointment?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(original, store.getAppointment(original.id))
            assertTrue(scheduler.isReminderScheduled(original.id))
        }
        compose.onNodeWithText("Delete Appointment").performScrollTo().performClick()
        compose.onNodeWithText("Delete", substring = false).performClick()
        compose.runOnIdle {
            assertNull(store.getAppointment(original.id))
            assertFalse(scheduler.isReminderScheduled(original.id))
            assertEquals(30, timing.getLeadTime(original.id))
            assertEquals(other, store.getAppointment(other.id))
        }
    }
}
