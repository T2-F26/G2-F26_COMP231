package com.example.medclock.supply

import com.example.medclock.data.SavedMedication
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class LowSupplyProjectionTest {
    private val zone = ZoneId.of("UTC")
    private val start = Instant.parse("2026-12-10T07:00:00Z").toEpochMilli()
    private fun med(stock: Double?) = SavedMedication("m", "Sample", "1 mg", stock,
        stockUpdatedAtMillis = start, doseTimes = listOf("08:00", "20:00"),
        doseQuantities = mapOf("08:00" to 1.0, "20:00" to 2.0))
    private fun days(m: SavedMedication, now: Long = start) = (projectedSupplyCheck(m, now, zone) as SupplyCheckResult.Ready).daysLeft

    @Test fun eightDaysNoWarning() { assertEquals(8, days(med(24.0))) }
    @Test fun sevenDaysWarning() { assertEquals(7, days(med(21.0))) }
    @Test fun sixDaysWarning() { assertEquals(6, days(med(18.0))) }
    @Test fun crossingThresholdAfterNextDose() { assertEquals(7, days(med(24.0), start + 3600000)) }
    @Test fun unequalDoseQuantitiesUseActualDailyTotal() { assertEquals(7, days(med(22.0))) }
    @Test fun refillClearsThreshold() { assertEquals(10, days(med(30.0))) }
    @Test fun missingStockIsNotInvented() { assertEquals(SupplyCheckResult.MissingSupply, projectedSupplyCheck(med(null), start, zone)) }
    @Test fun incompleteScheduleIsNotInvented() { assertEquals(SupplyCheckResult.MissingDailyConsumption,
        projectedSupplyCheck(med(21.0).copy(doseQuantities = emptyMap()), start, zone)) }
    @Test fun nextCheckUsesDoseNotReminderOverride() { assertEquals(start + 3600000,
        nextSupplyCheck(med(24.0).copy(reminderOverrides = mapOf("08:00" to "09:00")), start, zone)) }
    @Test fun noBackgroundCheckWithoutCompleteData() { assertNull(nextSupplyCheck(med(null), start, zone)) }
}
