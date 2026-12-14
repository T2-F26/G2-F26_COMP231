package com.example.medclock.data

import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.ScheduleValidator
import com.example.medclock.schedule.validWeekdays
import com.example.medclock.supply.SupplyInputValidator

/**
 * Single dose configuration input within the medication setup form.
 *
 * @property time Scheduled dose time (`HH:mm`).
 * @property quantity Prescribed dose quantity text.
 * @property reminderTime Optional custom reminder alert time override string.
 */
data class MedicationSetupDose(
    val time: String,
    val quantity: String,
    val reminderTime: String = ""
)

/**
 * Complete user form setup payload for creating or configuring a medication record.
 *
 * @property name Medication name.
 * @property dosage Dosage amount.
 * @property dosageUnit Dosage strength unit.
 * @property supplyUnit Stock unit.
 * @property supplyQuantity Total recorded supply quantity string.
 * @property doses Prescribed dose items list.
 * @property remindersEnabled Whether notifications are enabled.
 * @property weekdays Set of active ISO weekday numbers (1 = Monday, 7 = Sunday).
 */
data class MedicationSetup(
    val name: String,
    val dosage: String,
    val dosageUnit: String,
    val supplyUnit: String,
    val supplyQuantity: String = "",
    val doses: List<MedicationSetupDose> = emptyList(),
    val remindersEnabled: Boolean = true,
    val weekdays: Set<Int> = EVERY_WEEKDAY
)

/**
 * Suggests matching count or volume units only; strength alone does not establish stock form.
 *
 * @param dosageUnit Input dosage unit.
 * @return Suggested supply unit string or `null`.
 */
fun suggestedSupplyUnit(dosageUnit: String): String? =
    normalizeDosageUnit(dosageUnit)?.takeIf { it in setOf("tablets", "capsules", "drops", "mL") }

/**
 * Validates complete medication setup payload inputs.
 *
 * @param setup [MedicationSetup] instance.
 * @return Map of field keys to error messages. An empty map indicates setup is valid.
 */
fun validateMedicationSetup(setup: MedicationSetup): Map<String, String> {
    val errors = MedicationInputValidator.validate(setup.name, setup.dosage, setup.dosageUnit).toMutableMap()
    if (!validWeekdays(setup.weekdays)) errors["weekdays"] = "Select at least one day."
    val unit = normalizeDosageUnit(setup.supplyUnit)
    if (unit == null) errors["supplyUnit"] = "Choose your medication form."
    else strengthFormError(unit, setup.dosageUnit)?.let { errors["dosageUnit"] = it }
    if (setup.supplyQuantity.isNotBlank() && unit != null) {
        SupplyInputValidator.validate(setup.supplyQuantity, unit)[SupplyInputValidator.QUANTITY]?.let { errors["supplyQuantity"] = it }
    }
    val times = setup.doses.map { it.time.trim() }
    val alerts = setup.doses.map { it.reminderTime.trim().ifBlank { it.time.trim() } }
    if (times.distinct().size != times.size) errors["schedule"] = "Dose times must not repeat."
    if (alerts.distinct().size != alerts.size) errors["reminders"] = "Reminder times must not repeat."
    setup.doses.forEachIndexed { index, dose ->
        val amount = dose.quantity.trim().toDoubleOrNull()
        val validation = ScheduleValidator.validate(listOf(dose.time.trim()), amount, unit.orEmpty(), unit)
        val error = when {
            amount == null || !amount.isFinite() || amount <= 0 -> "Enter a valid positive quantity."
            !validation.isValid -> validation.errors.joinToString(" ")
            !Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(alerts[index]) -> "Choose a valid reminder time."
            else -> null
        }
        if (error != null) errors["dose$index"] = error
    }
    if (setup.doses.isNotEmpty() && !setup.doses.sumOf { it.quantity.trim().toDoubleOrNull() ?: Double.NaN }.isFinite() && errors.keys.none { it.startsWith("dose") }) {
        errors["schedule"] = "Total dose quantity is too large."
    }
    return errors
}
