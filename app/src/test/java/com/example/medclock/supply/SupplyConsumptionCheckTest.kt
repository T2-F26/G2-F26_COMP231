package com.example.medclock.supply

import org.junit.Assert.assertEquals
import org.junit.Test

class SupplyConsumptionCheckTest {

    @Test
    fun readyWhenSupplyDoseAndTimesAreSaved() {
        val result = checkSupplyAndConsumption(30.0, 1.0, listOf("08:00", "20:00"))

        assertEquals(SupplyCheckResult.Ready(30.0, 1.0, 2, 2.0, 15), result)
    }

    @Test
    fun daysLeftIsRoundedDown() {
        val result = checkSupplyAndConsumption(10.0, 1.5, listOf("08:00", "20:00")) as SupplyCheckResult.Ready

        assertEquals(3.0, result.dailyConsumption, 0.0)
        assertEquals(3, result.daysLeft)
    }

    @Test
    fun decimalDivisionDoesNotLoseADay() {
        val result = checkSupplyAndConsumption(0.3, 0.1, listOf("08:00")) as SupplyCheckResult.Ready

        assertEquals(3, result.daysLeft)
    }

    @Test
    fun emptySupplyIsZeroDaysLeft() {
        val result = checkSupplyAndConsumption(0.0, 1.0, listOf("08:00")) as SupplyCheckResult.Ready

        assertEquals(0, result.daysLeft)
    }

    @Test
    fun repeatedAndInvalidTimesAreIgnored() {
        val result = checkSupplyAndConsumption(
            12.0,
            2.0,
            listOf("08:00", " 08:00 ", "24:00", "8am", "", "14:30")
        ) as SupplyCheckResult.Ready

        assertEquals(2, result.intakesPerDay)
        assertEquals(4.0, result.dailyConsumption, 0.0)
        assertEquals(3, result.daysLeft)
    }

    @Test
    fun missingOrNegativeSupplyIsReported() {
        assertEquals(SupplyCheckResult.MissingSupply, checkSupplyAndConsumption(null, 1.0, listOf("08:00")))
        assertEquals(SupplyCheckResult.MissingSupply, checkSupplyAndConsumption(-1.0, 1.0, listOf("08:00")))
        assertEquals(SupplyCheckResult.MissingSupply, checkSupplyAndConsumption(Double.NaN, 1.0, listOf("08:00")))
    }

    @Test
    fun missingDoseOrScheduleIsReported() {
        val missing = SupplyCheckResult.MissingDailyConsumption
        assertEquals(missing, checkSupplyAndConsumption(30.0, null, listOf("08:00")))
        assertEquals(missing, checkSupplyAndConsumption(30.0, 0.0, listOf("08:00")))
        assertEquals(missing, checkSupplyAndConsumption(30.0, 1.0, emptyList()))
        assertEquals(missing, checkSupplyAndConsumption(30.0, 1.0, listOf("25:00", "abc")))
    }

    @Test
    fun textValuesAreParsed() {
        val result = checkSupplyAndConsumptionText(" 30 ", "2,5", listOf("08:00", "20:00"))

        assertEquals(SupplyCheckResult.Ready(30.0, 2.5, 2, 5.0, 6), result)
    }

    @Test
    fun unreadableTextValuesAreReported() {
        assertEquals(
            SupplyCheckResult.MissingSupply,
            checkSupplyAndConsumptionText("thirty", "1", listOf("08:00"))
        )
        assertEquals(
            SupplyCheckResult.MissingDailyConsumption,
            checkSupplyAndConsumptionText("30", "", listOf("08:00"))
        )
    }
}
