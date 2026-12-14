package com.example.medclock.supply

import com.example.medclock.data.SavedMedication
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.nextScheduledAlarm
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Calculates remaining projected supply amount for a saved medication at a specific timestamp.
 *
 * @param medication Target [SavedMedication] record.
 * @param now Reference timestamp epoch milliseconds.
 * @param zone Time zone, defaulting to system default.
 * @return Projected remaining supply quantity, or `null` if data incomplete.
 */
fun projectMedicationSupply(medication: SavedMedication, now: Long, zone: ZoneId = ZoneId.systemDefault()): Double? =
    projectRemainingSupply(
        medication.projectionStock ?: medication.supplyQuantity,
        medication.projectionUpdatedAtMillis ?: medication.stockUpdatedAtMillis,
        medication.doseTimes, medication.doseQuantities, now, zone, medication.weekdays
    )

/**
 * Calculates refill date estimate for a saved medication.
 *
 * @param medication Target medication record.
 * @param projected Current projected supply amount.
 * @param now Reference timestamp.
 * @param zone Target time zone.
 * @return [RefillEstimate] outcome.
 */
fun medicationRefillEstimate(
    medication: SavedMedication,
    projected: Double?,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault()
): RefillEstimate {
    val local = Instant.ofEpochMilli(now).atZone(zone)
    val original = estimateRefill(medication.supplyQuantity, medication.dailyDoseTotal, projected, local.toLocalDate())
    if (medication.weekdays == EVERY_WEEKDAY || projected == null || original.missingInformation != null) return original
    return estimateWeeklyRefill(projected, medication.doseTimes, medication.doseQuantities, medication.weekdays, local)
}

/**
 * Adapts actual scheduled dose quantities to [SupplyCheckResult] for low-supply updater evaluation.
 *
 * @param medication Target medication.
 * @param now Reference timestamp.
 * @param zone Target time zone.
 * @return [SupplyCheckResult] outcome.
 */
fun projectedSupplyCheck(
    medication: SavedMedication,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault()
): SupplyCheckResult {
    val stock = medication.supplyQuantity
    if (stock == null || !stock.isFinite() || stock < 0) return SupplyCheckResult.MissingSupply
    val total = medication.dailyDoseTotal ?: return SupplyCheckResult.MissingDailyConsumption
    val projected = projectMedicationSupply(medication, now, zone) ?: return SupplyCheckResult.MissingDailyConsumption
    val days = medicationRefillEstimate(medication, projected, now, zone).remainingDays ?: return SupplyCheckResult.MissingDailyConsumption
    return SupplyCheckResult.Ready(
        projected, total / medication.doseTimes.size,
        medication.doseTimes.size, total, days
    )
}

/**
 * Calculates next epoch millisecond timestamp to re-evaluate low-supply check for a medication.
 *
 * @param medication Target medication.
 * @param now Reference timestamp.
 * @param zone Target time zone.
 * @return Next evaluation timestamp epoch milliseconds or `null`.
 */
fun nextSupplyCheck(medication: SavedMedication, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    if (projectedSupplyCheck(medication, now, zone) !is SupplyCheckResult.Ready) return null
    val local = Instant.ofEpochMilli(now).atZone(zone)
    val dose = medication.doseTimes.mapNotNull { value ->
        val time = runCatching { LocalTime.parse(value) }.getOrNull() ?: return@mapNotNull null
        nextScheduledAlarm(local, time, medication.weekdays)?.toInstant()?.toEpochMilli()
    }.minOrNull() ?: return null
    if (medication.weekdays == EVERY_WEEKDAY) return dose
    return minOf(dose, local.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
}
