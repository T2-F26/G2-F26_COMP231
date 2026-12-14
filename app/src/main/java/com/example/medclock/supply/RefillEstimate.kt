package com.example.medclock.supply

import com.example.medclock.data.RemainingSupplyCalculator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Result data model for refill date estimation.
 *
 * @property remainingDays Estimated whole days of supply remaining, or `null` if unavailable.
 * @property refillDate Calculated date when supply will run out, or `null` if unavailable.
 * @property missingInformation Human-readable description of missing data if estimate cannot be calculated.
 */
data class RefillEstimate(
    val remainingDays: Int? = null,
    val refillDate: LocalDate? = null,
    val missingInformation: String? = null
) {
    /** Formats calculated refill date for display in the target locale. */
    fun displayDate(locale: Locale = Locale.getDefault()): String =
        refillDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
            ?: "Not recorded"
}

/**
 * ============================================================================
 * ALGORITHM: Refill Date Calculation Algorithm
 * ============================================================================
 * Calculates estimated remaining supply days and projected refill date.
 *
 * Calculation Logic:
 * 1. Checks for missing or negative stock / schedule values.
 * 2. Invokes [RemainingSupplyCalculator.calculateRemainingDays] dividing projected supply by daily consumption.
 * 3. Adds calculated remaining days to current reference date (`today.plusDays(days)`).
 * 4. Returns [RefillEstimate.Available] with days and date, or [RefillEstimate.Unavailable].
 * ============================================================================
 *
 * @param recordedSupply Recorded supply stock amount.
 * @param dailyConsumption Total daily consumption amount.
 * @param projectedSupply Projected remaining supply stock.
 * @param today Reference date, defaulting to today.
 * @return [RefillEstimate] outcome.
 */
fun estimateRefill(
    recordedSupply: Double?,
    dailyConsumption: Double?,
    projectedSupply: Double?,
    today: LocalDate = LocalDate.now()
): RefillEstimate {
    val missingStock = recordedSupply == null || !recordedSupply.isFinite() || recordedSupply < 0
    val missingSchedule = dailyConsumption == null || !dailyConsumption.isFinite() || dailyConsumption <= 0
    if (missingStock && missingSchedule) return RefillEstimate(missingInformation = "Record supply and set a daily schedule.")
    if (missingStock) return RefillEstimate(missingInformation = "Record current supply.")
    if (missingSchedule) return RefillEstimate(missingInformation = "Set a complete daily schedule.")
    if (projectedSupply == null || !projectedSupply.isFinite() || projectedSupply < 0) {
        return RefillEstimate(missingInformation = "Check supply and schedule.")
    }
    val days = RemainingSupplyCalculator.calculateRemainingDays(projectedSupply, dailyConsumption)
        ?: return RefillEstimate(missingInformation = "Check supply and schedule.")
    val date = runCatching { today.plusDays(days.toLong()) }.getOrNull()
        ?: return RefillEstimate(missingInformation = "Check supply and schedule.")
    return RefillEstimate(remainingDays = days, refillDate = date)
}
