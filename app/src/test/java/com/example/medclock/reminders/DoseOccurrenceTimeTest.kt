package com.example.medclock.reminders

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class DoseOccurrenceTimeTest {
    @Test fun alarmKeepsTheDatedDoseRatherThanTheDeliveryDate() {
        val alarm = ZonedDateTime.parse("2026-12-09T23:59:00-05:00[America/Toronto]")
        assertEquals(Instant.parse("2026-12-10T04:00:00Z").toEpochMilli(), scheduledDoseInstant(alarm, "23:00"))
    }

    @Test fun doseUsesTheAlarmTimeZone() {
        val alarm = ZonedDateTime.of(2026, 12, 10, 8, 0, 0, 0, ZoneId.of("Asia/Baku"))
        assertEquals(Instant.parse("2026-12-10T05:00:00Z").toEpochMilli(), scheduledDoseInstant(alarm, "09:00"))
    }

    @Test fun legacyAlarmDeliveredAfterMidnightKeepsThePreviousDay() {
        val now = ZonedDateTime.parse("2026-12-10T00:05:00-05:00[America/Toronto]")
        val expected = ZonedDateTime.parse("2026-12-09T23:55:00-05:00[America/Toronto]")
        assertEquals(expected.toInstant().toEpochMilli(), legacyDoseInstant(now, "23:59", "23:55"))
    }

    @Test fun legacyAlarmDeliveredAfterItsClockTimeUsesToday() {
        val now = ZonedDateTime.parse("2026-12-10T10:05:00-05:00[America/Toronto]")
        assertEquals(Instant.parse("2026-12-10T15:00:00Z").toEpochMilli(), legacyDoseInstant(now, "10:00", "10:00"))
    }
}
