package com.example.medclock.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build

/** Legacy on-device preference store name mappings retained for upgrade migration compatibility. */
private val legacyPreferences = mapOf(
    "appointment_records" to "hashi_appointment_records",
    "appointment_reminder_timing" to "hashi_appointment_reminder_timing",
    "appointment_alarm_registry" to "hashi_appointment_alarm_registry",
    "appointment_index" to "hashi_appointment_index",
    "medication_reminder_plans" to "hashi_reminder_plans",
    "upcoming_appointment_records" to "tonmoy_appointment_records"
)

private const val MIGRATION_DONE = "__legacy_storage_migrated_v1"

/**
 * Returns a [SharedPreferences] instance, performing a one-time migration of legacy data
 * into the new store name if legacy data is present. Existing target values are preserved.
 * The legacy store remains intact, and is used if the migration cannot be committed.
 *
 * @param context Application context.
 * @param name Target shared preference file name.
 * @return Migrated [SharedPreferences] store instance.
 */
@Synchronized
internal fun migratedPreferences(context: Context, name: String): SharedPreferences {
    val app = context.applicationContext
    val target = app.getSharedPreferences(name, Context.MODE_PRIVATE)
    val oldName = legacyPreferences[name] ?: return target
    if (target.getBoolean(MIGRATION_DONE, false)) return target
    val source = app.getSharedPreferences(oldName, Context.MODE_PRIVATE)
    val editor = target.edit()
    for ((key, value) in source.all) {
        if (target.contains(key)) continue
        when (value) {
            is String -> editor.putString(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
        }
    }
    return if (editor.putBoolean(MIGRATION_DONE, true).commit()) target else source
}

/**
 * Cancels pending legacy alarms targeting old receiver implementations prior to re-arm.
 *
 * @param context Application context.
 * @param appointmentId Target appointment identifier.
 */
internal fun cancelLegacyAppointmentAlarm(context: Context, appointmentId: String) {
    val app = context.applicationContext
    val oldIntent = Intent().apply {
        setClassName(app.packageName, "com.example.medclock.hashi.HashiAppointmentReminderReceiver")
        action = "com.example.medclock.hashi.APPOINTMENT_REMINDER"
        data = Uri.Builder().scheme("medclock-hashi").authority("appointment")
            .appendPath(appointmentId).build()
    }
    val pending = PendingIntent.getBroadcast(
        app, 0, oldIntent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    ) ?: return
    (app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    pending.cancel()
}

/**
 * Returns the notification channel ID to use, maintaining compatibility with existing legacy channels.
 *
 * @param context Application context.
 * @return Channel ID string.
 */
internal fun appointmentNotificationChannelId(context: Context): String {
    val oldChannel = "hashi_appointment_reminders"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(oldChannel) != null) return oldChannel
    }
    return "appointment_reminders"
}
