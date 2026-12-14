package com.example.medclock.supply

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import kotlin.math.floor

/** Result status of a supply and consumption check. */
sealed interface SupplyCheckResult {
    /**
     * Check ready and complete.
     *
     * @property supply Remaining stock quantity.
     * @property dosePerIntake Quantity taken per dose.
     * @property intakesPerDay Number of distinct dose intakes per day.
     * @property dailyConsumption Total daily consumption.
     * @property daysLeft Whole days of supply remaining.
     */
    data class Ready(
        val supply: Double,
        val dosePerIntake: Double,
        val intakesPerDay: Int,
        val dailyConsumption: Double,
        val daysLeft: Int
    ) : SupplyCheckResult

    /** Supply stock quantity is missing or invalid. */
    data object MissingSupply : SupplyCheckResult

    /** Daily consumption schedule is missing or invalid. */
    data object MissingDailyConsumption : SupplyCheckResult
}

private val supplyCheckTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

/**
 * Checks supply stock level and daily consumption schedule.
 *
 * @param savedSupply Recorded stock level.
 * @param dosePerIntake Intake quantity per dose.
 * @param doseTimes List of dose time strings.
 * @return [SupplyCheckResult] outcome.
 */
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
    val daysLeft = floor(savedSupply / dailyConsumption + 1e-9).toInt()
    return SupplyCheckResult.Ready(savedSupply, dosePerIntake, intakesPerDay, dailyConsumption, daysLeft)
}

/**
 * Checks supply stock level and daily consumption schedule using text string inputs.
 *
 * @param savedSupplyText Supply text string.
 * @param dosePerIntakeText Dose intake text string.
 * @param doseTimes List of dose time strings.
 * @return [SupplyCheckResult] outcome.
 */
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
