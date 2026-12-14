package com.example.medclock.supply

/** Interface abstraction for low-supply notification trigger actions. */
interface SupplyReminderNotifier {
    /** Shows low supply notification. */
    fun show(medicationId: String, medicationName: String, estimatedDays: Int): Boolean

    /** Cancels low supply notification. */
    fun cancel(medicationId: String)
}

/** Action outcome states resulting from supply change notification evaluation. */
enum class SupplyReminderAction {
    /** Low supply notification was shown. */
    Shown,

    /** Low supply notification was cancelled because supply is sufficient. */
    Cancelled,

    /** Notification action failed. */
    Failed
}

/**
 * Updates low-supply reminder notifications whenever a medication's remaining supply changes.
 *
 * @property notifier [SupplyReminderNotifier] interface contract.
 * @property thresholdDays Low supply threshold in days (default = 7 days).
 */
class SupplyReminderUpdater(
    private val notifier: SupplyReminderNotifier,
    private val thresholdDays: Int = DEFAULT_LOW_SUPPLY_DAYS
) {
    init {
        require(thresholdDays >= 0) { "thresholdDays must be 0 or more" }
    }

    /**
     * Evaluates updated supply check result and posts or cancels low-supply notification accordingly.
     *
     * @param medicationId Target medication ID.
     * @param medicationName Display name of medication.
     * @param check Updated [SupplyCheckResult].
     * @return [SupplyReminderAction] outcome state.
     */
    fun onSupplyChanged(
        medicationId: String,
        medicationName: String,
        check: SupplyCheckResult
    ): SupplyReminderAction {
        if (medicationId.isBlank()) return SupplyReminderAction.Failed

        val daysLeft = (check as? SupplyCheckResult.Ready)?.daysLeft
        if (daysLeft == null || daysLeft > thresholdDays) {
            notifier.cancel(medicationId)
            return SupplyReminderAction.Cancelled
        }
        return if (notifier.show(medicationId, medicationName, daysLeft)) {
            SupplyReminderAction.Shown
        } else {
            SupplyReminderAction.Failed
        }
    }

    companion object {
        /** Default threshold in days for low-supply notifications (7 days). */
        const val DEFAULT_LOW_SUPPLY_DAYS = 7
    }
}
