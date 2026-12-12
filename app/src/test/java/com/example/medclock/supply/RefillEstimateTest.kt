package com.example.medclock.supply

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class RefillEstimateTest {
    private val today = LocalDate.of(2026, 12, 9)

    @Test fun fourteenTabletsTwoDailyGivesSevenDays() {
        val result = estimateRefill(14.0, 2.0, 14.0, today)
        assertEquals(7, result.remainingDays)
        assertEquals(today.plusDays(7), result.refillDate)
        assertNull(result.missingInformation)
    }
    @Test fun missingStockShowsNotRecorded() {
        val result = estimateRefill(null, 2.0, null, today)
        assertEquals("Not recorded", result.displayDate(Locale.US))
        assertEquals("Record current supply.", result.missingInformation)
        assertNull(result.refillDate)
    }
    @Test fun missingScheduleShowsNotRecorded() {
        val result = estimateRefill(14.0, null, null, today)
        assertEquals("Not recorded", result.displayDate(Locale.US))
        assertEquals("Set a complete daily schedule.", result.missingInformation)
    }
    @Test fun bothMissingAreIdentified() {
        assertEquals("Record supply and set a daily schedule.", estimateRefill(null, null, null, today).missingInformation)
    }
    @Test fun zeroIsRecordedRatherThanMissing() {
        val result = estimateRefill(0.0, 2.0, 0.0, today)
        assertEquals(0, result.remainingDays)
        assertEquals(today, result.refillDate)
    }
    @Test fun invalidAndIncompleteInputsDoNotInventDates() {
        for (result in listOf(estimateRefill(-1.0, 2.0, 0.0, today),
            estimateRefill(14.0, 0.0, 14.0, today),
            estimateRefill(14.0, 2.0, null, today),
            estimateRefill(14.0, 2.0, Double.NaN, today),
            estimateRefill(Double.MAX_VALUE, 1.0, Double.MAX_VALUE, today))) {
            assertNull(result.refillDate)
            assertEquals("Not recorded", result.displayDate(Locale.US))
            assertNotNull(result.missingInformation)
        }
    }
    @Test fun estimatedDateChangesWhenSupplyOrScheduleChanges() {
        assertEquals(today.plusDays(5), estimateRefill(14.0, 2.0, 10.0, today).refillDate)
        assertEquals(today.plusDays(3), estimateRefill(14.0, 4.0, 14.0, today).refillDate)
        assertEquals(today.plusDays(15), estimateRefill(30.0, 2.0, 30.0, today).refillDate)
    }
}
