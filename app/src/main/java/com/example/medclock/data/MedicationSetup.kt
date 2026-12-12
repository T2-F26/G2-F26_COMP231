package com.example.medclock.data

import com.example.medclock.schedule.ScheduleValidator
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.validWeekdays
import com.example.medclock.supply.SupplyInputValidator

/** Customer-entered values only. No quantities or dose instructions are inferred. */
data class MedicationSetupDose(val time: String, val quantity: String, val reminderTime: String = "")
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

/** Suggest matching count/volume units only; strength units do not establish the form. */
fun suggestedSupplyUnit(dosageUnit: String): String? =
    normalizeDosageUnit(dosageUnit)?.takeIf { it in setOf("tablets", "capsules", "drops", "mL") }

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
