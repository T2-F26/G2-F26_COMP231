package com.example.medclock.hashi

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

private const val HASHI_REMINDER_ACTION =
    "com.example.medclock.hashi.APPOINTMENT_REMINDER"

private const val HASHI_CHANNEL_ID =
    "hashi_appointment_reminders"

private const val EXTRA_APPOINTMENT_ID =
    "hashi_appointment_id"

private const val EXTRA_REMINDER_TIME =
    "hashi_reminder_time"

private const val REGISTRY_KEY = "scheduled_appointment_ids"

/**
 * Results returned when attempting to schedule
 * an appointment reminder.
 */
enum class HashiReminderResult {
    SCHEDULED_EXACT,
    SCHEDULED_INEXACT,
    APPOINTMENT_NOT_FOUND,
    INVALID_APPOINTMENT_TIME,
    REMINDER_TIME_PASSED,
    SCHEDULING_FAILED
}

/**
 * Calculate the reminder timestamp using the
 * appointment date, time, and chosen lead time.
 */
private fun appointmentReminderMillis(
    appointment: HashiAppointment,
    minutesBefore: Int
): Long? {

    if (minutesBefore !in 1..10080) {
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
class HashiAppointmentReminderScheduler(
    context: Context
) {

    private val appContext =
        context.applicationContext

    private val alarmManager =
        appContext.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

    private val appointmentStore =
        HashiAppointmentStore(appContext)

    private val timingStore =
        HashiAppointmentTimingStore(appContext)

    private val registry =
        appContext.getSharedPreferences(
            "hashi_appointment_alarm_registry",
            Context.MODE_PRIVATE
        )

    /**
     * Schedule the reminder for one appointment.
     *
     * Uses the appointment's saved reminder lead time.
     * An existing alarm for the same appointment is
     * replaced by the newly scheduled alarm.
     */
    fun scheduleReminder(
        appointmentId: String
    ): HashiReminderResult {

        val appointment =
            appointmentStore.getAppointment(appointmentId)
                ?: return HashiReminderResult.APPOINTMENT_NOT_FOUND

        val minutesBefore =
            timingStore.getLeadTime(appointmentId)

        val reminderTime = appointmentReminderMillis(
            appointment,
            minutesBefore
        ) ?: return HashiReminderResult.INVALID_APPOINTMENT_TIME

        if (reminderTime <= System.currentTimeMillis()) {
            cancelReminder(appointmentId)
            return HashiReminderResult.REMINDER_TIME_PASSED
        }

        val pendingIntent = createPendingIntent(
            appointmentId = appointmentId,
            reminderTime = reminderTime,
            create = true
        ) ?: return HashiReminderResult.SCHEDULING_FAILED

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
            return HashiReminderResult.SCHEDULING_FAILED
        }

        if (!rememberScheduledId(appointmentId)) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
            return HashiReminderResult.SCHEDULING_FAILED
        }

        return if (exactAllowed) {
            HashiReminderResult.SCHEDULED_EXACT
        } else {
            HashiReminderResult.SCHEDULED_INEXACT
        }
    }

    // The registry tracks only active alarms, not historical deliveries.
    fun isReminderScheduled(appointmentId: String): Boolean =
        registry.getStringSet(REGISTRY_KEY, emptySet())
            ?.contains(appointmentId) == true

    /**
     * Cancel a reminder for one appointment.
     */
    fun cancelReminder(
        appointmentId: String
    ): Boolean {

        if (appointmentId.isBlank()) {
            return false
        }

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

            val result = scheduleReminder(appointmentId)

            when (result) {

                HashiReminderResult.APPOINTMENT_NOT_FOUND,
                HashiReminderResult.INVALID_APPOINTMENT_TIME,
                HashiReminderResult.REMINDER_TIME_PASSED -> {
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
            HashiAppointmentReminderReceiver::class.java
        ).apply {

            action = HASHI_REMINDER_ACTION

            data = Uri.Builder()
                .scheme("medclock-hashi")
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
class HashiAppointmentReminderReceiver :
    BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        if (intent.action != HASHI_REMINDER_ACTION) {
            return
        }

        val appointmentId =
            intent.getStringExtra(EXTRA_APPOINTMENT_ID)
                ?: return

        val originalReminderTime =
            intent.getLongExtra(EXTRA_REMINDER_TIME, -1L)

        val appointment =
            HashiAppointmentStore(context)
                .getAppointment(appointmentId)
                ?: return

        val minutesBefore =
            HashiAppointmentTimingStore(context)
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
        val scheduler = HashiAppointmentReminderScheduler(context)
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

        if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            val channel = NotificationChannel(
                HASHI_CHANNEL_ID,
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
                    HASHI_CHANNEL_ID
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
class HashiAppointmentReminderBootReceiver :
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

            HashiAppointmentReminderScheduler(context)
                .restoreReminders()
        }
    }
}
