package com.example.medclock.supply

import java.time.LocalDate
import kotlin.math.floor

/** Result of a supply estimate. */
sealed interface SupplyEstimate {
    /**
     * Estimate is available.
     *
     * @property daysRemaining Whole days of medication left.
     * @property refillDate Calculated date when medication runs out.
     */
    data class Available(val daysRemaining: Int, val refillDate: LocalDate) : SupplyEstimate

    /**
     * Estimate is unavailable due to missing or invalid inputs.
     *
     * @property missing Names of missing or invalid input fields.
     */
    data class Unavailable(val missing: List<String>) : SupplyEstimate
}

/**
 * Pure Kotlin low-supply calculator and threshold evaluator.
 */
object SupplyCalculator {

    /** Refill reminder threshold: fires when estimated supply is <= 7 days. */
    const val LOW_SUPPLY_THRESHOLD_DAYS = 7

    private const val MAX_DAYS = 36_500 // 100 years; bounds estimates for tiny doses.
    private const val EPSILON = 1e-9 // Reduces floating-point rounding errors before flooring.

    /**
     * Calculates total daily unit consumption from per-dose intake amounts.
     *
     * @param doseAmounts List of per-dose quantities.
     * @return Total daily consumption amount or `null` if empty/invalid.
     */
    fun dailyConsumption(doseAmounts: List<Double>): Double? {
        if (doseAmounts.isEmpty() || doseAmounts.any { !it.isFinite() || it <= 0.0 }) return null
        return doseAmounts.sum()
    }

    /**
     * Estimates remaining supply duration in whole days (rounded down for safety).
     *
     * @param quantity Remaining supply quantity.
     * @param dailyConsumption Total daily consumption quantity.
     * @param today Current reference date.
     * @return [SupplyEstimate] outcome instance.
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

    /**
     * Returns `true` if calculated supply is 7 days or fewer.
     *
     * @param estimate Calculated [SupplyEstimate].
     * @return `true` if low supply; `false` otherwise.
     */
    fun isLowSupply(estimate: SupplyEstimate): Boolean =
        estimate is SupplyEstimate.Available && estimate.daysRemaining <= LOW_SUPPLY_THRESHOLD_DAYS
}
