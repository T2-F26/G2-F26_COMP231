package com.example.medclock.supply

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Display model summarizing medication supply stock, projected remaining supply, refill date, and notes.
 *
 * @property recorded Formatted recorded stock string.
 * @property remaining Formatted remaining projected stock string.
 * @property refillDate Formatted estimated refill date string.
 * @property daysLeft Formatted remaining days label.
 * @property updated Formatted last update timestamp string or `null`.
 * @property note Explanatory note or status message.
 */
data class SupplySummary(
    val recorded: String,
    val remaining: String,
    val refillDate: String,
    val daysLeft: String,
    val updated: String?,
    val note: String?
)

/**
 * Builds a [SupplySummary] instance for UI display based on recorded and projected stock inputs.
 *
 * @param recordedSupply Recorded stock amount.
 * @param projectedSupply Current projected stock amount.
 * @param unit Stock unit string.
 * @param refill Calculated [RefillEstimate].
 * @param updatedAtMillis Timestamp of last stock update.
 * @param locale Target locale.
 * @param zone Target time zone.
 * @return Formatted [SupplySummary] instance.
 */
fun buildSupplySummary(
    recordedSupply: Double?,
    projectedSupply: Double?,
    unit: String,
    refill: RefillEstimate,
    updatedAtMillis: Long?,
    locale: Locale = Locale.getDefault(),
    zone: ZoneId = ZoneId.systemDefault()
): SupplySummary {
    val missing = "Not recorded"
    fun valid(value: Double?) = value?.takeIf { it.isFinite() && it >= 0 }
    fun quantity(value: Double?) = valid(value)?.let {
        "${formatSupplyQuantity(it)} $unit".trim()
    } ?: missing
    val recorded = valid(recordedSupply)
    val projected = if (recorded != null) valid(projectedSupply) else null
    val days = if (projected != null) refill.remainingDays?.takeIf { it >= 0 } else null
    val hasRefill = days != null && refill.refillDate != null
    val updated = if (recorded != null) updatedAtMillis?.takeIf { it >= 0 }?.let {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale).format(Instant.ofEpochMilli(it).atZone(zone))
    } else null
    val note = when {
        recorded == null -> "Record current supply to plan refills."
        projected == null -> "Set a complete medication schedule to calculate remaining supply."
        !hasRefill -> "Refill information is unavailable. Check supply and schedule."
        else -> "Refill reminder when 7 days or less of estimated supply remain."
    }
    return SupplySummary(
        recorded = quantity(recorded),
        remaining = quantity(projected),
        refillDate = if (hasRefill) refill.displayDate(locale) else missing,
        daysLeft = if (!hasRefill || days == null) missing else if (days == 1) "1 day" else "$days days",
        updated = updated,
        note = note
    )
}
