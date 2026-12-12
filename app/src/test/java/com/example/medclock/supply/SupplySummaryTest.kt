package com.example.medclock.supply

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class SupplySummaryTest {
    private val date = LocalDate.of(2026, 12, 27)
    private val zone = ZoneId.of("UTC")
    private fun summary(stock: Double?, projected: Double?, estimate: RefillEstimate,
                        timestamp: Long? = 0L) =
        buildSupplySummary(stock, projected, "drops", estimate, timestamp, Locale.US, zone)

    @Test fun displaysAllFourValuesAndRefillNotice() {
        val result = summary(67.0, 63.0, RefillEstimate(16, date))
        assertEquals("67 drops", result.recorded)
        assertEquals("63 drops", result.remaining)
        assertEquals("Dec 27, 2026", result.refillDate)
        assertEquals("16 days", result.daysLeft)
        assertNotNull(result.updated)
        assertEquals("Refill reminder when 7 days or less of estimated supply remain.", result.note)
    }

    @Test fun missingStockDoesNotInventValues() {
        val result = summary(null, null, RefillEstimate())
        assertEquals(listOf("Not recorded", "Not recorded", "Not recorded", "Not recorded"),
            listOf(result.recorded, result.remaining, result.refillDate, result.daysLeft))
        assertNull(result.updated)
    }

    @Test fun incompleteScheduleRetainsRecordedSupply() {
        val result = summary(20.0, null, RefillEstimate(missingInformation = "Schedule missing"))
        assertEquals("20 drops", result.recorded)
        assertEquals("Not recorded", result.remaining)
        assertEquals("Not recorded", result.refillDate)
        assertTrue(result.note!!.contains("schedule"))
    }

    @Test fun zeroIsNotMissing() {
        val result = summary(0.0, 0.0, RefillEstimate(0, date))
        assertEquals("0 drops", result.remaining)
        assertEquals("0 days", result.daysLeft)
    }

    @Test fun oneDayUsesSingular() {
        assertEquals("1 day", summary(1.0, 1.0, RefillEstimate(1, date)).daysLeft)
    }

    @Test fun invalidQuantityAndUnavailableRefillAreNotDisplayedAsRealValues() {
        val invalid = summary(10.0, Double.NaN, RefillEstimate(9, date))
        assertEquals("Not recorded", invalid.remaining)
        assertEquals("Not recorded", invalid.daysLeft)
        val unavailable = summary(10.0, 9.0, RefillEstimate())
        assertEquals("9 drops", unavailable.remaining)
        assertEquals("Not recorded", unavailable.refillDate)
        assertEquals("Not recorded", unavailable.daysLeft)
    }
}
