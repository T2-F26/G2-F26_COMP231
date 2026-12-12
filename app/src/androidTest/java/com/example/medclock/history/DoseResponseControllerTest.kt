package com.example.medclock.history

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DoseResponseControllerTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun responsesAndDeadline() {
        val prefName = "medclock_history_test_${UUID.randomUUID()}"
        val controller = DoseResponseController(context, prefName)
        val now = System.currentTimeMillis()
        // Unique synthetic records; no real medication or alarm is edited.
        val doses = (1..4).map { DoseOccurrence("test-${UUID.randomUUID()}", "Test medication", now + it) }
        try {
            assertTrue(controller.setTrackingEnabled(true))
            doses.forEach { controller.registerDelivery(it, "08:00", now) }
            assertTrue(controller.respond(doses[0], false, now + 299999))
            assertTrue(controller.respond(doses[0], true, now + 299999))
            assertTrue(controller.respond(doses[1], true, now + 299999))
            assertTrue(controller.checkTimeout(doses[2], now + 300000))
            assertFalse(controller.checkTimeout(doses[2], now + 300001))
            assertTrue(controller.respond(doses[2], false, now + 300001))
            assertTrue(controller.setTrackingEnabled(false))
            assertFalse(controller.checkTimeout(doses[3], now + 300000))
            assertTrue(controller.setTrackingEnabled(true))
            assertFalse(controller.checkTimeout(doses[3], now + 600000))
            val records = controller.records().filter { r -> doses.any { it.id == r.id } }
            assertEquals(3, records.size)
            assertEquals("Not Taken", records.single { it.id == doses[0].id }.status)
            assertEquals("Taken", records.single { it.id == doses[1].id }.status)
            assertNull(records.single { it.id == doses[2].id }.responseTime)
            assertEquals("Missed", records.single { it.id == doses[2].id }.status)
        } finally {
            controller.setTrackingEnabled(false)
            context.deleteSharedPreferences(prefName)
        }
    }
}
