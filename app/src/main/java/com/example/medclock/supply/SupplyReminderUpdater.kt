package com.example.medclock.supply


interface SupplyReminderNotifier {
    fun show(medicationId: String, medicationName: String, estimatedDays: Int): Boolean
    fun cancel(medicationId: String)
}

enum class SupplyReminderAction { Shown, Cancelled, Failed }

class SupplyReminderUpdater(
    private val notifier: SupplyReminderNotifier,
    private val thresholdDays: Int = DEFAULT_LOW_SUPPLY_DAYS
) {
    init {
        require(thresholdDays >= 0) { "thresholdDays must be 0 or more" }
    }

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
        const val DEFAULT_LOW_SUPPLY_DAYS = 7
    }
}
