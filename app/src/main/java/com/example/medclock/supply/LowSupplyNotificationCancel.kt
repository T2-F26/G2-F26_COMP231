package com.example.medclock.supply

import android.app.NotificationManager
import android.content.Context

/** Primary notification ID for low medication supply alerts. */
private const val LOW_SUPPLY_NOTIFICATION_ID = 1

/**
 * Generates canonical notification tag string for a medication's low supply alert.
 *
 * @param medicationId Target medication ID.
 * @return Notification tag string (`low-supply:medicationId`).
 */
fun lowSupplyNotificationTag(medicationId: String): String = "low-supply:$medicationId"

/**
 * Cancels active low-supply notification for a medication.
 *
 * @param context Application context.
 * @param medicationId Target medication ID.
 */
fun cancelLowSupplyNotification(context: Context, medicationId: String) {
    context.applicationContext
        .getSystemService(NotificationManager::class.java)
        ?.cancel(lowSupplyNotificationTag(medicationId), LOW_SUPPLY_NOTIFICATION_ID)
}
