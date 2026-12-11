package com.example.medclock.history

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** Acceptance checks for #236, #242, #246 and #252 using the existing integrated controller. */
@RunWith(AndroidJUnit4::class)
class RemainingHistoryIntegrationTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceName = "remaining_history_test_${UUID.randomUUID()}"
    private lateinit var controller: DoseResponseController
    // Future synthetic delivery times avoid real broadcasts during these deterministic checks.
    private val delivery = System.currentTimeMillis() + 86_400_000L
    private val deadline = delivery + DoseDeadline.DELAY_MILLIS

    @Before fun prepare() {
        controller = DoseResponseController(context, preferenceName)
        assertTrue(controller.setTrackingEnabled(true))
    }

    @After fun cleanup() {
        if (::controller.isInitialized) controller.setTrackingEnabled(false)
        context.deleteSharedPreferences(preferenceName)
    }

    private fun dose(name: String, scheduled: Long = delivery): DoseOccurrence =
        DoseOccurrence("test-${UUID.randomUUID()}", name, scheduled)

    // Look up the production timeout PendingIntent without creating a new one.
    private fun timeoutToken(dose: DoseOccurrence): PendingIntent? {
        val intent = dose.putInto(Intent(context, DoseResponseReceiver::class.java).apply {
            action = DoseResponseController.ACTION_TIMEOUT
            data = Uri.Builder().scheme("medclock").authority("dose-response")
                .appendPath(DoseResponseController.ACTION_TIMEOUT).appendPath(dose.id).build()
        })
        return PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
    }

    @Test fun takenAndNotTakenPersistOriginalTimesAndRejectRepeatedActions() {
        val taken = dose("Taken medication")
        val notTaken = dose("Not taken medication")
        controller.registerDelivery(taken, "08:00", delivery)
        controller.registerDelivery(notTaken, "09:00", delivery)
        assertTrue(controller.respond(taken, true, delivery + 1000L))
        assertTrue(controller.respond(notTaken, false, delivery + 2000L))
        repeat(3) {
            assertTrue(controller.respond(taken, false, delivery + 3000L + it))
            assertTrue(controller.respond(notTaken, true, delivery + 4000L + it))
        }
        val reopened = DoseResponseController(context, preferenceName).records()
        assertEquals(2, reopened.size)
        val first = reopened.single { it.id == taken.id }
        val second = reopened.single { it.id == notTaken.id }
        assertEquals("Taken", first.status)
        assertEquals(delivery + 1000L, first.responseTime ?: -1L)
        assertEquals("Not Taken", second.status)
        assertEquals(delivery + 2000L, second.responseTime ?: -1L)
        assertEquals(taken.scheduledTime, first.scheduledTime)
        assertEquals(notTaken.scheduledTime, second.scheduledTime)
    }

    @Test fun timeoutIsRegisteredAndRepeatedDeliveryDoesNotResetDeadline() {
        val item = dose("Unanswered medication")
        assertNull(timeoutToken(item))
        controller.registerDelivery(item, "10:00", delivery)
        assertNotNull(timeoutToken(item))
        controller.registerDelivery(item, "10:00", delivery + 60_000L)
        assertFalse(controller.checkTimeout(item, deadline - 1L))
        assertTrue(controller.records().isEmpty())
        assertTrue(controller.checkTimeout(item, deadline))
        assertNull(timeoutToken(item))
        val record = controller.records().single()
        assertEquals("Missed", record.status)
        assertNull(record.responseTime)
        assertFalse(controller.checkTimeout(item, deadline + 1L))
    }

    @Test fun trackingOffCancelsPendingTimeoutAndDoesNotCreateNewOne() {
        val pending = dose("Pending medication")
        val untracked = dose("Untracked medication")
        controller.registerDelivery(pending, "11:00", delivery)
        assertNotNull(timeoutToken(pending))
        assertTrue(controller.setTrackingEnabled(false))
        assertNull(timeoutToken(pending))
        controller.registerDelivery(untracked, "12:00", delivery)
        assertNull(timeoutToken(untracked))
        assertTrue(controller.setTrackingEnabled(true))
        controller.reconcileDue(deadline)
        assertTrue(controller.records().isEmpty())
    }

    @Test fun mixedHistoryLoadsNewestScheduledDoseFirstAfterReopening() {
        val oldest = dose("Oldest medication", delivery - 20_000L)
        val middle = dose("Middle medication", delivery - 10_000L)
        val newest = dose("Newest medication", delivery)
        // Save in an order different from scheduled order; include all three statuses.
        controller.registerDelivery(middle, "08:00", delivery)
        assertTrue(controller.respond(middle, false, delivery + 1000L))
        controller.registerDelivery(newest, "09:00", delivery)
        assertTrue(controller.checkTimeout(newest, deadline))
        controller.registerDelivery(oldest, "07:00", delivery)
        assertTrue(controller.respond(oldest, true, delivery + 2000L))
        assertTrue(controller.setTrackingEnabled(false))
        val records = DoseResponseController(context, preferenceName).records()
        assertEquals(listOf(newest.id, middle.id, oldest.id), records.map { it.id })
        assertEquals(listOf(newest.medicationName, middle.medicationName, oldest.medicationName), records.map { it.name })
        assertEquals(listOf("Missed", "Not Taken", "Taken"), records.map { it.status })
        assertEquals(listOf(null, delivery + 1000L, delivery + 2000L), records.map { it.responseTime })
    }
}
