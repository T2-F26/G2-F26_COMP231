package com.example.medclock.history

/**
 * Evaluates dose deadline thresholds for tracking missed medication reminder responses.
 * A dose reminder is classified as "Missed" if no user response (Taken/Not Taken) is recorded
 * within 5 minutes of notification delivery.
 */
object DoseDeadline {
    /** Five-minute deadline threshold in milliseconds (5 minutes = 300,000 ms). */
    const val DELAY_MILLIS = 5 * 60 * 1000L

    /**
     * Checks if a delivered dose notification has passed the 5-minute deadline.
     *
     * @param deliveredAt Epoch millisecond timestamp when notification was delivered.
     * @param now Current epoch millisecond timestamp.
     * @param trackingEnabled Whether missed-dose tracking is currently active.
     * @return `true` if tracking is enabled and 5 minutes have elapsed; `false` otherwise.
     */
    fun isDue(deliveredAt: Long, now: Long, trackingEnabled: Boolean): Boolean =
        trackingEnabled && deliveredAt >= 0 && now >= deliveredAt && now - deliveredAt >= DELAY_MILLIS

    /**
     * Determines whether a user response action can still be recorded for a delivered dose.
     *
     * @param existingStatus Existing recorded dose status label, if any.
     * @param deliveredAt Epoch millisecond delivery timestamp.
     * @param now Current timestamp.
     * @param trackingEnabled Whether missed-dose tracking is enabled.
     * @return `true` if response is allowed; `false` if already answered or overdue.
     */
    fun responseAllowed(existingStatus: String?, deliveredAt: Long?, now: Long, trackingEnabled: Boolean): Boolean =
        existingStatus == null && (deliveredAt == null || !isDue(deliveredAt, now, trackingEnabled))
}
