package com.example.medclock.supply

import android.app.NotificationManager
import android.content.Context

private const val LOW_SUPPLY_NOTIFICATION_ID = 1

fun lowSupplyNotificationTag(medicationId: String): String = "low-supply:$medicationId"

fun cancelLowSupplyNotification(context: Context, medicationId: String) {
    context.applicationContext
        .getSystemService(NotificationManager::class.java)
        ?.cancel(lowSupplyNotificationTag(medicationId), LOW_SUPPLY_NOTIFICATION_ID)
}
