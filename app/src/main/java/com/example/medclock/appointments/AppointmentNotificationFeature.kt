package com.example.medclock.appointments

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
import com.example.medclock.data.appointmentNotificationChannelId
import com.example.medclock.data.cancelLegacyAppointmentAlarm
import com.example.medclock.data.migratedPreferences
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

/** Notification ID used for active appointment reminder notifications. */
private const val NOTIFICATION_ID_APPOINTMENT = 178

/**
 * ============================================================================
 * ALGORITHM: Appointment Reminder Calculation Algorithm
 * ============================================================================
 * Calculates the exact epoch millisecond timestamp at which an appointment
 * reminder notification must be delivered.
 *
 * Calculation Steps:
 * 1. Validates that [minutesBefore] lead time is within [0, MAX_APPOINTMENT_LEAD_MINUTES] (7 days).
 * 2. Parses appointment ISO date string (`YYYY-MM-DD`) and 24-hour time string (`HH:mm`).
 * 3. Combines date and time into a [LocalDateTime] instance representing the visit time.
 * 4. Subtracts [minutesBefore] lead minutes from the visit time.
 * 5. Converts the resulting calculated reminder [LocalDateTime] to system default [ZoneId]
 *    and extracts epoch milliseconds.
 *
 * Edge cases & boundary conditions:
 * - Returns `null` if [minutesBefore] is out of range or parsing date/time fails.
 * - System timezone shifts are automatically accounted for via [ZoneId.systemDefault].
 * ============================================================================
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
 * Manages scheduling, cancellation, and restoration of appointment reminder alarms
 * using Android's [AlarmManager]. Operates independently of medication reminders.
 *
 * @param context Context used to access system services and persistence stores.
 */
class AppointmentReminderScheduler(context: Context) : ReminderScheduler {

    private val appContext = context.applicationContext

    private val alarmManager = appContext.getSystemService(
        Context.ALARM_SERVICE
    ) as AlarmManager

    private val appointmentStore = AppointmentStore(appContext)

    private val timingStore = AppointmentTimingStore(appContext)

    private val registry = migratedPreferences(appContext, "appointment_alarm_registry")

    /**
     * Schedules an exact or inexact alarm for an appointment reminder based on saved lead time.
     *
     * @param appointmentId Unique identifier of the appointment.
     * @return [AppointmentReminderResult] indicating success type or failure reason.
     */
    fun scheduleReminder(appointmentId: String): AppointmentReminderResult {
        val appointment = appointmentStore.getAppointment(appointmentId)
            ?: return AppointmentReminderResult.APPOINTMENT_NOT_FOUND

        if (!isReminderEnabled(appointmentId)) {
            cancelReminder(appointmentId)
            return AppointmentReminderResult.REMINDER_DISABLED
        }

        val minutesBefore = timingStore.getLeadTime(appointmentId)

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

        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()

        val scheduled = runCatching {
            when {
                exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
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

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    // Fall back to inexact delivery when exact alarms are not permitted.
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

    /**
     * Refreshes the appointment reminder alarm after record modifications.
     *
     * @param appointmentId Unique identifier of the appointment.
     * @return [AppointmentReminderResult] outcome of the refresh operation.
     */
    override fun refreshAppointmentReminder(appointmentId: String): AppointmentReminderResult {
        if (appointmentStore.getAppointment(appointmentId) == null) {
            return AppointmentReminderResult.APPOINTMENT_NOT_FOUND
        }
        return runCatching {
            if (!cancelReminder(appointmentId)) {
                AppointmentReminderResult.SCHEDULING_FAILED
            } else {
                (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .cancel(appointmentId, NOTIFICATION_ID_APPOINTMENT)
                scheduleReminder(appointmentId)
            }
        }.getOrDefault(AppointmentReminderResult.SCHEDULING_FAILED)
    }

    /**
     * Checks if a reminder alarm is currently registered as active for an appointment.
     *
     * @param appointmentId Target appointment identifier.
     * @return `true` if scheduled; `false` otherwise.
     */
    fun isReminderScheduled(appointmentId: String): Boolean =
        registry.getStringSet(REGISTRY_KEY, emptySet())?.contains(appointmentId) == true

    /**
     * Checks if reminders are enabled for a specific appointment.
     *
     * @param appointmentId Target appointment identifier.
     * @return `true` if enabled; `false` otherwise.
     */
    fun isReminderEnabled(appointmentId: String): Boolean =
        registry.getBoolean("enabled:$appointmentId", true)

    /**
     * Enables or disables reminder alarms for an appointment.
     *
     * @param appointmentId Target appointment identifier.
     * @param enabled Desired reminder state.
     * @return `true` if state updated successfully; `false` otherwise.
     */
    fun setReminderEnabled(appointmentId: String, enabled: Boolean): Boolean {
        if (appointmentStore.getAppointment(appointmentId) == null) return false
        if (!registry.edit().putBoolean("enabled:$appointmentId", enabled).commit()) return false
        if (enabled) return true
        // Save Off first so even an already queued broadcast observes the disabled state.
        val cancelled = runCatching { cancelReminder(appointmentId) }.getOrDefault(false)
        val dismissed = runCatching {
            (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .cancel(appointmentId, NOTIFICATION_ID_APPOINTMENT)
        }.isSuccess
        return cancelled && dismissed
    }

    /**
     * Cancels any pending alarm for the specified appointment and removes it from the alarm registry.
     *
     * @param appointmentId Target appointment identifier.
     * @return `true` if cancellation completed; `false` if ID was blank.
     */
    fun cancelReminder(appointmentId: String): Boolean {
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

    /** Re-creates all saved appointment alarms following a device reboot or application update. */
    fun restoreReminders() {
        val appointmentIds = registry.getStringSet(REGISTRY_KEY, emptySet())?.toSet() ?: emptySet()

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

            putExtra(EXTRA_APPOINTMENT_ID, appointmentId)
            putExtra(EXTRA_REMINDER_TIME, reminderTime)
        }

        val mutabilityFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE
        } else {
            0
        }

        val operationFlag = if (create) {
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

    private fun rememberScheduledId(appointmentId: String): Boolean {
        val saved = registry.getStringSet(REGISTRY_KEY, emptySet())?.toMutableSet() ?: mutableSetOf()
        saved.add(appointmentId)
        return registry.edit().putStringSet(REGISTRY_KEY, saved).commit()
    }

    private fun forgetScheduledId(appointmentId: String): Boolean {
        val saved = registry.getStringSet(REGISTRY_KEY, emptySet())?.toMutableSet() ?: mutableSetOf()
        saved.remove(appointmentId)
        return registry.edit().putStringSet(REGISTRY_KEY, saved).commit()
    }
}

/**
 * [BroadcastReceiver] triggered when an appointment reminder alarm fires.
 * Validates appointment details and posts a system notification.
 */
class AppointmentReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != APPOINTMENT_REMINDER_ACTION) {
            return
        }

        val appointmentId = intent.getStringExtra(EXTRA_APPOINTMENT_ID) ?: return
        val originalReminderTime = intent.getLongExtra(EXTRA_REMINDER_TIME, -1L)
        val appointment = AppointmentStore(context).getAppointment(appointmentId) ?: return
        val minutesBefore = AppointmentTimingStore(context).getLeadTime(appointmentId)

        val expectedReminderTime = appointmentReminderMillis(
            appointment,
            minutesBefore
        ) ?: return

        // Ignore obsolete alarms if appointment information or lead time changed.
        if (originalReminderTime != expectedReminderTime) {
            return
        }

        // Ignore cancelled or duplicate broadcasts; consume the registry entry once.
        val scheduler = AppointmentReminderScheduler(context)
        if (!scheduler.isReminderEnabled(appointmentId)) {
            scheduler.cancelReminder(appointmentId)
            return
        }
        if (!scheduler.isReminderScheduled(appointmentId)) return
        if (!scheduler.cancelReminder(appointmentId)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notificationManager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        val channelId = appointmentNotificationChannelId(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Appointment Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channelId)
        } else {
            Notification.Builder(context)
        }

        val notification = notificationBuilder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Appointment Reminder")
            .setContentText(
                "${appointment.doctor.ifBlank { appointment.title }} on " +
                        "${appointment.date} at " +
                        appointment.time
            )
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()

        notificationManager.notify(appointmentId, NOTIFICATION_ID_APPOINTMENT, notification)
    }
}

/**
 * [BroadcastReceiver] triggered on device startup, package updates, or time changes.
 * Restores all scheduled appointment alarms.
 */
class AppointmentReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val supportedAction = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> true
            else -> false
        }

        if (supportedAction) {
            AppointmentReminderScheduler(context).restoreReminders()
        }
    }
}
