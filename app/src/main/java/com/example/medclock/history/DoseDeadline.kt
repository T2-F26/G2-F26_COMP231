package com.example.medclock.history

/** Deadline starts when Android accepts the reminder notification. */
object DoseDeadline {
    const val DELAY_MILLIS = 5 * 60 * 1000L

    fun isDue(deliveredAt: Long, now: Long, trackingEnabled: Boolean): Boolean =
        trackingEnabled && deliveredAt >= 0 && now >= deliveredAt && now - deliveredAt >= DELAY_MILLIS

    fun responseAllowed(existingStatus: String?, deliveredAt: Long?, now: Long, trackingEnabled: Boolean): Boolean =
        existingStatus == null && (deliveredAt == null || !isDue(deliveredAt, now, trackingEnabled))
}
