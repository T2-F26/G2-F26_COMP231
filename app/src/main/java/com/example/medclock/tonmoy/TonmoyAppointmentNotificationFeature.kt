
package com.example.medclock.tonmoy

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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.medclock.MainActivity
import java.time.ZoneId

private const val TONMOY_ALARM_ACTION =
    "com.example.medclock.tonmoy.APPOINTMENT_ALARM"

private const val TONMOY_CHANNEL =
    "tonmoy_appointment_notifications"

private const val EXTRA_ID = "tonmoy_appointment_id"
private const val EXTRA_TRIGGER = "tonmoy_trigger_time"

enum class TonmoyAlarmResult {
    SCHEDULED_EXACT,
    SCHEDULED_INEXACT,
    DISABLED,
    INVALID_APPOINTMENT,
    INVALID_LEAD_TIME,
    REMINDER_TIME_PASSED,
    FAILED
}

/**
 * Stores reminder settings and manages appointment
 * notifications independently of MedClock reminders.
 */
class TonmoyAppointmentAlarmScheduler(context: Context) {

    private val app = context.applicationContext

    private val preferences = app.getSharedPreferences(
        "tonmoy_appointment_alarm_settings",
        Context.MODE_PRIVATE
    )

    private val alarmManager =
        app.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

    private val appointmentStore =
        TonmoyAppointmentStore(app)

    private fun enabledKey(id: String) =
        "enabled_$id"

    private fun leadKey(id: String) =
        "lead_$id"

    private fun triggerKey(id: String) =
        "trigger_$id"

    fun isEnabled(id: String): Boolean {
        return preferences.getBoolean(
            enabledKey(id),
            false
        )
    }

    fun getLeadMinutes(id: String): Int {
        return preferences.getInt(
            leadKey(id),
            30
        )
    }

    /**
     * Calculate when an appointment reminder
     * should be delivered.
     */
    private fun reminderMillis(
        appointment: TonmoyAppointment,
        leadMinutes: Int
    ): Long? {

        if (leadMinutes !in 1..10080) {
            return null
        }

        return appointment.dateTime()
            ?.minusMinutes(leadMinutes.toLong())
            ?.atZone(ZoneId.systemDefault())
            ?.toInstant()
            ?.toEpochMilli()
    }

    /**
     * Create a unique PendingIntent per appointment.
     */
    private fun alarmIntent(
        id: String,
        triggerMillis: Long,
        create: Boolean
    ): PendingIntent? {

        val intent = Intent(
            app,
            TonmoyAppointmentAlarmReceiver::class.java
        ).apply {

            action = TONMOY_ALARM_ACTION

            data = Uri.Builder()
                .scheme("medclock-tonmoy")
                .authority("appointment")
                .appendPath(id)
                .build()

            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TRIGGER, triggerMillis)
        }

        val flags = PendingIntent.FLAG_IMMUTABLE or
                if (create) {
                    PendingIntent.FLAG_UPDATE_CURRENT
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }

        return PendingIntent.getBroadcast(
            app,
            0,
            intent,
            flags
        )
    }

    private fun cancelPendingAlarm(id: String) {

        val pending = alarmIntent(
            id = id,
            triggerMillis = 0L,
            create = false
        )

        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    /**
     * Save reminder ON/OFF and schedule or cancel
     * the corresponding Android alarm.
     */
    fun saveSettings(
        appointmentId: String,
        enabled: Boolean,
        leadMinutes: Int
    ): TonmoyAlarmResult {

        if (appointmentId.isBlank()) {
            return TonmoyAlarmResult.INVALID_APPOINTMENT
        }

        if (leadMinutes !in 1..10080) {
            return TonmoyAlarmResult.INVALID_LEAD_TIME
        }

        if (!enabled) {

            cancelPendingAlarm(appointmentId)

            val saved = preferences.edit()
                .putBoolean(
                    enabledKey(appointmentId),
                    false
                )
                .putInt(
                    leadKey(appointmentId),
                    leadMinutes
                )
                .remove(triggerKey(appointmentId))
                .commit()

            return if (saved) {
                TonmoyAlarmResult.DISABLED
            } else {
                TonmoyAlarmResult.FAILED
            }
        }

        val appointment =
            appointmentStore.getAppointments()
                .firstOrNull {
                    it.id == appointmentId
                } ?: return TonmoyAlarmResult.INVALID_APPOINTMENT

        val triggerMillis = reminderMillis(
            appointment,
            leadMinutes
        ) ?: return TonmoyAlarmResult.INVALID_APPOINTMENT

        if (triggerMillis <= System.currentTimeMillis()) {
            return TonmoyAlarmResult.REMINDER_TIME_PASSED
        }

        cancelPendingAlarm(appointmentId)

        val saved = preferences.edit()
            .putBoolean(enabledKey(appointmentId), true)
            .putInt(leadKey(appointmentId), leadMinutes)
            .putLong(triggerKey(appointmentId), triggerMillis)
            .commit()

        if (!saved) {
            return TonmoyAlarmResult.FAILED
        }

        val pending = alarmIntent(
            id = appointmentId,
            triggerMillis = triggerMillis,
            create = true
        ) ?: return TonmoyAlarmResult.FAILED

        val exactAllowed =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    alarmManager.canScheduleExactAlarms()

        val scheduled = runCatching {

            if (exactAllowed) {

                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pending
                )

            } else {

                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pending
                )
            }

        }.isSuccess

        if (!scheduled) {

            cancelPendingAlarm(appointmentId)

            preferences.edit()
                .putBoolean(enabledKey(appointmentId), false)
                .remove(triggerKey(appointmentId))
                .commit()

            return TonmoyAlarmResult.FAILED
        }

        return if (exactAllowed) {
            TonmoyAlarmResult.SCHEDULED_EXACT
        } else {
            TonmoyAlarmResult.SCHEDULED_INEXACT
        }
    }

    /**
     * Used after device restart or app update.
     */
    fun restoreEnabledReminders() {

        appointmentStore.getAppointments()
            .forEach { appointment ->

                if (isEnabled(appointment.id)) {

                    saveSettings(
                        appointmentId = appointment.id,
                        enabled = true,
                        leadMinutes =
                            getLeadMinutes(appointment.id)
                    )
                }
            }
    }

    /**
     * Verify the alarm still matches the latest
     * appointment and reminder settings.
     */
    fun shouldShowNotification(
        appointmentId: String,
        triggerMillis: Long
    ): TonmoyAppointment? {

        if (!isEnabled(appointmentId)) {
            return null
        }

        if (
            preferences.getLong(
                triggerKey(appointmentId),
                -1L
            ) != triggerMillis
        ) {
            return null
        }

        val appointment =
            appointmentStore.getAppointments()
                .firstOrNull {
                    it.id == appointmentId
                } ?: return null

        val expected = reminderMillis(
            appointment,
            getLeadMinutes(appointmentId)
        )

        return if (expected == triggerMillis) {
            appointment
        } else {
            null
        }
    }

    fun markDelivered(appointmentId: String) {

        preferences.edit()
            .remove(triggerKey(appointmentId))
            .commit()
    }
}

/**
 * Receives appointment alarms and displays
 * Android notifications.
 */
class TonmoyAppointmentAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        if (intent.action != TONMOY_ALARM_ACTION) {
            return
        }

        val id = intent.getStringExtra(EXTRA_ID)
            ?: return

        val triggerMillis = intent.getLongExtra(
            EXTRA_TRIGGER,
            -1L
        )

        val scheduler =
            TonmoyAppointmentAlarmScheduler(context)

        val appointment =
            scheduler.shouldShowNotification(
                id,
                triggerMillis
            ) ?: return

        scheduler.markDelivered(id)

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager =
            context.getSystemService(
                Context.NOTIFICATION_SERVICE
            ) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            manager.createNotificationChannel(
                NotificationChannel(
                    TONMOY_CHANNEL,
                    "Appointment Notifications",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }

        val openAppIntent = Intent(
            context,
            MainActivity::class.java
        )

        val openAppPendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                        PendingIntent.FLAG_IMMUTABLE
            )

        val builder =
            if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.O
            ) {
                Notification.Builder(
                    context,
                    TONMOY_CHANNEL
                )
            } else {
                Notification.Builder(context)
            }

        val notification = builder
            .setSmallIcon(
                android.R.drawable.ic_dialog_info
            )
            .setContentTitle("Upcoming Appointment")
            .setContentText(
                "Appointment with " +
                        appointment.doctorName +
                        " at " + appointment.time
            )
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .setVisibility(
                Notification.VISIBILITY_PRIVATE
            )
            .build()

        manager.notify(
            "tonmoy_${appointment.id}",
            179,
            notification
        )
    }
}

/**
 * Restores enabled appointment alarms when
 * the device restarts or the app is updated.
 */
class TonmoyAppointmentBootReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        val supported = intent.action in setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager
                .ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )

        if (supported) {

            TonmoyAppointmentAlarmScheduler(context)
                .restoreEnabledReminders()
        }
    }
}

/**
 * Standalone UI to enable/disable reminders
 * for Tonmoy's saved appointments.
 */
@Composable
fun TonmoyAppointmentNotificationScreen(
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val appointmentStore = remember(context) {
        TonmoyAppointmentStore(context)
    }

    val scheduler = remember(context) {
        TonmoyAppointmentAlarmScheduler(context)
    }

    var refresh by remember {
        mutableIntStateOf(0)
    }

    var feedback by remember {
        mutableStateOf<String?>(null)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            feedback = if (granted) {
                "Notification permission granted."
            } else {
                "Notification permission was not granted."
            }
        }

    val appointments = remember(refresh) {
        appointmentStore.getAppointments()
            .filter {
                it.dateTime()?.isAfter(
                    java.time.LocalDateTime.now()
                ) == true
            }
            .sortedBy { it.dateTime() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(16.dp)
    ) {

        Text(
            "Appointment Notifications",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            "Choose which appointments should send " +
                    "notifications and how early."
        )

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU
        ) {

            OutlinedButton(
                onClick = {
                    permissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                }
            ) {
                Text("Allow Notifications")
            }
        }

        OutlinedButton(
            onClick = {
                refresh++
            }
        ) {
            Text("Refresh Appointments")
        }

        feedback?.let {
            Text(it)
        }

        HorizontalDivider()

        if (appointments.isEmpty()) {

            Text(
                "No upcoming appointments available."
            )

            Text(
                "Create an appointment using " +
                        "Tonmoy's appointment form first."
            )
        }

        appointments.forEach { appointment ->

            var enabled by remember(
                appointment.id,
                refresh
            ) {
                mutableStateOf(
                    scheduler.isEnabled(appointment.id)
                )
            }

            var leadInput by remember(
                appointment.id,
                refresh
            ) {
                mutableStateOf(
                    scheduler.getLeadMinutes(
                        appointment.id
                    ).toString()
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        appointment.doctorName,
                        style =
                            MaterialTheme.typography.titleMedium
                    )

                    Text(
                        "${appointment.date} at " +
                                appointment.time
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.SpaceBetween,
                        verticalAlignment =
                            androidx.compose.ui.Alignment.CenterVertically
                    ) {

                        Text("Enable reminder")

                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                            }
                        )
                    }

                    OutlinedTextField(
                        value = leadInput,
                        onValueChange = {
                            leadInput = it
                        },
                        label = {
                            Text("Minutes before appointment")
                        },
                        supportingText = {
                            Text("1 to 10080 minutes")
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {

                            val lead =
                                leadInput.trim().toIntOrNull()

                            if (lead == null) {

                                feedback =
                                    "Enter a valid number of minutes."

                            } else {

                                val result =
                                    scheduler.saveSettings(
                                        appointment.id,
                                        enabled,
                                        lead
                                    )

                                feedback = when (result) {

                                    TonmoyAlarmResult.SCHEDULED_EXACT ->
                                        "Exact notification scheduled."

                                    TonmoyAlarmResult.SCHEDULED_INEXACT ->
                                        "Notification scheduled. " +
                                                "Delivery may be delayed."

                                    TonmoyAlarmResult.DISABLED ->
                                        "Reminder disabled and " +
                                                "alarm cancelled."

                                    TonmoyAlarmResult.INVALID_APPOINTMENT ->
                                        "Invalid appointment."

                                    TonmoyAlarmResult.INVALID_LEAD_TIME ->
                                        "Enter 1 to 10080 minutes."

                                    TonmoyAlarmResult.REMINDER_TIME_PASSED ->
                                        "The reminder time has passed."

                                    TonmoyAlarmResult.FAILED ->
                                        "Could not schedule reminder."
                                }

                                if (
                                    result == TonmoyAlarmResult.SCHEDULED_EXACT ||
                                    result == TonmoyAlarmResult.SCHEDULED_INEXACT ||
                                    result == TonmoyAlarmResult.DISABLED
                                ) {
                                    refresh++
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Reminder Settings")
                    }
                }
            }
        }
    }
}
