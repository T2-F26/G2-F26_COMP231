package com.example.medclock.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build

/** Legacy on-device identifiers are retained only here for upgrade compatibility. */
private val legacyPreferences = mapOf(
    "appointment_records" to "hashi_appointment_records",
    "appointment_reminder_timing" to "hashi_appointment_reminder_timing",
    "appointment_alarm_registry" to "hashi_appointment_alarm_registry",
    "appointment_index" to "hashi_appointment_index",
    "medication_reminder_plans" to "hashi_reminder_plans",
    "upcoming_appointment_records" to "tonmoy_appointment_records"
)
private const val MIGRATION_DONE = "__legacy_storage_migrated_v1"

/** Copy existing values once; never overwrite newer values or erase the old store. */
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
    // Leave the original data intact if the migration cannot be committed.
    return if (editor.putBoolean(MIGRATION_DONE, true).commit()) target else source
}

/** Remove pending alarms targeting the old receiver before restoring them. */
internal fun cancelLegacyAppointmentAlarm(context: Context, appointmentId: String) {
    val app = context.applicationContext
    val oldIntent = Intent().apply {
        setClassName(app.packageName, "com.example.medclock.hashi.HashiAppointmentReminderReceiver")
        action = "com.example.medclock.hashi.APPOINTMENT_REMINDER"
        data = Uri.Builder().scheme("medclock-hashi").authority("appointment")
            .appendPath(appointmentId).build()
    }
    val pending = PendingIntent.getBroadcast(app, 0, oldIntent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
    (app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    pending.cancel()
}

/** Keep an existing channel's user settings; fresh installs use the neutral ID. */
internal fun appointmentNotificationChannelId(context: Context): String {
    val oldChannel = "hashi_appointment_reminders"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(oldChannel) != null) return oldChannel
    }
    return "appointment_reminders"
}
