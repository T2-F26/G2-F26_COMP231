package com.example.medclock.supply

import com.example.medclock.schedule.validWeekdays
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * ============================================================================
 * ALGORITHM: Custom Weekday Refill Estimation Algorithm
 * ============================================================================
 * Calculates estimated refill date for medications with custom active weekday schedules.
 *
 * Steps:
 * 1. Checks validity of input stock, dose times, dose quantities, and active [weekdays].
 * 2. Sums total dose consumption per active week.
 * 3. Fast-forwards complete weekly consumption cycles using BigDecimal integer division
 *    to bound iteration complexity.
 * 4. Iterates day-by-day over remaining partial week doses until stock is exhausted.
 * 5. Returns [RefillEstimate] with calendar days until the first future scheduled
 *    dose that the projected stock cannot cover.
 * ============================================================================
 *
 * @param projected Projected current remaining stock.
 * @param times List of daily dose time strings (`HH:mm`).
 * @param quantities Map of dose time to intake quantity.
 * @param weekdays Active ISO weekdays set.
 * @param now Reference current zoned datetime.
 * @return [RefillEstimate] outcome.
 */
fun estimateWeeklyRefill(
    projected: Double,
    times: List<String>,
    quantities: Map<String, Double>,
    weekdays: Set<Int>,
    now: ZonedDateTime
): RefillEstimate {
    val unavailable = RefillEstimate(missingInformation = "Check supply and schedule.")
    if (!projected.isFinite() || projected < 0 || !validWeekdays(weekdays) || times.isEmpty() || times.distinct().size != times.size) return unavailable
    val doses = times.map { time ->
        val parsed = runCatching { LocalTime.parse(time) }.getOrNull() ?: return unavailable
        val quantity = quantities[time]?.takeIf { it.isFinite() && it > 0 } ?: return unavailable
        parsed to BigDecimal.valueOf(quantity)
    }.sortedBy { it.first }
    val today = now.toLocalDate()
    if (projected == 0.0) return RefillEstimate(0, today)
    var remaining = BigDecimal.valueOf(projected)
    val week = doses.fold(BigDecimal.ZERO) { total, dose -> total + dose.second }.multiply(BigDecimal.valueOf(weekdays.size.toLong()))
    var date = today
    fun result(): RefillEstimate {
        val days = ChronoUnit.DAYS.between(today, date)
        return if (days in 0..Int.MAX_VALUE.toLong()) RefillEstimate(days.toInt(), date) else unavailable
    }
    if (date.dayOfWeek.value in weekdays) for ((time, amount) in doses) {
        if (!date.atTime(time).atZone(now.zone).isAfter(now)) continue
        if (remaining < amount) return result()
        remaining -= amount
    }
    date = date.plusDays(1)
    val weeks = remaining.divide(week, 0, RoundingMode.DOWN)
    if (weeks > BigDecimal.valueOf(Int.MAX_VALUE.toLong() / 7)) return unavailable
    val count = weeks.toLong()
    date = date.plusWeeks(count)
    remaining -= week.multiply(BigDecimal.valueOf(count))
    repeat(7) {
        if (date.dayOfWeek.value in weekdays) for ((_, amount) in doses) {
            if (remaining < amount) return result()
            remaining -= amount
        }
        date = date.plusDays(1)
    }
    return unavailable
}
