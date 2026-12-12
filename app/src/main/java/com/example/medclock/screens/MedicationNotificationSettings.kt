package com.example.medclock.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import com.example.medclock.data.MedicationStore
import com.example.medclock.data.MedicationReminderStatusStore
import com.example.medclock.reminders.MedicationReminderScheduler
import com.example.medclock.supply.LowSupplyCoordinator

@Composable
fun AppSettingsMenu(onDisplay: () -> Unit, onNotifications: () -> Unit, onSupport: () -> Unit, onClose: () -> Unit) {
    AlertDialog(onDismissRequest = onClose,
        title = { Text("Settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDisplay,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Display & text") }
                OutlinedButton(onClick = onNotifications,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("openMedicationNotifications")) {
                    Text("Medication notifications")
                }
                OutlinedButton(onClick = onSupport,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("openSupportSettings")) {
                    Text("Support")
                }
            }
        }, confirmButton = { TextButton(onClick = onClose) { Text("Done") } })
}

/** One place for notification preferences; no separate store or changes to dose times. */
@Composable
fun MedicationNotificationSettings(onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { MedicationStore(context) }
    val statuses = remember(context) { MedicationReminderStatusStore(context) }
    val scheduler = remember(context) { MedicationReminderScheduler(context) }
    var medications by remember(store) { mutableStateOf(store.getMedications()) }
    var enabledById by remember(store) { mutableStateOf(medications.associate { it.id to (statuses.getReminderEnabled(it.id) ?: true) }) }
    var message by remember { mutableStateOf<String?>(null) }
    fun notificationsAllowed() = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    fun exactAlarmsAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    var notificationsAvailable by remember { mutableStateOf(notificationsAllowed()) }
    var exactAvailable by remember { mutableStateOf(exactAlarmsAllowed()) }
    fun reload() {
        medications = store.getMedications()
        enabledById = medications.associate { it.id to (statuses.getReminderEnabled(it.id) ?: true) }
        notificationsAvailable = notificationsAllowed()
        exactAvailable = exactAlarmsAllowed()
    }
    fun restoreAfterPermissionChange() {
        reload()
        runCatching { scheduler.restoreAllReminders() }
            .onFailure { message = "Some notifications could not be scheduled. Check Android permissions." }
        if (notificationsAvailable) runCatching { LowSupplyCoordinator(context).refresh() }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        restoreAfterPermissionChange()
        if (!notificationsAvailable) message = "Android notifications are still off. Enable them in phone Settings."
    }
    val systemSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        restoreAfterPermissionChange()
    }
    fun openSystemSettings(intent: Intent) {
        runCatching { systemSettingsLauncher.launch(intent) }
            .onFailure { message = "Open MedClock in Android Settings to manage notification permissions." }
    }
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSystemSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }
    }
    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Medication notifications", style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!notificationsAvailable || !exactAvailable) {
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!notificationsAvailable) {
                                    Text("Phone notifications are off.", style = MaterialTheme.typography.bodyMedium)
                                    TextButton(onClick = ::allowNotifications) { Text("Allow notifications") }
                                    TextButton(onClick = {
                                        openSystemSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                                    }) { Text("Open phone notification settings") }
                                }
                                if (!exactAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Text("Notifications may be late without exact alarm access.", style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = {
                                        openSystemSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${context.packageName}")))
                                    }) { Text("Enable reliable notifications") }
                                }
                            }
                        }
                    }
                    if (medications.any { it.reminderOverrides.isNotEmpty() }) {
                        Text("Some previous notification times could not be reset. Reopen MedClock and check your schedule.",
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (medications.isEmpty()) Text("No medications saved.")
                    medications.forEach { medication -> key(medication.id) {
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            MedicationReminderControls(medication.id, medication.name,
                                enabledById[medication.id] ?: true,
                                medication.doseTimes.isNotEmpty(),
                                onEnabledChange = { enabled ->
                                    val saved = runCatching { scheduler.setReminderEnabled(medication, enabled) }.getOrDefault(false)
                                    reload()
                                    if (!saved) message = "Could not update all notifications. Check the saved setting and phone permissions."
                                    if (saved && enabled && medication.doseTimes.isNotEmpty() && !notificationsAvailable) allowNotifications()
                                },
                                modifier = Modifier.padding(12.dp))
                        }
                    } }
                }
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Done") }
            }
            message?.let { text ->
                AlertDialog(onDismissRequest = { message = null }, title = { Text("MedClock") },
                    text = { Text(text) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
            }
        }
    }
}
