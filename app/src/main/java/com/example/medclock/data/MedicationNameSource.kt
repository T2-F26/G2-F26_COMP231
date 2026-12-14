package com.example.medclock.data

/**
 * Data model for a saved medication name record.
 *
 * @property id Unique medication ID.
 * @property name Trimmed medication name.
 */
data class MedicationName(
    val id: String,
    val name: String
)

/** Functional interface for retrieving saved medication names. */
fun interface MedicationNameSource {
    /** Returns list of saved medication names. */
    fun loadNames(): List<MedicationName>
}

/**
 * Returns a cleaned, non-empty, case-insensitive sorted list of saved medication names.
 *
 * @return Sorted list of [MedicationName] records.
 */
fun MedicationNameSource.savedMedicationNames(): List<MedicationName> =
    loadNames()
        .map { it.copy(name = it.name.trim()) }
        .filter { it.name.isNotEmpty() }
        .sortedWith(
            compareBy<MedicationName, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.id }
        )
