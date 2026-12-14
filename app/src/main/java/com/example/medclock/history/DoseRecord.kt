package com.example.medclock.history

/**
 * Enumeration of possible status values for a medication dose reminder.
 *
 * @property label Display string label for the dose status.
 */
enum class DoseStatus(val label: String) {
    /** Dose confirmed taken by user. */
    TAKEN("Taken"),

    /** Dose confirmed not taken by user. */
    NOT_TAKEN("Not Taken"),

    /** Dose reminder expired unanswered. */
    MISSED("Missed");

    companion object {
        /**
         * Resolves a [DoseStatus] enum value from a text label string.
         *
         * @param label Status label string.
         * @return Matching [DoseStatus] or `null`.
         */
        fun fromLabel(label: String): DoseStatus? = values().firstOrNull { it.label == label }
    }
}

/**
 * Data class representing a persisted dose response or missed-dose record.
 *
 * @property id Unique record identifier formatted as `medicationId:scheduledTime`.
 * @property medicationId Target medication identifier.
 * @property name Medication display name.
 * @property scheduledTime Epoch millisecond scheduled dose time.
 * @property status Response status string ("Taken", "Not Taken", "Missed").
 * @property responseTime Epoch millisecond user response timestamp, or `null` if unanswered.
 * @property wasMissed `true` if this record was originally Missed before user recorded a later response.
 */
data class DoseRecord(
    val id: String,
    val medicationId: String,
    val name: String,
    val scheduledTime: Long,
    val status: String,
    val responseTime: Long?,
    val wasMissed: Boolean = false
) {
    companion object {
        /** Generates canonical unique dose record ID string from medication ID and scheduled timestamp. */
        fun idFor(medicationId: String, scheduledTime: Long): String = "$medicationId:$scheduledTime"
    }
}

/** Type alias retaining source compatibility with earlier controller type references. */
typealias DoseHistoryRecord = DoseRecord
