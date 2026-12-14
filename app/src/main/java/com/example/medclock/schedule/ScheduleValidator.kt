package com.example.medclock.schedule

/**
 * Result data class for schedule validation operations.
 *
 * @property errors List of validation error description strings.
 */
data class ValidationResult(val errors: List<String>) {
    /** Returns `true` if no validation errors were found. */
    val isValid: Boolean get() = errors.isEmpty()
}

/** Validates a daily medication schedule before it is persisted. */
object ScheduleValidator {

    private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

    /**
     * Validates dose times, dose quantity, and dosage/supply unit compatibility.
     *
     * @param doseTimes List of dose times formatted as 24-hour `HH:mm`.
     * @param doseQuantity Dose quantity per intake (e.g., 1.0).
     * @param doseUnit Unit selected for the dose.
     * @param supplyUnit Unit of saved supply, or `null` if no supply record exists.
     * @return [ValidationResult] containing error messages if any.
     */
    fun validate(
        doseTimes: List<String>,
        doseQuantity: Double?,
        doseUnit: String,
        supplyUnit: String? = null
    ): ValidationResult {
        val errors = mutableListOf<String>()

        if (doseTimes.isEmpty()) errors += "Enter at least one dose time."
        doseTimes.filterNot { TIME_REGEX.matches(it.trim()) }
            .forEach { errors += "\"$it\" is not a valid time (use HH:mm)." }
        if (doseTimes.map { it.trim() }.toSet().size != doseTimes.size) errors += "Dose times must not repeat."

        if (doseQuantity == null || doseQuantity <= 0.0) errors += "Dose quantity must be greater than zero."
        if (doseUnit.isBlank()) errors += "Select a dose unit."
        if (supplyUnit != null && doseUnit.isNotBlank() &&
            !doseUnit.trim().equals(supplyUnit.trim(), ignoreCase = true)
        ) errors += "Dose unit must match the supply unit ($supplyUnit)."

        return ValidationResult(errors)
    }
}
