package com.example.medclock.hashi

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.medclock.appointments.AppointmentValidator
import com.example.medclock.reminders.parseClockTime
import com.example.medclock.tonmoy.TonmoyAppointment
import com.example.medclock.tonmoy.TonmoyUpcomingAppointmentsList
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

// Retain the existing index API for compatibility with previous integrations.
// The main workflow now enumerates records directly from HashiAppointmentStore.
class HashiAppointmentIndex(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "hashi_appointment_index", Context.MODE_PRIVATE
    )
    fun getIds(): List<String> = preferences.getStringSet("appointment_ids", emptySet())
        ?.toList()?.sorted() ?: emptyList()
    fun addId(id: String): Boolean {
        if (id.isBlank()) return false
        val ids = getIds().toMutableSet().apply { add(id) }
        return preferences.edit().putStringSet("appointment_ids", ids).commit()
    }
}

private fun HashiReminderResult.isScheduled(): Boolean =
    this == HashiReminderResult.SCHEDULED_EXACT || this == HashiReminderResult.SCHEDULED_INEXACT

private fun HashiReminderResult.message(): String = when (this) {
    HashiReminderResult.SCHEDULED_EXACT -> "Appointment reminder scheduled."
    HashiReminderResult.SCHEDULED_INEXACT -> "Reminder scheduled, but delivery may be delayed. Allow exact alarms for on-time alerts."
    HashiReminderResult.REMINDER_TIME_PASSED -> "The reminder time has passed. Choose a shorter interval before the visit."
    HashiReminderResult.APPOINTMENT_NOT_FOUND -> "Appointment not found."
    HashiReminderResult.INVALID_APPOINTMENT_TIME -> "Invalid appointment date or time."
    HashiReminderResult.SCHEDULING_FAILED -> "Could not schedule the reminder."
}

@Composable
fun HashiAppointmentWorkflowScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appointmentStore = remember(context) { HashiAppointmentStore(context) }
    val timingStore = remember(context) { HashiAppointmentTimingStore(context) }
    val scheduler = remember(context) { HashiAppointmentReminderScheduler(context) }
    val alarmManager = remember(context) {
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    }
    var records by remember { mutableStateOf(appointmentStore.getAppointments()) }
    var screen by rememberSaveable { mutableStateOf("list") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    var doctor by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    fun notificationAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    fun exactAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    var notificationsGranted by remember { mutableStateOf(notificationAllowed()) }
    var exactGranted by remember { mutableStateOf(exactAllowed()) }
    var alarmRevision by remember { mutableIntStateOf(0) }
    val requestNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        if (!granted) feedback = "Notifications are disabled. Enable them in Android settings to receive reminders."
    }
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationAllowed()) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val exactSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        exactGranted = exactAllowed()
        if (exactGranted) scheduler.restoreReminders()
        alarmRevision++
    }

    LaunchedEffect(scheduler) {
        scheduler.restoreReminders()
        while (true) {
            now = LocalDateTime.now()
            notificationsGranted = notificationAllowed()
            exactGranted = exactAllowed()
            delay(1000)
        }
    }
    fun backToList() {
        records = appointmentStore.getAppointments()
        now = LocalDateTime.now()
        screen = "list"
        selectedId = null
        feedback = null
    }
    BackHandler(enabled = screen != "list") {
        if (screen == "timing") { screen = "details"; feedback = null }
        else backToList()
    }
    val selected = records.firstOrNull { it.id == selectedId }

    when (screen) {
        "list" -> {
            val upcoming = records.map { record ->
                TonmoyAppointment(record.id, record.doctor.ifBlank { record.title },
                    record.date, record.time, record.location, record.notes)
            }.filter { it.dateTime()?.let { visit -> !visit.isBefore(now) } ?: false }
                .sortedBy { it.dateTime() }
            TonmoyUpcomingAppointmentsList(
                appointments = upcoming,
                onAdd = {
                    doctor = ""; date = ""; time = ""; location = ""; notes = ""
                    feedback = null; screen = "add"
                },
                onSelect = { selectedId = it.id; feedback = null; screen = "details" },
                onRefresh = { records = appointmentStore.getAppointments(); now = LocalDateTime.now() },
                modifier = modifier
            )
        }
        "add" -> Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add Appointment", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(doctor, { doctor = it; feedback = null }, label = { Text("Doctor's name") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(date, { date = it; feedback = null }, label = { Text("Date (YYYY-MM-DD)") },
                placeholder = { Text(LocalDate.now().plusDays(1).toString()) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(time, { time = it; feedback = null }, label = { Text("Time (HH:mm)") },
                placeholder = { Text("10:30") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(location, { location = it; feedback = null }, label = { Text("Location") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") },
                minLines = 2, modifier = Modifier.fillMaxWidth())
            feedback?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                val errors = AppointmentValidator.validate(doctor, location, date, time)
                if (errors.isNotEmpty()) {
                    feedback = errors.values.joinToString("\n"); return@Button
                }
                val parsedTime = parseClockTime(time)
                if (parsedTime == null) {
                    feedback = "Enter a valid time (HH:mm)."; return@Button
                }
                val visit = LocalDateTime.of(LocalDate.parse(date.trim()), parsedTime)
                if (!visit.isAfter(LocalDateTime.now())) {
                    feedback = "Choose a future appointment date and time."; return@Button
                }
                val record = HashiAppointment(
                    id = UUID.randomUUID().toString(), title = doctor.trim(),
                    date = visit.toLocalDate().toString(),
                    time = visit.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                    doctor = doctor.trim(), location = location.trim(), notes = notes.trim()
                )
                if (!appointmentStore.saveAppointment(record)) {
                    feedback = "Could not save appointment."; return@Button
                }
                records = appointmentStore.getAppointments()
                selectedId = record.id
                screen = "details"
                // Default to 30 minutes before a visit, if that time is still ahead.
                feedback = scheduler.scheduleReminder(record.id).message()
                alarmRevision++
                askNotifications()
            }, modifier = Modifier.fillMaxWidth()) { Text("Save Appointment") }
            OutlinedButton(onClick = { backToList() }, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
        "details" -> {
            HashiAppointmentDetailsContent(appointment = selected, onBack = { backToList() }, modifier = modifier,
                reminderContent = {
                    if (selected != null) {
                        val minutes = timingStore.getLeadTime(selected.id)
                        val reminderTime = timingStore.calculateReminderTime(selected, minutes)
                        // Read on every clock tick or scheduling operation to reflect delivered alarms.
                        val active = remember(now, alarmRevision, selected.id) { scheduler.isReminderScheduled(selected.id) }
                        Text("Reminder", style = MaterialTheme.typography.titleLarge)
                        Text("$minutes minutes before the appointment")
                        reminderTime?.let { Text("Alert time: " + it.format(DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm"))) }
                        Text(if (active) "Reminder scheduled" else "No pending reminder")
                        if (!notificationsGranted) {
                            Text("Notifications are not allowed. Reminders cannot appear.")
                            OutlinedButton(onClick = { askNotifications() }, modifier = Modifier.fillMaxWidth()) { Text("Allow Notifications") }
                            TextButton(onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                            }) { Text("Open Notification Settings") }
                        }
                        if (!exactGranted) {
                            Text("Exact alarm access is off. Android may delay alerts.")
                            OutlinedButton(onClick = {
                                runCatching { exactSettings.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
                                    .onFailure { feedback = "Open Android settings and allow alarms and reminders for MedClock." }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Allow On-Time Alarms") }
                        }
                        Button(onClick = { feedback = null; screen = "timing" }, modifier = Modifier.fillMaxWidth()) { Text("Set Reminder Timing") }
                        OutlinedButton(onClick = {
                            feedback = scheduler.scheduleReminder(selected.id).message()
                            alarmRevision++
                            askNotifications()
                        }, modifier = Modifier.fillMaxWidth()) { Text("Schedule Reminder") }
                        feedback?.let { Text(it) }
                    }
                })
        }
        "timing" -> {
            if (selected == null) {
                LaunchedEffect(Unit) { backToList() }
            } else {
                HashiAppointmentReminderTimingContent(
                    appointment = selected,
                    initialMinutes = timingStore.getLeadTime(selected.id),
                    onSave = { minutes ->
                        val previous = timingStore.getLeadTime(selected.id)
                        val wasScheduled = scheduler.isReminderScheduled(selected.id)
                        if (!timingStore.saveLeadTime(selected.id, minutes)) false
                        else {
                            val result = scheduler.scheduleReminder(selected.id)
                            if (result.isScheduled()) {
                                feedback = result.message()
                                alarmRevision++
                                screen = "details"
                                askNotifications()
                                true
                            } else {
                                // Restore the previous setting and pending alarm on failure.
                                timingStore.saveLeadTime(selected.id, previous)
                                if (wasScheduled) scheduler.scheduleReminder(selected.id)
                                else scheduler.cancelReminder(selected.id)
                                alarmRevision++
                                false
                            }
                        }
                    },
                    onCancel = { feedback = null; screen = "details" },
                    modifier = modifier
                )
            }
        }
    }
}
