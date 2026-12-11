package com.example.medclock.supply

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import kotlin.math.floor

sealed interface SupplyCheckResult {
    data class Ready(
        val supply: Double,
        val dosePerIntake: Double,
        val intakesPerDay: Int,
        val dailyConsumption: Double,
        val daysLeft: Int
    ) : SupplyCheckResult

    data object MissingSupply : SupplyCheckResult

    data object MissingDailyConsumption : SupplyCheckResult
}

private val supplyCheckTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)


fun checkSupplyAndConsumption(
    savedSupply: Double?,
    dosePerIntake: Double?,
    doseTimes: List<String>
): SupplyCheckResult {
    if (savedSupply == null || !savedSupply.isFinite() || savedSupply < 0.0) {
        return SupplyCheckResult.MissingSupply
    }
    if (dosePerIntake == null || !dosePerIntake.isFinite() || dosePerIntake <= 0.0) {
        return SupplyCheckResult.MissingDailyConsumption
    }
    val intakesPerDay = doseTimes.mapNotNull(::parseSupplyCheckTime).distinct().size
    if (intakesPerDay == 0) return SupplyCheckResult.MissingDailyConsumption

    val dailyConsumption = dosePerIntake * intakesPerDay
    // Small tolerance so values like 0.3 / 0.1 count as 3 full days, not 2.
    val daysLeft = floor(savedSupply / dailyConsumption + 1e-9).toInt()
    return SupplyCheckResult.Ready(savedSupply, dosePerIntake, intakesPerDay, dailyConsumption, daysLeft)
}

fun checkSupplyAndConsumptionText(
    savedSupplyText: String?,
    dosePerIntakeText: String?,
    doseTimes: List<String>
): SupplyCheckResult = checkSupplyAndConsumption(
    savedSupply = savedSupplyText.toSupplyAmountOrNull(),
    dosePerIntake = dosePerIntakeText.toSupplyAmountOrNull(),
    doseTimes = doseTimes
)

private fun String?.toSupplyAmountOrNull(): Double? =
    this?.trim()?.replace(',', '.')?.toDoubleOrNull()

private fun parseSupplyCheckTime(value: String): LocalTime? = try {
    LocalTime.parse(value.trim(), supplyCheckTimeFormat)
} catch (_: DateTimeParseException) {
    null
}
