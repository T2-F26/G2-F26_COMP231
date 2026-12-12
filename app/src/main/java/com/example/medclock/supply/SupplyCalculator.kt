package com.example.medclock.supply

import java.time.LocalDate
import kotlin.math.floor

/** Result of a supply estimate. */
sealed interface SupplyEstimate {
    /** [daysRemaining] is whole days of medication left; [refillDate] is when it runs out. */
    data class Available(val daysRemaining: Int, val refillDate: LocalDate) : SupplyEstimate

    /** The estimate cannot be made; [missing] names what is absent or invalid. Nothing is invented. */
    data class Unavailable(val missing: List<String>) : SupplyEstimate
}

/**
 * Low-supply threshold calculation.
 *
 * Pure Kotlin, no Android dependencies. Callers pass the *current* remaining quantity
 * (the US-12 estimate) and the total daily consumption from the saved schedule (US-04),
 * both in the same unit.
 */
object SupplyCalculator {

    /** Refill reminder fires when the estimated supply is this many days or fewer. */
    const val LOW_SUPPLY_THRESHOLD_DAYS = 7

    private const val MAX_DAYS = 36_500 // 100 years; guards against overflow from tiny doses
    private const val EPSILON = 1e-9    // avoids 0.3 / 0.1 -> 2.999... style rounding errors

    /** Total units per day, e.g. two doses of one tablet -> 2.0. Null when no valid dose exists. */
    fun dailyConsumption(doseAmounts: List<Double>): Double? {
        if (doseAmounts.isEmpty() || doseAmounts.any { !it.isFinite() || it <= 0.0 }) return null
        return doseAmounts.sum()
    }

    /**
     * Estimates how long the supply lasts. Uses whole days (rounded down), so a
     * 7.5-day supply counts as 7 days and triggers the reminder - the safe direction
     * for a medication app.
     */
    fun estimate(
        quantity: Double?,
        dailyConsumption: Double?,
        today: LocalDate
    ): SupplyEstimate {
        val missing = buildList {
            if (quantity == null || !quantity.isFinite() || quantity < 0.0) add("Supply quantity")
            if (dailyConsumption == null || !dailyConsumption.isFinite() || dailyConsumption <= 0.0) {
                add("Daily dose schedule")
            }
        }
        if (missing.isNotEmpty()) return SupplyEstimate.Unavailable(missing)

        val days = floor(quantity!! / dailyConsumption!! + EPSILON)
            .coerceAtMost(MAX_DAYS.toDouble())
            .toInt()
        return SupplyEstimate.Available(days, today.plusDays(days.toLong()))
    }

    /** True for 7 days or fewer; false for 8+ days and for unavailable estimates. */
    fun isLowSupply(estimate: SupplyEstimate): Boolean =
        estimate is SupplyEstimate.Available && estimate.daysRemaining <= LOW_SUPPLY_THRESHOLD_DAYS
}
