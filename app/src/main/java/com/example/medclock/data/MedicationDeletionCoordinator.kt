package com.example.medclock.data

/** Status outcomes resulting from a medication deletion request. */
enum class MedicationDeletionStatus {
    /** Medication record and future reminders were successfully deleted. */
    DELETED,

    /** Medication record could not be found in storage. */
    NOT_FOUND,

    /** Medication record was removed, but reminder cancellation encountered an error. */
    REMINDER_CANCELLATION_FAILED
}

/**
 * Coordinates medication record deletion, future reminder cancellation, and UI list refresh.
 *
 * @property removeRecord Callback removing the medication record from storage.
 * @property cancelReminders Callback canceling future scheduled alarms for the medication.
 * @property refreshList Callback refreshing active medication lists.
 */
class MedicationDeletionCoordinator(
    private val removeRecord: (String) -> Boolean,
    private val cancelReminders: (String) -> Boolean,
    private val refreshList: () -> Unit
) {

    /**
     * Executes deletion workflow for a confirmed medication ID.
     *
     * @param medicationId Unique medication identifier.
     * @return [MedicationDeletionStatus] outcome status.
     * @throws IllegalArgumentException if [medicationId] is blank.
     */
    fun deleteConfirmed(medicationId: String): MedicationDeletionStatus {
        require(medicationId.isNotBlank()) {
            "Medication ID cannot be empty"
        }

        // Step 1: Remove the medication record.
        val removed = removeRecord(medicationId)
        if (!removed) {
            return MedicationDeletionStatus.NOT_FOUND
        }

        // Step 2: Cancel future reminders.
        val cancelled = try {
            cancelReminders(medicationId)
        } catch (e: Exception) {
            false
        }

        // Step 3: Refresh the medication list.
        refreshList()

        return if (cancelled) {
            MedicationDeletionStatus.DELETED
        } else {
            MedicationDeletionStatus.REMINDER_CANCELLATION_FAILED
        }
    }
}
