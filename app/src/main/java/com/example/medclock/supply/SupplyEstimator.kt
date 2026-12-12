package com.example.medclock.supply

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.validWeekdays
import com.example.medclock.schedule.selectedDateCount

data class DoseConfirmation(
    val takenAt: LocalDateTime,
    val takenOnTime: Boolean
)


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

fun formatSupplyQuantity(value: Double): String =
    BigDecimal.valueOf(value)
        .setScale(2, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

/**
 * Schedule-based projection only. No dose is treated as confirmed taken.
 * Assumes the current schedule has applied since the recorded stock update.
 * The stock update itself is excluded; the end of the period is included.
 * Returns null if the information needed for a projection is unavailable.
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
