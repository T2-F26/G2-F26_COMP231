package com.example.medclock.data

/** Presentation of the existing stock unit. No strength-to-stock conversion is inferred. */
data class MedicationForm(val unit: String, val label: String, val supplyQuestion: String)

val MEDICATION_FORMS = listOf(
    MedicationForm("tablets", "Tablet", "How many tablets do you have?"),
    MedicationForm("capsules", "Capsule", "How many capsules do you have?"),
    MedicationForm("mL", "Liquid (mL)", "How much liquid do you have (mL)?"),
    MedicationForm("drops", "Drops", "How many drops do you have?"),
    MedicationForm("g", "Measured amount (g)", "How much do you have (g)?"),
    MedicationForm("mg", "Measured amount (mg)", "How much do you have (mg)?"),
    MedicationForm("mcg", "Measured amount (mcg)", "How much do you have (mcg)?"),
    MedicationForm("IU", "Measured amount (IU)", "How much do you have (IU)?")
)

fun medicationFormForUnit(unit: String): MedicationForm? =
    MEDICATION_FORMS.firstOrNull { it.unit == normalizeDosageUnit(unit) }

fun medicationFormLabel(unit: String): String = medicationFormForUnit(unit)?.label ?: unit

/** Only a change of stock unit can invalidate entered quantities. Times stay intact. */
fun requiresQuantityReset(oldUnit: String, newUnit: String, stock: String, doses: List<String>): Boolean =
    normalizeDosageUnit(oldUnit) != normalizeDosageUnit(newUnit) &&
        (stock.isNotBlank() || doses.any { it.isNotBlank() })

// Strength describes the label; stock units describe quantities on hand.
private val CONCENTRATION_UNITS = listOf("mg/mL", "mcg/mL", "mg/5 mL", "IU/mL", "%")
private val SOLID_STRENGTH_UNITS = listOf("mg", "mcg", "g", "IU")

fun normalizeStrengthUnit(unit: String): String? =
    CONCENTRATION_UNITS.firstOrNull { it.equals(unit.trim(), ignoreCase = true) }
        ?: normalizeDosageUnit(unit)

fun strengthUnitsForForm(stockUnit: String): List<String> = when (normalizeDosageUnit(stockUnit)) {
    "tablets", "capsules" -> SOLID_STRENGTH_UNITS
    "mL", "drops" -> CONCENTRATION_UNITS
    "g", "mg", "mcg", "IU" -> SOLID_STRENGTH_UNITS
    else -> emptyList()
}

fun strengthFormError(stockUnit: String, strengthUnit: String): String? {
    if (medicationFormForUnit(stockUnit) == null) return "Choose your medication form."
    if (normalizeStrengthUnit(strengthUnit) !in strengthUnitsForForm(stockUnit)) {
        return "Choose a strength unit that matches the medication form."
    }
    return null
}
