package com.example.medclock.history

import org.junit.Assert.*
import org.junit.Test

class DoseDeadlineTest {
    private val delivery = 1000000L
    @Test fun justBeforeDeadline() {
        assertFalse(DoseDeadline.isDue(delivery, delivery + 299999, true))
        assertTrue(DoseDeadline.responseAllowed(null, delivery, delivery + 299999, true))
    }
    @Test fun atDeadline() {
        assertTrue(DoseDeadline.isDue(delivery, delivery + 300000, true))
        assertFalse(DoseDeadline.responseAllowed(null, delivery, delivery + 300000, true))
    }
    @Test fun lateAlarm() { assertTrue(DoseDeadline.isDue(delivery, delivery + 900000, true)) }
    @Test fun disabledTracking() {
        assertFalse(DoseDeadline.isDue(delivery, delivery + 900000, false))
        assertTrue(DoseDeadline.responseAllowed(null, null, delivery + 900000, false))
    }
    @Test fun existingResponseIsPreserved() {
        listOf("Taken", "Not Taken", "Missed").forEach {
            assertFalse(DoseDeadline.responseAllowed(it, delivery, delivery + 1000, true))
        }
    }
    @Test fun clockBeforeDeliveryDoesNotTrigger() { assertFalse(DoseDeadline.isDue(delivery, delivery - 1, true)) }
}
