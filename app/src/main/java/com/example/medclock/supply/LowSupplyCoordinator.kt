package com.example.medclock.supply

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.medclock.data.MedicationStore
import com.example.medclock.data.SavedMedication
import org.json.JSONArray

/**
 * ============================================================================
 * ALGORITHM: Low-Supply Coordinator & Notification Algorithm
 * ============================================================================
 * Evaluates recorded and projected medication supply levels for saved medications,
 * managing low-supply notifications when remaining supply falls to <= 7 days.
 *
 * Steps:
 * 1. Iterates over all active medication records.
 * 2. Evaluates `projectedSupplyCheck` to determine current estimated remaining supply days.
 * 3. Cancels warnings for deleted medications, incomplete supply estimates, or supply above 7 days.
 * 4. Suppresses repeat warnings for the same episode, except on restoration or when a visible
 *    warning needs updating.
 * 5. Schedules the earliest next supply check across all medications (dose time, or midnight
 *    when a selected-weekday schedule requires it).
 * ============================================================================
 *
 * @param context Application context.
 */
class LowSupplyCoordinator(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("medclock_low_supply_state", Context.MODE_PRIVATE)
    private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
    private val notifier = LowSupplyNotifier(app)
    private val updater = SupplyReminderUpdater(object : SupplyReminderNotifier {
        override fun show(medicationId: String, medicationName: String, estimatedDays: Int): Boolean =
            notifier.show(medicationId, medicationName, estimatedDays)
        override fun cancel(medicationId: String) = cancelLowSupplyNotification(app, medicationId)
    })

    /**
     * Refreshes low-supply evaluation for all saved medications and schedules next evaluation alarm.
     *
     * @param medications List of medications to evaluate, defaulting to stored list.
     * @param now Reference timestamp.
     * @param restore Whether this refresh is triggered during system reboot restoration.
     */
    fun refresh(
        medications: List<SavedMedication> = MedicationStore(app).getMedications(),
        now: Long = System.currentTimeMillis(),
        restore: Boolean = false
    ) = synchronized(prefs) {
        val ids = medications.map { it.id }.toSet()
        prefs.all.keys.filter { it.startsWith("shown:") && it.removePrefix("shown:") !in ids }
            .forEach { key ->
                cancelLowSupplyNotification(app, key.removePrefix("shown:"))
                prefs.edit().remove(key).apply()
            }
        var next: Long? = null
        for (medication in medications) {
            val check = projectedSupplyCheck(medication, now)
            val key = "shown:${medication.id}"
            val ready = check as? SupplyCheckResult.Ready
            if (ready == null || ready.daysLeft > SupplyReminderUpdater.DEFAULT_LOW_SUPPLY_DAYS) {
                updater.onSupplyChanged(medication.id, medication.name, check)
                prefs.edit().remove(key).apply()
            } else {
                val signature = JSONArray().put(medication.name).put(medication.supplyQuantity)
                    .put(medication.stockUpdatedAtMillis).put(medication.supplyUnit)
                    .put(medication.weekdays.sorted().joinToString(","))
                    .put(medication.doseTimes.sorted().joinToString(";") { "$it=${medication.doseQuantities[it]}" }).toString()
                val previous = prefs.getString(key, null)
                val visible = notifications.activeNotifications.any { it.tag == lowSupplyNotificationTag(medication.id) && it.id == 1 }
                val value = "$signature:${ready.daysLeft}"
                val sameEpisode = previous?.substringBeforeLast(':') == signature
                if (restore || !sameEpisode || (visible && previous != value)) {
                    if (updater.onSupplyChanged(medication.id, medication.name, check) == SupplyReminderAction.Shown) {
                        prefs.edit().putString(key, value).apply()
                    }
                }
            }
            val candidate = nextSupplyCheck(medication, now)
            if (candidate != null && (next == null || candidate < next)) next = candidate
        }
        scheduleNext(next)
    }

    private fun scheduleNext(whenMillis: Long?) {
        val intent = Intent(app, LowSupplyCheckReceiver::class.java).setAction(ACTION_CHECK)
        val pi = requireNotNull(
            PendingIntent.getBroadcast(
                app, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        alarms.cancel(pi)
        if (whenMillis == null) { pi.cancel(); return }
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pi)
            } else {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pi)
            }
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMillis, pi)
        }
    }

    companion object {
        /** Broadcast action string for periodic low-supply check. */
        const val ACTION_CHECK = "com.example.medclock.LOW_SUPPLY_CHECK"
    }
}

/** [BroadcastReceiver] executing periodic low-supply notification evaluation. */
class LowSupplyCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching { LowSupplyCoordinator(context).refresh(restore = intent.action == Intent.ACTION_BOOT_COMPLETED) }
            .onFailure { Log.w("MedClock", "Could not check low medication supply", it) }
    }
}
