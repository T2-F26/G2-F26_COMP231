package com.example.medclock.history

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import org.json.JSONObject

/** Notification ID used for active dose reminder notifications. */
private const val NOTIFICATION_ID_DOSE_REMINDER = 1

/**
 * Unique dose occurrence identifier combining medication ID and scheduled dose instant epoch milliseconds.
 *
 * @property medicationId Target medication identifier.
 * @property medicationName Display name of the medication.
 * @property scheduledTime Scheduled dose instant in epoch milliseconds.
 */
data class DoseOccurrence(
    val medicationId: String,
    val medicationName: String,
    val scheduledTime: Long
) {
    /** Unique composite ID string (`medicationId:scheduledTime`). */
    val id: String get() = DoseRecord.idFor(medicationId, scheduledTime)

    /** Helper placing dose occurrence fields into an intent extra. */
    fun putInto(intent: Intent): Intent = intent
        .putExtra("medicationId", medicationId)
        .putExtra("medicationName", medicationName)
        .putExtra("scheduledTime", scheduledTime)

    companion object {
        /** Reconstructs a [DoseOccurrence] from intent extras. */
        fun fromIntent(intent: Intent): DoseOccurrence? {
            val id = intent.getStringExtra("medicationId") ?: return null
            val name = intent.getStringExtra("medicationName") ?: return null
            val time = intent.getLongExtra("scheduledTime", -1L)
            return if (id.isBlank() || name.isBlank() || time < 0L) null else DoseOccurrence(id, name, time)
        }
    }
}

/**
 * Controller managing dose-response tracking, timeout deadlines, and duplicate notification prevention.
 *
 * ============================================================================
 * ALGORITHM: Duplicate Delivery Prevention Algorithm
 * ============================================================================
 * Prevents redundant notifications or double-recording of the same dose occurrence.
 *
 * Steps:
 * 1. Reads `lastDelivery:{medicationId}:{slot}` timestamp from SharedPreferences.
 * 2. Checks if current occurrence scheduled timestamp is <= recorded last delivery time,
 *    OR if a dose response record already exists for this occurrence ID in history.
 * 3. If either condition is true, ignores redundant receiver actions or notification posts.
 * ============================================================================
 *
 * @param context Application context.
 * @param preferenceName Preference store name for dose history.
 */
class DoseResponseController(
    context: Context,
    preferenceName: String = "medclock_dose_history"
) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
    private val history = DoseHistoryRepository(prefs)
    private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))

    /** Returns `true` if missed-dose tracking is currently active. */
    fun trackingEnabled(): Boolean = prefs.getBoolean("trackingEnabled", false)

    /** Returns list of all recorded dose history entries. */
    fun records(): List<DoseHistoryRecord> = history.getAll()

    /** Records explicit post-deadline user response for an unanswered missed dose. */
    fun recordMissedResponse(doseId: String, taken: Boolean, now: Long = System.currentTimeMillis()): Boolean =
        synchronized(prefs) {
            val prior = history.get(doseId) ?: return@synchronized false
            if (!history.recordMissedResponse(doseId, taken, now)) return@synchronized false
            finish(DoseOccurrence(prior.medicationId, prior.name, prior.scheduledTime))
            true
        }

    private fun existing(occurrence: DoseOccurrence): DoseHistoryRecord? = history.find(occurrence)

    private data class Pending(val occurrence: DoseOccurrence, val deliveredAt: Long)
    private fun key(occurrence: DoseOccurrence) = "pending:${occurrence.id}"
    private fun parse(value: String): Pending? = runCatching {
        val obj = JSONObject(value)
        Pending(
            DoseOccurrence(
                obj.getString("medicationId"),
                obj.getString("medicationName"),
                obj.getLong("scheduledTime")
            ),
            obj.getLong("deliveredAt")
        )
    }.getOrNull()

    private fun pending(occurrence: DoseOccurrence): Pending? = prefs.getString(key(occurrence), null)?.let(::parse)
    private fun pendingAll(): List<Pending> = prefs.all.filterKeys { it.startsWith("pending:") }
        .values.mapNotNull { (it as? String)?.let(::parse) }

    /** Enables or disables missed-dose tracking. */
    fun setTrackingEnabled(enabled: Boolean): Boolean = synchronized(prefs) {
        val editor = prefs.edit().putBoolean("trackingEnabled", enabled)
        val previous = if (!enabled) pendingAll() else emptyList()
        if (!enabled) prefs.all.keys.filter { it.startsWith("pending:") }.forEach { editor.remove(it) }
        val saved = editor.commit()
        if (saved) previous.forEach { cancelTimeout(it.occurrence) }
        saved
    }

    /** Checks if a dose occurrence was already delivered or responded to. */
    fun alreadyDelivered(occurrence: DoseOccurrence, slot: String): Boolean =
        prefs.getLong("lastDelivery:${occurrence.medicationId}:$slot", -1L) >= occurrence.scheduledTime || existing(occurrence) != null

    /** Registers notification delivery timestamp for a dose occurrence and sets up deadline timeout if tracking enabled. */
    fun registerDelivery(occurrence: DoseOccurrence, slot: String, deliveredAt: Long = System.currentTimeMillis()) = synchronized(prefs) {
        val editor = prefs.edit().putLong("lastDelivery:${occurrence.medicationId}:$slot", occurrence.scheduledTime)
        val shouldTrack = trackingEnabled() && existing(occurrence) == null && pending(occurrence) == null
        if (shouldTrack) editor.putString(
            key(occurrence), JSONObject().put("medicationId", occurrence.medicationId)
                .put("medicationName", occurrence.medicationName).put("scheduledTime", occurrence.scheduledTime)
                .put("deliveredAt", deliveredAt).toString()
        )
        if (editor.commit() && shouldTrack) scheduleTimeout(Pending(occurrence, deliveredAt))
    }

    /** Generates action [PendingIntent] for notification buttons ("Taken" / "Not Taken"). */
    fun actionIntent(occurrence: DoseOccurrence, taken: Boolean): PendingIntent =
        requireNotNull(
            PendingIntent.getBroadcast(
                app, 0, responseIntent(occurrence, if (taken) ACTION_TAKEN else ACTION_NOT_TAKEN),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )

    private fun responseIntent(occurrence: DoseOccurrence, kind: String): Intent = occurrence.putInto(
        Intent(app, DoseResponseReceiver::class.java).apply {
            action = kind
            data = Uri.Builder().scheme("medclock").authority("dose-response").appendPath(kind)
                .appendPath(occurrence.id).build()
        }
    )

    private fun scheduleTimeout(item: Pending) {
        val pi = requireNotNull(
            PendingIntent.getBroadcast(
                app, 0, responseIntent(item.occurrence, ACTION_TIMEOUT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        val trigger = item.deliveredAt + DoseDeadline.DELAY_MILLIS
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } else {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (error: SecurityException) {
            runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi) }
                .onFailure { Log.w("MedClock", "Could not schedule dose timeout", it) }
        }
    }

    private fun cancelTimeout(occurrence: DoseOccurrence) {
        PendingIntent.getBroadcast(
            app, 0, responseIntent(occurrence, ACTION_TIMEOUT),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { alarms.cancel(it); it.cancel() }
    }

    private fun finish(occurrence: DoseOccurrence) {
        prefs.edit().remove(key(occurrence)).commit()
        cancelTimeout(occurrence)
        notifications.cancel(occurrence.id, NOTIFICATION_ID_DOSE_REMINDER)
    }

    /**
     * Records the first valid notification response and clears the notification.
     * If a tracked deadline has expired, resolves Missed even if Android delayed the timeout.
     */
    fun respond(occurrence: DoseOccurrence, taken: Boolean, now: Long = System.currentTimeMillis()): Boolean = synchronized(prefs) {
        if (existing(occurrence) != null) { finish(occurrence); return@synchronized true }
        val item = pending(occurrence)
        if (!DoseDeadline.responseAllowed(null, item?.deliveredAt, now, trackingEnabled())) {
            return@synchronized checkTimeout(occurrence, now)
        }
        val saved = history.recordResponse(occurrence, taken, now).succeeded()
        if (saved) finish(occurrence)
        saved
    }

    /** Evaluates expiration of notification deadline timeout and records Missed status if overdue. */
    fun checkTimeout(occurrence: DoseOccurrence, now: Long = System.currentTimeMillis()): Boolean = synchronized(prefs) {
        val item = pending(occurrence) ?: return@synchronized false
        if (!trackingEnabled()) { prefs.edit().remove(key(occurrence)).commit(); cancelTimeout(occurrence); return@synchronized false }
        if (existing(occurrence) != null) { finish(occurrence); return@synchronized true }
        if (!DoseDeadline.isDue(item.deliveredAt, now, true)) { scheduleTimeout(item); return@synchronized false }
        val saved = history.recordMissed(occurrence, item.deliveredAt, true, now).succeeded()
        if (saved) finish(occurrence)
        saved
    }

    /** Reconciles all overdue pending tracked notifications upon app launch or timer check. */
    fun reconcileDue(now: Long = System.currentTimeMillis()) {
        pendingAll().filter { DoseDeadline.isDue(it.deliveredAt, now, trackingEnabled()) }
            .forEach { checkTimeout(it.occurrence, now) }
    }

    /** Restores scheduled alarm timeouts following device reboot. */
    fun restoreTimeouts() {
        reconcileDue()
        if (trackingEnabled()) pendingAll().forEach(::scheduleTimeout)
    }

    companion object {
        /** Broadcast action for dose Taken response. */
        const val ACTION_TAKEN = "com.example.medclock.DOSE_TAKEN"

        /** Broadcast action for dose Not Taken response. */
        const val ACTION_NOT_TAKEN = "com.example.medclock.DOSE_NOT_TAKEN"

        /** Broadcast action for dose 5-minute timeout evaluation. */
        const val ACTION_TIMEOUT = "com.example.medclock.DOSE_TIMEOUT"
    }
}

/** [BroadcastReceiver] handling notification button actions and 5-minute timeout alarms. */
class DoseResponseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val occurrence = DoseOccurrence.fromIntent(intent) ?: return
        val controller = DoseResponseController(context)
        when (intent.action) {
            DoseResponseController.ACTION_TAKEN -> controller.respond(occurrence, true)
            DoseResponseController.ACTION_NOT_TAKEN -> controller.respond(occurrence, false)
            DoseResponseController.ACTION_TIMEOUT -> controller.checkTimeout(occurrence)
        }
    }
}
