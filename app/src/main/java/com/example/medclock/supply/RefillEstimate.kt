package com.example.medclock.supply

import com.example.medclock.data.RemainingSupplyCalculator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** An estimate, not evidence that the user took any medication. */
data class RefillEstimate(
    val remainingDays: Int? = null,
    val refillDate: LocalDate? = null,
    val missingInformation: String? = null
) {
    fun displayDate(locale: Locale = Locale.getDefault()): String =
        refillDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
            ?: "Not recorded"
}

/** Uses the same projected stock as the medication supply card. */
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
