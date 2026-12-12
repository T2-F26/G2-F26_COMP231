package com.example.medclock.appointments

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AppointmentReminderLeadTest {
    @Test fun customIntervals() {
        assertEquals(45, appointmentReminderMinutes("45", "minutes"))
        assertEquals(180, appointmentReminderMinutes("3", "hours"))
        assertEquals(2880, appointmentReminderMinutes("2", "days"))
        assertEquals(10080, appointmentReminderMinutes("7", "days"))
    }
    @Test fun invalidIntervals() {
        listOf("0", "-1", "1.5", "", "9999999999999999999").forEach { assertNull(appointmentReminderMinutes(it, "minutes")) }
        assertNull(appointmentReminderMinutes("8", "days"))
        assertNull(appointmentReminderMinutes("169", "hours"))
    }
    @Test fun disabledAndAtVisitAreDistinct() {
        assertEquals(-1, appointmentReminderMinutes("", REMINDER_NONE))
        assertEquals(0, appointmentReminderMinutes("", REMINDER_AT_VISIT))
    }
    @Test fun existingLeadTimesRoundTrip() {
        for (minutes in listOf(-1, 0, 15, 30, 45, 60, 90, 180, 1440, 10080)) {
            val (amount, unit) = appointmentReminderDraft(minutes)
            assertEquals(minutes, appointmentReminderMinutes(amount, unit))
        }
    }
    @Test fun pastReminderRejected() {
        val now = LocalDateTime.parse("2030-01-01T10:00")
        val visit = now.plusHours(2)
        val zone = ZoneId.of("UTC")
        assertTrue(appointmentReminderIsFuture(visit, 60, now, zone))
        assertFalse(appointmentReminderIsFuture(visit, 120, now, zone))
        assertTrue(appointmentReminderIsFuture(visit, -1, now, zone))
        assertTrue(appointmentReminderIsFuture(visit, 0, now, zone))
    }
}
