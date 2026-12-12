package com.example.medclock.appointments

import com.example.medclock.data.migratedPreferences
import com.example.medclock.data.cancelLegacyAppointmentAlarm
import com.example.medclock.data.appointmentNotificationChannelId
import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.medclock.MainActivity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val APPOINTMENT_REMINDER_ACTION =
    "com.example.medclock.appointments.APPOINTMENT_REMINDER"

private const val EXTRA_APPOINTMENT_ID =
    "appointment_id"

private const val EXTRA_REMINDER_TIME =
    "appointment_reminder_time"

private const val REGISTRY_KEY = "scheduled_appointment_ids"

/**
 * Calculate the reminder timestamp using the
 * appointment date, time, and chosen lead time.
 */
private fun appointmentReminderMillis(
    appointment: Appointment,
    minutesBefore: Int
): Long? {

    if (minutesBefore !in 0..MAX_APPOINTMENT_LEAD_MINUTES) {
        return null
    }

    return runCatching {

        val date = LocalDate.parse(appointment.date)
        val time = LocalTime.parse(appointment.time)

        LocalDateTime.of(date, time)
            .minusMinutes(minutesBefore.toLong())
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    }.getOrNull()
}

/**
 * Schedules, cancels, and restores appointment
 * reminder alarms independently of medication
 * reminders.
 */
class AppointmentReminderScheduler(
    context: Context
) : ReminderScheduler {

    private val appContext =
        context.applicationContext

    private val alarmManager =
        appContext.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

    private val appointmentStore =
        AppointmentStore(appContext)

    private val timingStore =
        AppointmentTimingStore(appContext)

    private val registry =
        migratedPreferences(appContext, "appointment_alarm_registry")

    /**
     * Schedule the reminder for one appointment.
     *
     * Uses the appointment's saved reminder lead time.
     * An existing alarm for the same appointment is
     * replaced by the newly scheduled alarm.
     */
    fun scheduleReminder(
        appointmentId: String
    ): AppointmentReminderResult {

        val appointment =
            appointmentStore.getAppointment(appointmentId)
                ?: return AppointmentReminderResult.APPOINTMENT_NOT_FOUND

        if (!isReminderEnabled(appointmentId)) {
            cancelReminder(appointmentId)
            return AppointmentReminderResult.REMINDER_DISABLED
        }

        val minutesBefore =
            timingStore.getLeadTime(appointmentId)

        val reminderTime = appointmentReminderMillis(
            appointment,
            minutesBefore
        ) ?: return AppointmentReminderResult.INVALID_APPOINTMENT_TIME

        if (reminderTime <= System.currentTimeMillis()) {
            cancelReminder(appointmentId)
            return AppointmentReminderResult.REMINDER_TIME_PASSED
        }

        val pendingIntent = createPendingIntent(
            appointmentId = appointmentId,
            reminderTime = reminderTime,
            create = true
        ) ?: return AppointmentReminderResult.SCHEDULING_FAILED

        val exactAllowed =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    alarmManager.canScheduleExactAlarms()

        val scheduled = runCatching {

            when {

                exactAllowed &&
                        Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.M -> {

                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        pendingIntent
                    )
                }

                exactAllowed -> {

                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        pendingIntent
                    )
                }

                Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.M -> {

                    // Fallback when exact-alarm permission
                    // is unavailable.
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        pendingIntent
                    )
                }

                else -> {

                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        pendingIntent
                    )
                }
            }

        }.isSuccess

        if (!scheduled) {
            return AppointmentReminderResult.SCHEDULING_FAILED
        }

        if (!rememberScheduledId(appointmentId)) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
            return AppointmentReminderResult.SCHEDULING_FAILED
        }

        return if (exactAllowed) {
            AppointmentReminderResult.SCHEDULED_EXACT
        } else {
            AppointmentReminderResult.SCHEDULED_INEXACT
        }
    }

    /** Replace the old alarm only after the shared record has been saved. */
    override fun refreshAppointmentReminder(appointmentId: String): AppointmentReminderResult {
        if (appointmentStore.getAppointment(appointmentId) == null) {
            return AppointmentReminderResult.APPOINTMENT_NOT_FOUND
        }
        return runCatching {
            if (!cancelReminder(appointmentId)) {
                AppointmentReminderResult.SCHEDULING_FAILED
            } else {
                (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .cancel(appointmentId, 178)
                scheduleReminder(appointmentId)
            }
        }.getOrDefault(AppointmentReminderResult.SCHEDULING_FAILED)
    }

    // The registry tracks only active alarms, not historical deliveries.
    fun isReminderScheduled(appointmentId: String): Boolean =
        registry.getStringSet(REGISTRY_KEY, emptySet())
            ?.contains(appointmentId) == true

    fun isReminderEnabled(appointmentId: String): Boolean =
        registry.getBoolean("enabled:$appointmentId", true)

    fun setReminderEnabled(appointmentId: String, enabled: Boolean): Boolean {
        if (appointmentStore.getAppointment(appointmentId) == null) return false
        if (!registry.edit().putBoolean("enabled:$appointmentId", enabled).commit()) return false
        if (enabled) return true
        // Save Off first: an alarm already queued for delivery must also see it.
        val cancelled = runCatching { cancelReminder(appointmentId) }.getOrDefault(false)
        val dismissed = runCatching {
            (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .cancel(appointmentId, 178)
        }.isSuccess
        return cancelled && dismissed
    }

    /**
     * Cancel a reminder for one appointment.
     */
    fun cancelReminder(
        appointmentId: String
    ): Boolean {

        if (appointmentId.isBlank()) {
            return false
        }

        cancelLegacyAppointmentAlarm(appContext, appointmentId)
        val pendingIntent = createPendingIntent(
            appointmentId = appointmentId,
            reminderTime = 0L,
            create = false
        )

        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        return forgetScheduledId(appointmentId)
    }

    /**
     * Recreate saved appointment alarms following
     * a restart or application update.
     */
    fun restoreReminders() {

        val appointmentIds =
            registry.getStringSet(
                REGISTRY_KEY,
                emptySet()
            )?.toSet() ?: emptySet()

        appointmentIds.forEach { appointmentId ->
            cancelLegacyAppointmentAlarm(appContext, appointmentId)

            val result = scheduleReminder(appointmentId)

            when (result) {

                AppointmentReminderResult.APPOINTMENT_NOT_FOUND,
                AppointmentReminderResult.INVALID_APPOINTMENT_TIME,
                AppointmentReminderResult.REMINDER_DISABLED,
                AppointmentReminderResult.REMINDER_TIME_PASSED -> {
                    cancelReminder(appointmentId)
                }

                else -> Unit
            }
        }
    }

    private fun createPendingIntent(
        appointmentId: String,
        reminderTime: Long,
        create: Boolean
    ): PendingIntent? {

        val intent = Intent(
            appContext,
            AppointmentReminderReceiver::class.java
        ).apply {

            action = APPOINTMENT_REMINDER_ACTION

            data = Uri.Builder()
                .scheme("medclock-appointment")
                .authority("appointment")
                .appendPath(appointmentId)
                .build()

            putExtra(
                EXTRA_APPOINTMENT_ID,
                appointmentId
            )

            putExtra(
                EXTRA_REMINDER_TIME,
                reminderTime
            )
        }

        val mutabilityFlag =
            if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.M
            ) {
                PendingIntent.FLAG_IMMUTABLE
            } else {
                0
            }

        val operationFlag =
            if (create) {
                PendingIntent.FLAG_UPDATE_CURRENT
            } else {
                PendingIntent.FLAG_NO_CREATE
            }

        return PendingIntent.getBroadcast(
            appContext,
            0,
            intent,
            operationFlag or mutabilityFlag
        )
    }

    private fun rememberScheduledId(
        appointmentId: String
    ): Boolean {

        val saved = registry.getStringSet(
            REGISTRY_KEY,
            emptySet()
        )?.toMutableSet() ?: mutableSetOf()

        saved.add(appointmentId)

        return registry.edit()
            .putStringSet(REGISTRY_KEY, saved)
            .commit()
    }

    private fun forgetScheduledId(
        appointmentId: String
    ): Boolean {

        val saved = registry.getStringSet(
            REGISTRY_KEY,
            emptySet()
        )?.toMutableSet() ?: mutableSetOf()

        saved.remove(appointmentId)

        return registry.edit()
            .putStringSet(REGISTRY_KEY, saved)
            .commit()
    }
}

/**
 * Receives an appointment alarm and shows
 * the appointment notification.
 */
class AppointmentReminderReceiver :
    BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        if (intent.action != APPOINTMENT_REMINDER_ACTION) {
            return
        }

        val appointmentId =
            intent.getStringExtra(EXTRA_APPOINTMENT_ID)
                ?: return

        val originalReminderTime =
            intent.getLongExtra(EXTRA_REMINDER_TIME, -1L)

        val appointment =
            AppointmentStore(context)
                .getAppointment(appointmentId)
                ?: return

        val minutesBefore =
            AppointmentTimingStore(context)
                .getLeadTime(appointmentId)

        val expectedReminderTime =
            appointmentReminderMillis(
                appointment,
                minutesBefore
            ) ?: return

        // Ignore old alarms if appointment information
        // or reminder timing has changed.
        if (originalReminderTime != expectedReminderTime) {
            return
        }

        // Ignore cancelled or duplicate broadcasts. Consume the registry entry once.
        val scheduler = AppointmentReminderScheduler(context)
        if (!scheduler.isReminderEnabled(appointmentId)) {
            scheduler.cancelReminder(appointmentId)
            return
        }
        if (!scheduler.isReminderScheduled(appointmentId)) return
        if (!scheduler.cancelReminder(appointmentId)) return

        // Android 13+ requires notification permission.
        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notificationManager =
            context.getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as NotificationManager

        val channelId = appointmentNotificationChannelId(context)
        if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            val channel = NotificationChannel(
                channelId,
                "Appointment Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )

            notificationManager.createNotificationChannel(
                channel
            )
        }

        val openAppIntent = Intent(
            context,
            MainActivity::class.java
        ).apply {

            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val openAppPendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                        PendingIntent.FLAG_IMMUTABLE
            )

        val notificationBuilder =
            if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.O
            ) {

                Notification.Builder(
                    context,
                    channelId
                )

            } else {

                Notification.Builder(context)
            }

        val notification =
            notificationBuilder
                .setSmallIcon(
                    android.R.drawable.ic_dialog_info
                )
                .setContentTitle(
                    "Appointment Reminder"
                )
                .setContentText(
                    "${appointment.doctor.ifBlank { appointment.title }} on " +
                            "${appointment.date} at " +
                            appointment.time
                )
                .setContentIntent(openAppPendingIntent)
                .setAutoCancel(true)
                .setVisibility(
                    Notification.VISIBILITY_PRIVATE
                )
                .build()

        notificationManager.notify(
            appointmentId,
            178,
            notification
        )
    }
}

/**
 * Restores appointment alarms after a restart,
 * app update, or relevant scheduling change.
 */
class AppointmentReminderBootReceiver :
    BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        val supportedAction = when (intent.action) {

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                true

            else -> false
        }

        if (supportedAction) {

            AppointmentReminderScheduler(context)
                .restoreReminders()
        }
    }
}
