package com.example.medclock.reminders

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
import androidx.compose.ui.graphics.toArgb
import com.example.medclock.MainActivity
import com.example.medclock.R
import com.example.medclock.data.MedicationReminderStatusStore
import com.example.medclock.data.MedicationStore
import com.example.medclock.data.SavedMedication
import com.example.medclock.history.DoseOccurrence
import com.example.medclock.history.DoseResponseController
import com.example.medclock.schedule.nextScheduledAlarm
import com.example.medclock.supply.formatSupplyQuantity
import com.example.medclock.ui.theme.MedTeal
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

private const val REMINDER_ACTION = "com.example.medclock.DOSE_REMINDER"
private const val CHANNEL_ID = "medclock_dose_reminders"

private const val EXTRA_MEDICATION_ID = "medication_id"
private const val EXTRA_DOSE_TIME = "dose_time"
private const val EXTRA_REMINDER_TIME = "reminder_time"
private const val EXTRA_SCHEDULED_DOSE_MILLIS = "scheduled_dose_millis"

/** Primary notification ID for medication dose reminders. */
private const val NOTIFICATION_ID_DOSE_REMINDER = 1

/**
 * Schedules, cancels, and restores daily medication reminder alarms using [AlarmManager].
 *
 * @param context Context used for accessing system services and storage.
 */
class MedicationReminderScheduler(context: Context) {

    private val appContext = context.applicationContext

    private val alarmManager = appContext.getSystemService(
        Context.ALARM_SERVICE
    ) as AlarmManager

    private val medicationStore = MedicationStore(appContext)
    private val statusStore = MedicationReminderStatusStore(appContext)

    /**
     * Schedules all daily dose times for a medication.
     *
     * @param medication Target [SavedMedication] record.
     * @return `true` if all alarms scheduled successfully; `false` otherwise.
     */
    fun scheduleMedication(medication: SavedMedication): Boolean {
        cancelMedication(medication)

        val enabled = statusStore.getReminderEnabled(medication.id) ?: true
        if (!enabled) {
            return true
        }

        return medication.doseTimes.distinct().map { time ->
            scheduleSingleDose(medication.id, time)
        }.all { it }
    }

    /**
     * Cancels all scheduled reminder alarms for a medication.
     *
     * @param medication Target [SavedMedication] record.
     */
    fun cancelMedication(medication: SavedMedication) {
        medication.doseTimes.distinct().forEach { time ->
            val pendingIntent = reminderPendingIntent(
                medicationId = medication.id,
                doseTime = time,
                create = false
            )

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    /**
     * Re-arms reminder alarms after medication schedule modifications.
     *
     * @param oldMedication Pre-update medication state.
     * @param updatedMedication Post-update medication state.
     * @return `true` if re-armed successfully; `false` otherwise.
     */
    fun rescheduleMedication(
        oldMedication: SavedMedication,
        updatedMedication: SavedMedication
    ): Boolean {
        cancelMedication(oldMedication)
        return scheduleMedication(updatedMedication)
    }

    /**
     * Updates medication reminder enabled preference state and adjusts alarms.
     *
     * @param medication Target medication record.
     * @param enabled Desired reminder ON/OFF state.
     * @return `true` if state updated successfully; `false` otherwise.
     */
    fun setReminderEnabled(
        medication: SavedMedication,
        enabled: Boolean
    ): Boolean {
        val saved = statusStore.saveReminderEnabled(
            medicationId = medication.id,
            enabled = enabled
        )

        if (!saved) {
            return false
        }

        return if (enabled) {
            scheduleMedication(medication)
        } else {
            cancelMedication(medication)
            true
        }
    }

    /**
     * Deletes a medication record from storage and cancels all associated reminder alarms.
     *
     * @param medication Target medication record.
     * @return `true` if record deleted and alarms cancelled; `false` otherwise.
     */
    fun deleteMedicationWithReminders(
        medication: SavedMedication
    ): Boolean {
        cancelMedication(medication)
        val deleted = medicationStore.deleteMedication(medication.id)

        if (deleted) {
            statusStore.deleteReminderStatus(medication.id)
        } else {
            scheduleMedication(medication)
        }

        return deleted
    }

    /** Restores saved medication reminder alarms after system reboot or update. */
    fun restoreAllReminders() {
        if (!medicationStore.resetCustomReminderTimes()) {
            android.util.Log.w("MedClock", "Could not reset previous notification times")
            return
        }

        medicationStore.getMedications().forEach { medication ->
            scheduleMedication(medication)
        }
    }

    /**
     * Schedules the next occurrence alarm for a single dose time.
     *
     * @param medicationId Target medication ID.
     * @param doseTime Scheduled dose time (`HH:mm`).
     * @return `true` if scheduled successfully; `false` otherwise.
     */
    fun scheduleSingleDose(
        medicationId: String,
        doseTime: String
    ): Boolean {
        val medication = medicationStore.getMedications()
            .firstOrNull { it.id == medicationId } ?: return false
        if (doseTime !in medication.doseTimes) return false
        if (statusStore.getReminderEnabled(medicationId) == false) return true
        val reminderTime = medication.reminderTimeFor(doseTime)
        val parsedTime = runCatching { LocalTime.parse(reminderTime) }.getOrNull() ?: return false

        val now = ZonedDateTime.now()
        val nextDose = nextScheduledAlarm(now, parsedTime, medication.weekdays) ?: return false
        val scheduled = runCatching { scheduledDoseInstant(nextDose, doseTime) }.getOrNull() ?: return false

        val pendingIntent = reminderPendingIntent(
            medicationId = medicationId,
            doseTime = doseTime,
            create = true,
            reminderTime = reminderTime,
            scheduledDoseMillis = scheduled
        ) ?: return false

        return runCatching {
            val triggerTime = nextDose.toInstant().toEpochMilli()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
            }
        }.isSuccess
    }

    private fun reminderPendingIntent(
        medicationId: String,
        doseTime: String,
        create: Boolean,
        reminderTime: String = doseTime,
        scheduledDoseMillis: Long? = null
    ): PendingIntent? {
        val intent = Intent(
            appContext,
            MedicationReminderReceiver::class.java
        ).apply {
            action = REMINDER_ACTION

            data = Uri.Builder()
                .scheme("medclock")
                .authority("reminder")
                .appendPath(medicationId)
                .appendPath(doseTime)
                .build()

            putExtra(EXTRA_MEDICATION_ID, medicationId)
            putExtra(EXTRA_DOSE_TIME, doseTime)
            putExtra(EXTRA_REMINDER_TIME, reminderTime)
            scheduledDoseMillis?.let { putExtra(EXTRA_SCHEDULED_DOSE_MILLIS, it) }
        }

        val flags = PendingIntent.FLAG_IMMUTABLE or
                if (create) {
                    PendingIntent.FLAG_UPDATE_CURRENT
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }

        return PendingIntent.getBroadcast(
            appContext,
            0,
            intent,
            flags
        )
    }
}

/**
 * [BroadcastReceiver] triggered when a medication dose alarm fires.
 * Validates active schedule enablement, checks duplicate delivery, and posts notification.
 */
class MedicationReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != REMINDER_ACTION) {
            return
        }

        val medicationId = intent.getStringExtra(EXTRA_MEDICATION_ID) ?: return
        val doseTime = intent.getStringExtra(EXTRA_DOSE_TIME) ?: return

        val medication = MedicationStore(context).getMedications()
            .firstOrNull { it.id == medicationId } ?: return

        val enabled = MedicationReminderStatusStore(context).getReminderEnabled(medicationId) ?: true

        if (!enabled || doseTime !in medication.doseTimes) {
            return
        }
        val expectedReminderTime = medication.reminderTimeFor(doseTime)
        val deliveredReminderTime = intent.getStringExtra(EXTRA_REMINDER_TIME) ?: doseTime
        if (deliveredReminderTime != expectedReminderTime) return

        val scheduledTime = intent.getLongExtra(EXTRA_SCHEDULED_DOSE_MILLIS, -1L).takeIf { it >= 0L }
            ?: runCatching { legacyDoseInstant(ZonedDateTime.now(), expectedReminderTime, doseTime) }.getOrNull()
            ?: return

        if (Instant.ofEpochMilli(scheduledTime).atZone(java.time.ZoneId.systemDefault()).dayOfWeek.value !in medication.weekdays) {
            MedicationReminderScheduler(context).scheduleSingleDose(medicationId, doseTime)
            return
        }

        val occurrence = DoseOccurrence(medication.id, medication.name, scheduledTime)
        val responses = DoseResponseController(context)
        if (responses.alreadyDelivered(occurrence, doseTime)) return

        MedicationReminderScheduler(context).scheduleSingleDose(medicationId, doseTime)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notificationManager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Medication Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        if (!notificationManager.areNotificationsEnabled() ||
            notificationManager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            Notification.Builder(context)
        }

        val quantity = medication.doseQuantities[doseTime]
        val notificationText = if (quantity == null) medication.dosage
        else "${formatSupplyQuantity(quantity)} ${medication.supplyUnit} · ${medication.dosage}"

        val notification = builder
            .setSmallIcon(R.drawable.ic_medclock_notification)
            .setColor(MedTeal.toArgb())
            .setContentTitle(medication.name)
            .setContentText(notificationText)
            .setStyle(Notification.BigTextStyle().bigText(notificationText))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openAppPendingIntent)
            .addAction(Notification.Action.Builder(null, "Taken", responses.actionIntent(occurrence, true)).build())
            .addAction(Notification.Action.Builder(null, "Not Taken", responses.actionIntent(occurrence, false)).build())
            .setAutoCancel(true)
            .build()

        runCatching { notificationManager.notify(occurrence.id, NOTIFICATION_ID_DOSE_REMINDER, notification) }
            .onSuccess { responses.registerDelivery(occurrence, doseTime) }
    }
}

/** [BroadcastReceiver] triggered on boot or update to restore scheduled medication alarms. */
class MedicationReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) {
            MedicationReminderScheduler(context).restoreAllReminders()
            DoseResponseController(context).restoreTimeouts()
        }
    }
}
