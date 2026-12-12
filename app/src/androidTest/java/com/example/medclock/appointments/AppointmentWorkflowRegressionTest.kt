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

@RunWith(AndroidJUnit4::class)
class AppointmentWorkflowRegressionTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = AppointmentStore(context)
    private val scheduler get() = AppointmentReminderScheduler(context)
    private val ids = mutableListOf<String>()

    private fun seed(): Appointment {
        val id = UUID.randomUUID().toString().also { ids.add(it) }
        return Appointment(id, "Test visit $id", LocalDate.now().plusDays(4).toString(),
            "14:30", "Dr. $id", "Test clinic", "Original notes").also { assertTrue(store.saveAppointment(it)) }
    }

    @After fun cleanup() {
        ids.forEach {
            scheduler.cancelReminder(it)
            store.deleteAppointment(it)
            AppointmentTimingStore(context).removeLeadTime(it)
        }
    }

    @Test fun rescheduleLoadsSelectedSavedScheduleAndCancelKeepsIt() {
        val selected = seed()
        val other = seed()
        compose.setContent { MedClockTheme { AppointmentWorkflowScreen() } }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(selected.doctor))
        compose.onNodeWithText(selected.doctor).performClick()
        compose.onNodeWithTag("appointmentRescheduleOpen").performScrollTo().performClick()
        compose.onNodeWithTag(AppointmentRescheduleTags.DATE_BUTTON).assertTextEquals("Date: ${selected.date}")
        compose.onNodeWithTag(AppointmentRescheduleTags.TIME_BUTTON).assertTextEquals("Time: ${selected.time}")
        compose.onNodeWithTag(AppointmentRescheduleTags.CANCEL_BUTTON).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(selected, store.getAppointment(selected.id))
            assertEquals(other, store.getAppointment(other.id))
        }
        compose.onNodeWithTag("appointmentRescheduleOpen").performScrollTo().performClick()
        compose.onNodeWithTag(AppointmentRescheduleTags.DATE_BUTTON).assertTextEquals("Date: ${selected.date}")
    }

    @Test fun disableCancelsTheSelectedAlarmAndRestoreDoesNotRearmIt() {
        val selected = seed()
        val other = seed()
        scheduler.scheduleReminder(selected.id)
        scheduler.scheduleReminder(other.id)
        assertTrue(scheduler.isReminderScheduled(selected.id))
        assertTrue(scheduler.setReminderEnabled(selected.id, false))
        val reopened = AppointmentReminderScheduler(context)
        assertFalse(reopened.isReminderEnabled(selected.id))
        assertFalse(reopened.isReminderScheduled(selected.id))
        reopened.restoreReminders()
        assertFalse(reopened.isReminderScheduled(selected.id))
        assertTrue(reopened.isReminderScheduled(other.id))
        assertEquals(AppointmentReminderResult.REMINDER_DISABLED, reopened.scheduleReminder(selected.id))
        assertTrue(reopened.setReminderEnabled(selected.id, true))
        reopened.scheduleReminder(selected.id)
        assertTrue(reopened.isReminderScheduled(selected.id))
        assertEquals(selected, store.getAppointment(selected.id))
    }
}
