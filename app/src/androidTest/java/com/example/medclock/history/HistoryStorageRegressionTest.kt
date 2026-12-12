package com.example.medclock.history

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HistoryStorageRegressionTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceName = "history_storage_test_${UUID.randomUUID()}"
    private lateinit var controller: DoseResponseController

    // Synthetic future delivery prevents test alarms firing during the test.
    private val delivery = System.currentTimeMillis() + 86_400_000L
    private val deadline = delivery + DoseDeadline.DELAY_MILLIS
    private fun occurrence() = DoseOccurrence("test-${UUID.randomUUID()}", "Test medication", delivery)

    @Before fun prepare() {
        controller = DoseResponseController(context, preferenceName)
        assertTrue(controller.setTrackingEnabled(true))
    }

    @After fun cleanup() {
        if (::controller.isInitialized) controller.setTrackingEnabled(false)
        context.deleteSharedPreferences(preferenceName)
    }

    // #248: both statuses and their original response times survive later actions.
    @Test fun timelyResponsesSurviveTimeoutAndRepeatedActions() {
        val taken = occurrence()
        val notTaken = occurrence()
        controller.registerDelivery(taken, "08:00", delivery)
        controller.registerDelivery(notTaken, "09:00", delivery)
        val responseAt = deadline - 1L
        assertTrue(controller.respond(taken, true, responseAt))
        assertTrue(controller.respond(notTaken, false, responseAt))
        repeat(3) {
            controller.checkTimeout(taken, deadline + it)
            controller.checkTimeout(notTaken, deadline + it)
            assertTrue(controller.respond(taken, false, deadline + it))
            assertTrue(controller.respond(notTaken, true, deadline + it))
        }
        val records = DoseResponseController(context, preferenceName).records()
        assertEquals(2, records.size)
        assertEquals("Taken", records.single { it.id == taken.id }.status)
        assertEquals("Not Taken", records.single { it.id == notTaken.id }.status)
        records.forEach { assertEquals(responseAt, it.responseTime ?: -1L) }
    }

    // #248 and #258: exactly one timeout record, with no fabricated response time.
    @Test fun unansweredDoseCreatesOneMissedRecord() {
        val dose = occurrence()
        controller.registerDelivery(dose, "10:00", delivery)
        assertFalse(controller.checkTimeout(dose, deadline - 1L))
        assertTrue(controller.records().isEmpty())
        assertTrue(controller.checkTimeout(dose, deadline))
        repeat(3) {
            controller.checkTimeout(dose, deadline + it + 1L)
            assertTrue(controller.respond(dose, true, deadline + it + 1L))
        }
        val record = DoseResponseController(context, preferenceName).records().single()
        assertEquals(dose.id, record.id)
        assertEquals(dose.scheduledTime, record.scheduledTime)
        assertEquals("Missed", record.status)
        assertNull(record.responseTime)
    }

    // No automatic Missed records when the optional feature is disabled.
    @Test fun disablingTrackingCancelsPendingTimeoutWithoutDeletingHistory() {
        val answered = occurrence()
        val unanswered = occurrence()
        controller.registerDelivery(answered, "11:00", delivery)
        controller.registerDelivery(unanswered, "12:00", delivery)
        assertTrue(controller.respond(answered, true, delivery + 1000L))
        assertTrue(controller.setTrackingEnabled(false))
        assertFalse(controller.checkTimeout(unanswered, deadline))
        assertTrue(controller.setTrackingEnabled(true))
        assertFalse(controller.checkTimeout(unanswered, deadline + 1000L))
        val record = controller.records().single()
        assertEquals(answered.id, record.id)
        assertEquals("Taken", record.status)
    }
}
