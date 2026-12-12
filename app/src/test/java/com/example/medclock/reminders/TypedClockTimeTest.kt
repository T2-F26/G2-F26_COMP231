package com.example.medclock.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class TypedClockTimeTest {
    @Test fun twelveHourInputHandlesMidnightAndNoon() {
        assertEquals(LocalTime.MIDNIGHT, parseTypedClockTime("12", "00", false, false))
        assertEquals(LocalTime.NOON, parseTypedClockTime("12", "00", false, true))
        assertEquals(LocalTime.of(20, 15), parseTypedClockTime("8", "15", false, true))
    }
    @Test fun twentyFourHourInputUsesEnteredHour() {
        assertEquals(LocalTime.of(23, 59), parseTypedClockTime("23", "59", true, false))
        assertEquals(LocalTime.of(0, 5), parseTypedClockTime("00", "5", true, true))
    }
    @Test fun invalidValuesCannotBeConfirmed() {
        assertNull(parseTypedClockTime("24", "00", true, false))
        assertNull(parseTypedClockTime("00", "00", false, false))
        assertNull(parseTypedClockTime("13", "00", false, false))
        assertNull(parseTypedClockTime("8", "60", false, false))
        assertNull(parseTypedClockTime("", "15", false, false))
        assertNull(parseTypedClockTime("8", "", false, false))
        assertNull(parseTypedClockTime("+8", "00", false, false))
    }
    @Test fun displayedHourMatchesClockMode() {
        assertEquals(12, displayInputHour(0, false))
        assertEquals(12, displayInputHour(12, false))
        assertEquals(8, displayInputHour(20, false))
        assertEquals(20, displayInputHour(20, true))
    }
    @Test fun bothFormatsRoundTripEveryMinuteOfDay() {
        for (h in 0..23) for (m in 0..59) for (mode in listOf(false, true)) {
            val inputHour = displayInputHour(h, mode).toString().padStart(2, '0')
            assertEquals(LocalTime.of(h, m), parseTypedClockTime(inputHour, m.toString(), mode, h >= 12))
        }
    }
}
