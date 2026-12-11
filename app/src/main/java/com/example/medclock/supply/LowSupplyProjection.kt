package com.example.medclock.supply

import com.example.medclock.data.SavedMedication
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Adapts the existing supply estimate to Josefina's reminder updater.
 * Uses the actual total of all dose quantities, not a fixed quantity per intake.
 */
fun projectedSupplyCheck(
    medication: SavedMedication,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault()
): SupplyCheckResult {
    val stock = medication.supplyQuantity
    if (stock == null || !stock.isFinite() || stock < 0) return SupplyCheckResult.MissingSupply
    val daily = medication.dailyDoseTotal ?: return SupplyCheckResult.MissingDailyConsumption
    val projected = projectRemainingSupply(stock, medication.stockUpdatedAtMillis,
        medication.doseTimes, medication.doseQuantities, now, zone)
        ?: return SupplyCheckResult.MissingDailyConsumption
    val estimate = estimateRefill(stock, daily, projected, Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
    val days = estimate.remainingDays ?: return SupplyCheckResult.MissingDailyConsumption
    // Ready's per-intake field is an average for compatibility; daily and daysLeft are exact schedule totals.
    return SupplyCheckResult.Ready(projected, daily / medication.doseTimes.size,
        medication.doseTimes.size, daily, days)
}

/** Next prescribed dose time, independent of medication notification overrides. */
fun nextSupplyCheck(medication: SavedMedication, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    if (projectedSupplyCheck(medication, now, zone) !is SupplyCheckResult.Ready) return null
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return medication.doseTimes.mapNotNull { value ->
        val time = runCatching { LocalTime.parse(value) }.getOrNull() ?: return@mapNotNull null
        val today = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        if (today > now) today else date.plusDays(1).atTime(time).atZone(zone).toInstant().toEpochMilli()
    }.minOrNull()
}
