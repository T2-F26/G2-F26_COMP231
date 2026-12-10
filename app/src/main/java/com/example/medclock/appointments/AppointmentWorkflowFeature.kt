package com.example.medclock.appointments

import com.example.medclock.data.migratedPreferences
import android.Manifest
import android.app.DatePickerDialog
import android.text.format.DateFormat
import androidx.compose.ui.Alignment
import com.example.medclock.ui.theme.*
import com.example.medclock.reminders.displayClockTime
import com.example.medclock.reminders.ReminderTimeField
import java.time.ZoneId
import android.app.AlarmManager
import android.app.NotificationManager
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.medclock.reminders.parseClockTime
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

// Retain the existing index API for compatibility with previous integrations.
// The main workflow now enumerates records directly from AppointmentStore.
class AppointmentIndex(context: Context) {
    private val preferences = migratedPreferences(context, "appointment_index")
    fun getIds(): List<String> = preferences.getStringSet("appointment_ids", emptySet())
        ?.toList()?.sorted() ?: emptyList()
    fun addId(id: String): Boolean {
        if (id.isBlank()) return false
        val ids = getIds().toMutableSet().apply { add(id) }
        return preferences.edit().putStringSet("appointment_ids", ids).commit()
    }
}

private fun AppointmentReminderResult.isScheduled(): Boolean =
    this == AppointmentReminderResult.SCHEDULED_EXACT || this == AppointmentReminderResult.SCHEDULED_INEXACT

private fun AppointmentReminderResult.message(): String = when (this) {
    AppointmentReminderResult.SCHEDULED_EXACT -> "Appointment reminder scheduled."
    AppointmentReminderResult.SCHEDULED_INEXACT -> "Reminder scheduled, but delivery may be delayed. Allow exact alarms for on-time alerts."
    AppointmentReminderResult.REMINDER_TIME_PASSED -> "The reminder time has passed. Choose a shorter interval before the visit."
    AppointmentReminderResult.REMINDER_DISABLED -> "Appointment reminder is off."
    AppointmentReminderResult.APPOINTMENT_NOT_FOUND -> "Appointment not found."
    AppointmentReminderResult.INVALID_APPOINTMENT_TIME -> "Invalid appointment date or time."
    AppointmentReminderResult.SCHEDULING_FAILED -> "Could not schedule the reminder."
}

@Composable
fun AppointmentWorkflowScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appointmentStore = remember(context) { AppointmentStore(context) }
    val timingStore = remember(context) { AppointmentTimingStore(context) }
    val scheduler = remember(context) { AppointmentReminderScheduler(context) }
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
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(false) }
    var listNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbars = remember { SnackbarHostState() }
    LaunchedEffect(listNotice) {
        val notice = listNotice ?: return@LaunchedEffect
        snackbars.showSnackbar(notice)
        listNotice = null
    }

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
        if (showDeleteConfirmation) showDeleteConfirmation = false
        else if (screen == "timing" || screen == "edit" || screen == "reschedule") { screen = "details"; feedback = null }
        else backToList()
    }
    val selected = records.firstOrNull { it.id == selectedId }

    val screenModifier = modifier.medClockScreenTransition("$screen:$selectedId")

    when (screen) {
        "list" -> {
            val upcoming = records.map { record ->
                UpcomingAppointment(record.id, record.doctor.ifBlank { record.title },
                    record.date, record.time, record.location, record.notes)
            }.filter { it.dateTime()?.let { visit -> !visit.isBefore(now) } ?: false }
                .sortedBy { it.dateTime() }
            Box(modifier = screenModifier.fillMaxSize()) {
                UpcomingAppointmentsList(
                    appointments = upcoming,
                    onAdd = {
                        doctor = ""; date = ""; time = ""; location = ""; notes = ""
                        feedback = null; screen = "add"
                    },
                    onSelect = { selectedId = it.id; feedback = null; screen = "details" },
                    onRefresh = { records = appointmentStore.getAppointments(); now = LocalDateTime.now() },
                    modifier = Modifier.fillMaxSize()
                )
                SnackbarHost(hostState = snackbars, modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
        "add" -> Column(
            modifier = screenModifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Add Appointment", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(doctor, { doctor = it; feedback = null }, label = { Text("Doctor's name") },
                singleLine = true, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Date", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(onClick = {
                    val initial = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
                    DatePickerDialog(context, { _, year, month, day ->
                        date = LocalDate.of(year, month + 1, day).toString()
                        feedback = null
                    }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                        datePicker.minDate = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.show()
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    MedClockIcon(MedSymbol.Calendar)
                    Spacer(Modifier.width(12.dp))
                    Text(if (date.isBlank()) "Choose date" else displayAppointmentDate(date),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    MedClockIcon(MedSymbol.Edit)
                }
            }
            ReminderTimeField(currentTime = time, onTimeSelected = { time = it; feedback = null },
                label = "Appointment time", testTag = "appointmentTime")
            OutlinedTextField(location, { location = it; feedback = null }, label = { Text("Location") },
                singleLine = true, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp))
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
                val record = Appointment(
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
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Save Appointment") }
            OutlinedButton(onClick = { backToList() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Cancel") }
        }
        "reschedule" -> {
            if (selected == null) {
                LaunchedEffect(Unit) { backToList() }
            } else {
                Column(screenModifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    key(selected.id) {
                        AppointmentRescheduleForm(
                            currentDate = selected.date,
                            currentTime = selected.time,
                            onSave = { newDate, newTime ->
                                val current = appointmentStore.getAppointment(selected.id)
                                if (current == null) {
                                    backToList()
                                } else {
                                    val check = validateAppointmentReschedule(newDate, newTime,
                                        current.date, current.time, LocalDateTime.now())
                                    if (check !is AppointmentRescheduleCheck.Valid) {
                                        feedback = appointmentRescheduleMessage(check)
                                    } else if (!appointmentStore.saveAppointment(current.copy(date = check.date, time = check.time))) {
                                        feedback = "Could not save appointment changes. Try again."
                                    } else {
                                        val result = scheduler.scheduleReminder(current.id)
                                        records = appointmentStore.getAppointments()
                                        alarmRevision++
                                        screen = "details"
                                        feedback = "Appointment rescheduled. ${result.message()}"
                                        if (result.isScheduled()) askNotifications()
                                    }
                                }
                            },
                            onCancel = { feedback = null; screen = "details" }
                        )
                    }
                    feedback?.let { Text(it, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        "edit" -> {
            if (selected == null) {
                LaunchedEffect(Unit) { backToList() }
            } else {
                // Draft fields were loaded from the saved record when Edit was selected.
                // No write occurs until Save Changes succeeds.
                Column(
                    modifier = screenModifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Edit Appointment", style = MaterialTheme.typography.headlineMedium)
                    OutlinedTextField(doctor, { doctor = it; feedback = null },
                        label = { Text("Doctor's name") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("appointmentEditDoctor"))
                    OutlinedTextField(location, { location = it; feedback = null },
                        label = { Text("Location") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("appointmentEditLocation"))
                    OutlinedTextField(notes, { notes = it; feedback = null },
                        label = { Text("Notes (optional)") }, minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("appointmentEditNotes"))
                    feedback?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(onClick = {
                        val errors = AppointmentValidator.validate(doctor, location, selected.date, selected.time)
                        if (errors.isNotEmpty()) {
                            feedback = errors.values.joinToString("\n")
                            return@Button
                        }
                        if (!appointmentStore.updateContactDetails(selected.id, doctor, location, notes)) {
                            feedback = "Could not save changes."
                            return@Button
                        }
                        records = appointmentStore.getAppointments()
                        feedback = null
                        screen = "details"
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Save Changes") }
                    OutlinedButton(onClick = { feedback = null; screen = "details" },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Cancel") }
                }
            }
        }
        "details" -> {
            AppointmentDetailsContent(appointment = selected, onBack = { backToList() }, modifier = screenModifier,
                reminderContent = {
                    if (selected != null) {
                        OutlinedButton(onClick = {
                            records = appointmentStore.getAppointments()
                            feedback = null
                            screen = "reschedule"
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .testTag("appointmentRescheduleOpen")) {
                            MedClockIcon(MedSymbol.Calendar)
                            Spacer(Modifier.width(8.dp))
                            Text("Reschedule Appointment")
                        }
                        OutlinedButton(onClick = {
                            // Load fresh saved values, not a draft left over from a cancelled edit.
                            val saved = appointmentStore.getAppointment(selected.id)
                            if (saved == null) {
                                backToList()
                            } else {
                                doctor = saved.doctor
                                location = saved.location
                                notes = saved.notes
                                feedback = null
                                screen = "edit"
                            }
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("appointmentEditOpen")) {
                            MedClockIcon(MedSymbol.Edit)
                            Spacer(Modifier.width(8.dp))
                            Text("Edit Appointment")
                        }
                        val minutes = timingStore.getLeadTime(selected.id)
                        val reminderTime = timingStore.calculateReminderTime(selected, minutes)
                        // Read on every clock tick or scheduling operation to reflect delivered alarms.
                        val active = remember(now, alarmRevision, selected.id) { scheduler.isReminderScheduled(selected.id) }
                        val reminderEnabled = remember(now, alarmRevision, selected.id) { scheduler.isReminderEnabled(selected.id) }
                        MedSectionCard("Reminder", MedSymbol.Bell) {
                            AppointmentReminderToggleRow(
                                enabled = reminderEnabled,
                                onEnabledChange = { enabled ->
                                    val saved = scheduler.setReminderEnabled(selected.id, enabled)
                                    alarmRevision++
                                    feedback = if (saved && enabled) {
                                        val result = scheduler.scheduleReminder(selected.id)
                                        if (result.isScheduled()) askNotifications()
                                        result.message()
                                    } else if (saved) {
                                        "Appointment reminder is off."
                                    } else if (!enabled && !scheduler.isReminderEnabled(selected.id)) {
                                        "Reminder is off, but some alert cleanup could not finish."
                                    } else {
                                        "Could not save reminder setting. Try again."
                                    }
                                }
                            )
                            Text(if (minutes % 1440 == 0) "${minutes / 1440} day(s) before" else if (minutes % 60 == 0) "${minutes / 60} hour(s) before" else "$minutes min before",
                                style = MaterialTheme.typography.titleLarge)
                            reminderTime?.let {
                                val alertTime = displayClockTime(it.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")), DateFormat.is24HourFormat(context))
                                Text("Alert: ${displayAppointmentDate(it.toLocalDate().toString())}, $alertTime")
                            }
                            Text(if (active) "Scheduled" else "No pending reminder",
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!notificationsGranted) {
                                Text("Notifications are off.", color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = { askNotifications() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Allow Notifications") }
                                TextButton(onClick = {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Notification Settings") }
                            }
                            if (!exactGranted) {
                                Text("Android may delay alerts.", color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = {
                                    runCatching { exactSettings.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
                                        .onFailure { feedback = "Open Android settings and allow alarms and reminders for MedClock." }
                                }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Allow On-Time Alarms") }
                            }
                            Button(onClick = { feedback = null; screen = "timing" }, enabled = reminderEnabled,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Change Reminder") }
                            if (!active && reminderEnabled) {
                                OutlinedButton(onClick = {
                                    feedback = scheduler.scheduleReminder(selected.id).message()
                                    alarmRevision++
                                    askNotifications()
                                }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Schedule Reminder") }
                            }
                            feedback?.takeUnless { active && it == "Appointment reminder scheduled." }?.let { Text(it) }
                        }
                        OutlinedButton(onClick = { showDeleteConfirmation = true; feedback = null },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text("Delete Appointment")
                        }
                    }
                })
            if (showDeleteConfirmation && selected != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmation = false },
                    title = { Text("Delete appointment?") },
                    text = { Text("${selected.doctor.ifBlank { selected.title }} — ${displayAppointmentDate(selected.date)}\nThe appointment and its reminder will be removed.") },
                    confirmButton = {
                        Button(onClick = {
                            showDeleteConfirmation = false
                            // Delete first. Even if alarm cleanup fails, the receiver checks for
                            // the saved record and will not notify for a deleted appointment.
                            if (!appointmentStore.deleteAppointment(selected.id)) {
                                feedback = "Could not delete appointment."
                                return@Button
                            }
                            val alarmCleared = runCatching { scheduler.cancelReminder(selected.id) }.getOrDefault(false)
                            val timingCleared = runCatching { timingStore.removeLeadTime(selected.id) }.getOrDefault(false)
                            val notificationCleared = runCatching {
                                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(selected.id, 178)
                            }.isSuccess
                            backToList()
                            listNotice = if (alarmCleared && timingCleared && notificationCleared) {
                                "Appointment deleted."
                            } else {
                                "Appointment deleted. Some reminder cleanup could not finish."
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError),
                            modifier = Modifier.heightIn(min = 48.dp)) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirmation = false },
                            modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                    }
                )
            }
        }
        "timing" -> {
            if (selected == null) {
                LaunchedEffect(Unit) { backToList() }
            } else {
                AppointmentReminderTimingContent(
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
                    modifier = screenModifier
                )
            }
        }
    }
}
