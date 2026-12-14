package com.example.medclock.data

/**
 * Representation of a medication stock form, its label, and user supply question.
 * No conversion from medication strength to stock quantity is inferred.
 *
 * @property unit Stock unit identifier.
 * @property label User-facing display label.
 * @property supplyQuestion Form prompt question text.
 */
data class MedicationForm(
    val unit: String,
    val label: String,
    val supplyQuestion: String
)

/** Catalog of supported medication forms. */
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

/**
 * Returns the [MedicationForm] corresponding to a given stock unit.
 *
 * @param unit Input stock unit.
 * @return Matching [MedicationForm] or `null` if not found.
 */
fun medicationFormForUnit(unit: String): MedicationForm? =
    MEDICATION_FORMS.firstOrNull { it.unit == normalizeDosageUnit(unit) }

/**
 * Returns the display label for a given stock unit.
 *
 * @param unit Target unit string.
 * @return Label string or raw unit if custom.
 */
fun medicationFormLabel(unit: String): String = medicationFormForUnit(unit)?.label ?: unit

/**
 * Determines whether changing stock units requires resetting entered quantity fields.
 *
 * @param oldUnit Previously selected unit.
 * @param newUnit Newly selected unit.
 * @param stock Currently entered stock string.
 * @param doses Currently entered per-dose quantity strings.
 * @return `true` if quantities must be reset; `false` otherwise.
 */
fun requiresQuantityReset(oldUnit: String, newUnit: String, stock: String, doses: List<String>): Boolean =
    normalizeDosageUnit(oldUnit) != normalizeDosageUnit(newUnit) &&
            (stock.isNotBlank() || doses.any { it.isNotBlank() })

// Strength describes the label; stock units describe quantities on hand.
private val CONCENTRATION_UNITS = listOf("mg/mL", "mcg/mL", "mg/5 mL", "IU/mL", "%")
private val SOLID_STRENGTH_UNITS = listOf("mg", "mcg", "g", "IU")

/**
 * Normalizes strength unit strings.
 *
 * @param unit Input strength unit.
 * @return Normalized strength unit string.
 */
fun normalizeStrengthUnit(unit: String): String? =
    CONCENTRATION_UNITS.firstOrNull { it.equals(unit.trim(), ignoreCase = true) }
        ?: normalizeDosageUnit(unit)

/**
 * Returns valid strength units for a specified stock unit form.
 *
 * @param stockUnit Selected stock unit.
 * @return List of matching strength units.
 */
fun strengthUnitsForForm(stockUnit: String): List<String> = when (normalizeDosageUnit(stockUnit)) {
    "tablets", "capsules" -> SOLID_STRENGTH_UNITS
    "mL", "drops" -> CONCENTRATION_UNITS
    "g", "mg", "mcg", "IU" -> SOLID_STRENGTH_UNITS
    else -> emptyList()
}

/**
 * Validates strength unit compatibility against the selected stock form.
 *
 * @param stockUnit Selected stock form unit.
 * @param strengthUnit Selected strength unit.
 * @return Error message if incompatible; `null` if valid.
 */
fun strengthFormError(stockUnit: String, strengthUnit: String): String? {
    if (medicationFormForUnit(stockUnit) == null) return "Choose your medication form."
    if (normalizeStrengthUnit(strengthUnit) !in strengthUnitsForForm(stockUnit)) {
        return "Choose a strength unit that matches the medication form."
    }
    return null
}
