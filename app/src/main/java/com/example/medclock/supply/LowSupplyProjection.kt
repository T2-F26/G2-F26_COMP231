package com.example.medclock.supply

import com.example.medclock.data.SavedMedication
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.nextScheduledAlarm
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

fun projectMedicationSupply(medication: SavedMedication, now: Long, zone: ZoneId = ZoneId.systemDefault()): Double? =
    projectRemainingSupply(medication.projectionStock ?: medication.supplyQuantity,
        medication.projectionUpdatedAtMillis ?: medication.stockUpdatedAtMillis,
        medication.doseTimes, medication.doseQuantities, now, zone, medication.weekdays)

fun medicationRefillEstimate(medication: SavedMedication, projected: Double?, now: Long, zone: ZoneId = ZoneId.systemDefault()): RefillEstimate {
    val local = Instant.ofEpochMilli(now).atZone(zone)
    val original = estimateRefill(medication.supplyQuantity, medication.dailyDoseTotal, projected, local.toLocalDate())
    if (medication.weekdays == EVERY_WEEKDAY || projected == null || original.missingInformation != null) return original
    return estimateWeeklyRefill(projected, medication.doseTimes, medication.doseQuantities, medication.weekdays, local)
}

/** Adapt actual scheduled quantities to the existing notification updater. */
fun projectedSupplyCheck(medication: SavedMedication, now: Long, zone: ZoneId = ZoneId.systemDefault()): SupplyCheckResult {
    val stock = medication.supplyQuantity
    if (stock == null || !stock.isFinite() || stock < 0) return SupplyCheckResult.MissingSupply
    val total = medication.dailyDoseTotal ?: return SupplyCheckResult.MissingDailyConsumption
    val projected = projectMedicationSupply(medication, now, zone) ?: return SupplyCheckResult.MissingDailyConsumption
    val days = medicationRefillEstimate(medication, projected, now, zone).remainingDays ?: return SupplyCheckResult.MissingDailyConsumption
    return SupplyCheckResult.Ready(projected, total / medication.doseTimes.size,
        medication.doseTimes.size, total, days)
}

/** Check at dose times and, for selected weekdays, at midnight as calendar days left change. */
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
