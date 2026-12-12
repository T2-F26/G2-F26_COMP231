package com.example.medclock.appointments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class AppointmentRescheduleValidationTest {

    private val now = LocalDateTime.of(2026, 12, 9, 12, 0)

    private fun check(date: String, time: String, currentDate: String = "2026-12-15", currentTime: String = "10:30") =
        validateAppointmentReschedule(date, time, currentDate, currentTime, now)

    @Test
    fun futureChangeIsValid() {
        val result = check("2026-12-20", "14:45")

        assertEquals(AppointmentRescheduleCheck.Valid(LocalDateTime.of(2026, 12, 20, 14, 45)), result)
        result as AppointmentRescheduleCheck.Valid
        assertEquals("2026-12-20", result.date)
        assertEquals("14:45", result.time)
    }

    @Test
    fun changingOnlyTheTimeIsValid() {
        assertEquals(
            AppointmentRescheduleCheck.Valid(LocalDateTime.of(2026, 12, 15, 11, 0)),
            check("2026-12-15", "11:00")
        )
    }

    @Test
    fun valuesAreTrimmed() {
        val result = check(" 2026-12-20 ", " 09:05 ") as AppointmentRescheduleCheck.Valid

        assertEquals("2026-12-20", result.date)
        assertEquals("09:05", result.time)
    }

    @Test
    fun sameDateAndTimeIsUnchanged() {
        assertEquals(AppointmentRescheduleCheck.Unchanged, check("2026-12-15", "10:30"))
    }

    @Test
    fun pastOrCurrentMomentIsRejected() {
        assertEquals(AppointmentRescheduleCheck.InPast, check("2026-12-08", "18:00"))
        assertEquals(AppointmentRescheduleCheck.InPast, check("2026-12-09", "11:59"))
        assertEquals(AppointmentRescheduleCheck.InPast, check("2026-12-09", "12:00"))
    }

    @Test
    fun laterTodayIsValid() {
        assertEquals(
            AppointmentRescheduleCheck.Valid(LocalDateTime.of(2026, 12, 9, 12, 1)),
            check("2026-12-09", "12:01")
        )
    }

    @Test
    fun invalidDatesAreRejected() {
        listOf("", "2026-02-30", "2026-13-01", "15/12/2026", "2026-1-5", "tomorrow").forEach {
            assertEquals(it, AppointmentRescheduleCheck.InvalidDate, check(it, "10:00"))
        }
    }

    @Test
    fun invalidTimesAreRejected() {
        listOf("", "24:00", "10:60", "9:00", "10am").forEach {
            assertEquals(it, AppointmentRescheduleCheck.InvalidTime, check("2026-12-20", it))
        }
    }

    @Test
    fun leapDayIsAccepted() {
        assertEquals(
            AppointmentRescheduleCheck.Valid(LocalDateTime.of(2028, 2, 29, 8, 0)),
            check("2028-02-29", "08:00")
        )
    }

    @Test
    fun brokenSavedValueStillAllowsAValidReschedule() {
        assertEquals(
            AppointmentRescheduleCheck.Valid(LocalDateTime.of(2026, 12, 20, 10, 0)),
            check("2026-12-20", "10:00", currentDate = "", currentTime = "??")
        )
    }

    @Test
    fun onlyValidResultHasNoMessage() {
        assertNull(appointmentRescheduleMessage(check("2026-12-20", "10:00")))
        assertNotNull(appointmentRescheduleMessage(AppointmentRescheduleCheck.InvalidDate))
        assertNotNull(appointmentRescheduleMessage(AppointmentRescheduleCheck.InvalidTime))
        assertNotNull(appointmentRescheduleMessage(AppointmentRescheduleCheck.InPast))
        assertNotNull(appointmentRescheduleMessage(AppointmentRescheduleCheck.Unchanged))
    }
}
