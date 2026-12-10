package com.example.medclock.iteration2

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class LocalMedicationSupplyScheduleSource(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("medclock_demo_medications", Context.MODE_PRIVATE)
    )

    fun load(medicationId: String): MedicationSupplySchedule? {
        return MedicationSupplySchedule.read(preferences.getString("medications", "[]"), medicationId)
    }
}

class LocalAppointmentScheduleStore(private val preferences: SharedPreferences) {
    fun save(appointmentId: String, date: String, time: String): Boolean {
        return synchronized(preferences) {
            val updated = AppointmentScheduleUpdate.updatedJson(
                preferences.getString("appointments", "[]"), appointmentId, date, time
            ) ?: return@synchronized false
            preferences.edit().putString("appointments", updated).commit()
        }
    }
}

class LowSupplyNotifier(context: Context) {
    private val context = context.applicationContext

    fun show(medicationId: String, medicationName: String, estimatedDays: Int?): Boolean {
        if (medicationId.isBlank()) return false
        val message = LowSupplyMessage.create(medicationName, estimatedDays) ?: return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) return false

        val manager = context.getSystemService(NotificationManager::class.java)
        val notifications = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Low medication supply", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (!notifications.areNotificationsEnabled()
            || manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return false
        launchIntent.putExtra("medication_id", medicationId)
        launchIntent.data = Uri.Builder().scheme("medclock").authority("low-supply")
            .appendPath(medicationId).build()
        val tap = PendingIntent.getActivity(
            context, 0, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        return try {
            notifications.notify("low-supply:$medicationId", 1, notification)
            true
        } catch (error: SecurityException) {
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "medclock_low_supply"
    }
}
