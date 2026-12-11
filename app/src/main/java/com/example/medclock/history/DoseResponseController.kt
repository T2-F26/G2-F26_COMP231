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
import com.example.medclock.iteration2.LocalDoseHistoryStore
import com.example.medclock.iteration2.DoseHistoryUpdate
import org.json.JSONArray
import org.json.JSONObject

// One occurrence = one medication ID and scheduled dose instant, independent of alert time.
data class DoseOccurrence(val medicationId: String, val medicationName: String, val scheduledTime: Long) {
    val id: String get() = "$medicationId:$scheduledTime"
    fun putInto(intent: Intent): Intent = intent.putExtra("medicationId", medicationId)
        .putExtra("medicationName", medicationName).putExtra("scheduledTime", scheduledTime)

    companion object {
        fun fromIntent(intent: Intent): DoseOccurrence? {
            val id = intent.getStringExtra("medicationId") ?: return null
            val name = intent.getStringExtra("medicationName") ?: return null
            val time = intent.getLongExtra("scheduledTime", -1L)
            return if (id.isBlank() || name.isBlank() || time < 0L) null else DoseOccurrence(id, name, time)
        }
    }
}

data class DoseHistoryRecord(val id: String, val medicationId: String, val name: String,
    val scheduledTime: Long, val status: String, val responseTime: Long?)

class DoseResponseController(context: Context, preferenceName: String = "medclock_dose_history") {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
    private val history = LocalDoseHistoryStore(prefs)
    private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))

    fun trackingEnabled(): Boolean = prefs.getBoolean("trackingEnabled", false)

    fun records(): List<DoseHistoryRecord> = runCatching {
        val array = JSONArray(history.loadJson())
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("doseId")
            val name = obj.optString("medicationName")
            val status = obj.optString("status")
            val scheduled = obj.optLong("scheduledTime", -1L)
            if (id.isBlank() || name.isBlank() || scheduled < 0L || status !in listOf("Taken", "Not Taken", "Missed")) return@mapNotNull null
            DoseHistoryRecord(id, obj.optString("medicationId"), name, scheduled, status,
                if (obj.isNull("responseTime")) null else obj.optLong("responseTime", -1L).takeIf { it >= 0L })
        }.sortedByDescending { it.scheduledTime }
    }.getOrDefault(emptyList())

    private fun existing(occurrence: DoseOccurrence): DoseHistoryRecord? = records().firstOrNull {
        it.id == occurrence.id || (it.medicationId == occurrence.medicationId && it.scheduledTime == occurrence.scheduledTime)
    }

    private data class Pending(val occurrence: DoseOccurrence, val deliveredAt: Long)
    private fun key(occurrence: DoseOccurrence) = "pending:${occurrence.id}"
    private fun parse(value: String): Pending? = runCatching {
        val obj = JSONObject(value)
        Pending(DoseOccurrence(obj.getString("medicationId"), obj.getString("medicationName"),
            obj.getLong("scheduledTime")), obj.getLong("deliveredAt"))
    }.getOrNull()
    private fun pending(occurrence: DoseOccurrence): Pending? = prefs.getString(key(occurrence), null)?.let(::parse)
    private fun pendingAll(): List<Pending> = prefs.all.filterKeys { it.startsWith("pending:") }
        .values.mapNotNull { (it as? String)?.let(::parse) }

    fun setTrackingEnabled(enabled: Boolean): Boolean = synchronized(prefs) {
        val editor = prefs.edit().putBoolean("trackingEnabled", enabled)
        val previous = if (!enabled) pendingAll() else emptyList()
        if (!enabled) prefs.all.keys.filter { it.startsWith("pending:") }.forEach { editor.remove(it) }
        val saved = editor.commit()
        if (saved) previous.forEach { cancelTimeout(it.occurrence) }
        saved
    }

    // Prevent duplicate delivery of the same occurrence; retain only the latest per schedule slot.
    fun alreadyDelivered(occurrence: DoseOccurrence, slot: String): Boolean =
        prefs.getLong("lastDelivery:${occurrence.medicationId}:$slot", -1L) >= occurrence.scheduledTime || existing(occurrence) != null

    fun registerDelivery(occurrence: DoseOccurrence, slot: String, deliveredAt: Long = System.currentTimeMillis()) = synchronized(prefs) {
        val editor = prefs.edit().putLong("lastDelivery:${occurrence.medicationId}:$slot", occurrence.scheduledTime)
        val shouldTrack = trackingEnabled() && existing(occurrence) == null && pending(occurrence) == null
        if (shouldTrack) editor.putString(key(occurrence), JSONObject().put("medicationId", occurrence.medicationId)
            .put("medicationName", occurrence.medicationName).put("scheduledTime", occurrence.scheduledTime)
            .put("deliveredAt", deliveredAt).toString())
        if (editor.commit() && shouldTrack) scheduleTimeout(Pending(occurrence, deliveredAt))
    }

    fun actionIntent(occurrence: DoseOccurrence, taken: Boolean): PendingIntent =
        requireNotNull(PendingIntent.getBroadcast(app, 0, responseIntent(occurrence, if (taken) ACTION_TAKEN else ACTION_NOT_TAKEN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

    private fun responseIntent(occurrence: DoseOccurrence, kind: String): Intent = occurrence.putInto(
        Intent(app, DoseResponseReceiver::class.java).apply {
            action = kind
            data = Uri.Builder().scheme("medclock").authority("dose-response").appendPath(kind)
                .appendPath(occurrence.id).build()
        })

    private fun scheduleTimeout(item: Pending) {
        val pi = requireNotNull(PendingIntent.getBroadcast(app, 0, responseIntent(item.occurrence, ACTION_TIMEOUT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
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
        PendingIntent.getBroadcast(app, 0, responseIntent(occurrence, ACTION_TIMEOUT),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { alarms.cancel(it); it.cancel() }
    }

    private fun finish(occurrence: DoseOccurrence) {
        prefs.edit().remove(key(occurrence)).commit()
        cancelTimeout(occurrence)
        notifications.cancel(occurrence.id, 1)
    }

    // The first valid response wins. If a tracked deadline passed, resolve Missed even if Android delayed the alarm.
    fun respond(occurrence: DoseOccurrence, taken: Boolean, now: Long = System.currentTimeMillis()): Boolean = synchronized(prefs) {
        if (existing(occurrence) != null) { finish(occurrence); return@synchronized true }
        val item = pending(occurrence)
        if (!DoseDeadline.responseAllowed(null, item?.deliveredAt, now, trackingEnabled())) {
            return@synchronized checkTimeout(occurrence, now)
        }
        val saved = if (taken) history.recordTaken(occurrence.id, occurrence.medicationId, occurrence.medicationName, occurrence.scheduledTime, now)
        else history.recordNotTaken(occurrence.id, occurrence.medicationId, occurrence.medicationName, occurrence.scheduledTime, now)
        if (saved) finish(occurrence)
        saved
    }

    fun checkTimeout(occurrence: DoseOccurrence, now: Long = System.currentTimeMillis()): Boolean = synchronized(prefs) {
        val item = pending(occurrence) ?: return@synchronized false
        if (!trackingEnabled()) { prefs.edit().remove(key(occurrence)).commit(); cancelTimeout(occurrence); return@synchronized false }
        if (existing(occurrence) != null) { finish(occurrence); return@synchronized true }
        if (!DoseDeadline.isDue(item.deliveredAt, now, true)) { scheduleTimeout(item); return@synchronized false }
        val saved = history.recordMissed(occurrence.id, occurrence.medicationId, occurrence.medicationName,
            occurrence.scheduledTime, item.deliveredAt, true, now)
        if (saved) finish(occurrence)
        saved
    }

    fun reconcileDue(now: Long = System.currentTimeMillis()) {
        pendingAll().filter { DoseDeadline.isDue(it.deliveredAt, now, trackingEnabled()) }
            .forEach { checkTimeout(it.occurrence, now) }
    }

    fun restoreTimeouts() {
        reconcileDue()
        if (trackingEnabled()) pendingAll().forEach(::scheduleTimeout)
    }

    companion object {
        const val ACTION_TAKEN = "com.example.medclock.DOSE_TAKEN"
        const val ACTION_NOT_TAKEN = "com.example.medclock.DOSE_NOT_TAKEN"
        const val ACTION_TIMEOUT = "com.example.medclock.DOSE_TIMEOUT"
    }
}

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
