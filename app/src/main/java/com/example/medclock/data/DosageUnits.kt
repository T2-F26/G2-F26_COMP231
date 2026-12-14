package com.example.medclock.data

/** Standard list of supported dosage and supply measurement units. */
val DOSAGE_UNITS = listOf("mg", "mcg", "g", "mL", "tablets", "capsules", "drops", "IU")

/** Internal map normalizing singular unit terms to plural dosage units. */
private val SINGULAR_UNITS = mapOf(
    "tablet" to "tablets",
    "capsule" to "capsules",
    "drop" to "drops"
)

/**
 * Normalizes a raw unit string against supported dosage units and singular unit synonyms.
 *
 * @param unit Input raw unit string.
 * @return Normalized canonical unit string from [DOSAGE_UNITS], or `null` if unrecognized.
 */
fun normalizeDosageUnit(unit: String): String? {
    val trimmed = unit.trim()
    return DOSAGE_UNITS.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        ?: SINGULAR_UNITS[trimmed.lowercase()]
}
