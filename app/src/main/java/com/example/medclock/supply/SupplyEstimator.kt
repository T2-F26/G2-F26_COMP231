package com.example.medclock.supply

import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.selectedDateCount
import com.example.medclock.schedule.validWeekdays
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Data model for a confirmed dose intake log.
 *
 * @property takenAt Datetime dose was confirmed.
 * @property takenOnTime Whether dose was confirmed taken on time.
 */
data class DoseConfirmation(
    val takenAt: LocalDateTime,
    val takenOnTime: Boolean
)

/**
 * Estimates remaining supply by subtracting confirmed taken dose quantities.
 *
 * @param currentSupply Initial recorded supply amount.
 * @param dosePerIntake Quantity taken per dose.
 * @param confirmations List of confirmed dose intake records.
 * @param periodStart Evaluation start datetime.
 * @param periodEnd Evaluation end datetime.
 * @return Remaining supply quantity.
 */
fun estimateRemainingSupply(
    currentSupply: Double,
    dosePerIntake: Double,
    confirmations: List<DoseConfirmation>,
    periodStart: LocalDateTime,
    periodEnd: LocalDateTime
): Double {
    require(currentSupply.isFinite() && currentSupply >= 0) { "Current supply cannot be negative." }
    require(dosePerIntake.isFinite() && dosePerIntake > 0) { "Dose per intake must be greater than zero." }
    require(!periodEnd.isBefore(periodStart)) { "The period cannot end before it starts." }

    val confirmedDoses = confirmations.count { confirmation ->
        confirmation.takenOnTime &&
                !confirmation.takenAt.isBefore(periodStart) &&
                !confirmation.takenAt.isAfter(periodEnd)
    }

    return (currentSupply - dosePerIntake * confirmedDoses).coerceAtLeast(0.0)
}

/**
 * Formats numeric supply quantities cleanly, stripping trailing zeros (e.g. 30.0 -> "30", 0.5 -> "0.5").
 *
 * @param value Double quantity value.
 * @return Formatted quantity string.
 */
fun formatSupplyQuantity(value: Double): String =
    BigDecimal.valueOf(value)
        .setScale(2, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

/**
 * ============================================================================
 * ALGORITHM: Schedule-Based Supply Projection Algorithm
 * ============================================================================
 * Projects remaining supply based on elapsed prescribed dose times between the last
 * stock update timestamp and current time, taking into account active weekdays.
 *
 * Steps:
 * This is a schedule-based estimate, not evidence that medication was taken.
 * The stock update instant is excluded; the evaluation instant is included.
 *
 * 1. Validates recorded stock and update timestamp (`stockUpdatedAtMillis <= nowMillis`).
 * 2. Determines start date/time and end date/time in specified [zone].
 * 3. For each prescribed dose time:
 *    a. Calculates elapsed dose instances occurring on active weekdays between start and end.
 *    b. Multiplies dose instance count by dose intake quantity.
 * 4. Subtracts total accumulated consumption from recorded stock.
 * 5. Returns non-negative remaining supply quantity (`coerced to >= 0.0`).
 * ============================================================================
 *
 * @param recordedSupply Recorded stock amount.
 * @param stockUpdatedAtMillis Timestamp of stock recording.
 * @param doseTimes List of daily dose times (`HH:mm`).
 * @param doseQuantities Map of dose time to intake quantity.
 * @param nowMillis Reference evaluation timestamp epoch milliseconds.
 * @param zone Time zone.
 * @param weekdays Set of active ISO weekdays.
 * @return Projected remaining supply quantity, or `null` if inputs invalid.
 */
fun projectRemainingSupply(
    recordedSupply: Double?,
    stockUpdatedAtMillis: Long?,
    doseTimes: List<String>,
    doseQuantities: Map<String, Double>,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
    weekdays: Set<Int> = EVERY_WEEKDAY
): Double? {
    val stock = recordedSupply ?: return null
    val updated = stockUpdatedAtMillis ?: return null
    if (!stock.isFinite() || stock < 0 || updated > nowMillis) return null
    if (!validWeekdays(weekdays) || doseTimes.isEmpty() || doseTimes.distinct().size != doseTimes.size) return null
    val start = Instant.ofEpochMilli(updated).atZone(zone)
    val end = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val startDate = start.toLocalDate()
    val endDate = end.toLocalDate()
    val days = ChronoUnit.DAYS.between(startDate, endDate)
    if (days < 0) return null
    var used = BigDecimal.ZERO
    for (time in doseTimes) {
        val quantity = doseQuantities[time] ?: return null
        if (!quantity.isFinite() || quantity <= 0) return null
        val parsed = runCatching { LocalTime.parse(time) }.getOrNull() ?: return null
        val first = startDate.atTime(parsed).atZone(zone).toInstant()
        val last = endDate.atTime(parsed).atZone(zone).toInstant()
        val startInstant = start.toInstant()
        val endInstant = end.toInstant()
        val count = if (days == 0L) {
            if (startDate.dayOfWeek.value in weekdays && first.isAfter(startInstant) && !first.isAfter(endInstant)) 1L else 0L
        } else {
            selectedDateCount(startDate.plusDays(1), endDate, weekdays) +
                    (if (startDate.dayOfWeek.value in weekdays && first.isAfter(startInstant)) 1L else 0L) +
                    (if (endDate.dayOfWeek.value in weekdays && !last.isAfter(endInstant)) 1L else 0L)
        }
        used += BigDecimal.valueOf(quantity).multiply(BigDecimal.valueOf(count))
    }
    return BigDecimal.valueOf(stock).subtract(used).max(BigDecimal.ZERO).toDouble()
}
