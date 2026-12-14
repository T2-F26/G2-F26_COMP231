package com.example.medclock.appointments

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.medclock.data.migratedPreferences
import com.example.medclock.reminders.ReminderTimeField
import com.example.medclock.reminders.parseClockTime
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSectionCard
import com.example.medclock.ui.theme.MedSymbol
import com.example.medclock.ui.theme.medClockScreenTransition
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Legacy appointment ID index repository retained for backwards compatibility.
 * Main workflow enumerates appointment records directly from [AppointmentStore].
 *
 * @param context Application context used for shared preferences access.
 */
class AppointmentIndex(context: Context) {
    private val preferences = migratedPreferences(context, "appointment_index")

    /** Returns sorted list of registered appointment IDs. */
    fun getIds(): List<String> = preferences.getStringSet("appointment_ids", emptySet())
        ?.toList()?.sorted() ?: emptyList()

    /** Adds a new appointment ID to the compatibility index. */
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

/**
 * Main appointment feature workflow screen supporting listing, creation, viewing details,
 * rescheduling, editing contact information, and deleting appointments.
 *
 * @param modifier Layout modifier.
 */
@Composable
fun AppointmentWorkflowScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appointmentStore = remember(context) { AppointmentStore(context) }
    val timingStore = remember(context) { AppointmentTimingStore(context) }
    val scheduler = remember(context) { AppointmentReminderScheduler(context) }
    val repository = remember(appointmentStore, scheduler) { AppointmentRepository(appointmentStore, scheduler) }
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
    var reminderAmount by rememberSaveable { mutableStateOf("30") }
    var reminderUnit by rememberSaveable { mutableStateOf("minutes") }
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
        else if (screen == "timing" || screen == "edit" || screen == "reschedule") {
            screen = "details"
            feedback = null
        } else {
            backToList()
        }
    }
    val selected = records.firstOrNull { it.id == selectedId }
    val screenModifier = modifier.medClockScreenTransition("$screen:$selectedId")

    when (screen) {
        "list" -> {
            val upcoming = records.map { record ->
                UpcomingAppointment(
                    record.id, record.doctor.ifBlank { record.title },
                    record.date, record.time, record.location, record.notes
                )
            }.filter { it.dateTime()?.let { visit -> !visit.isBefore(now) } ?: false }
                .sortedBy { it.dateTime() }
            Box(modifier = screenModifier.fillMaxSize()) {
                UpcomingAppointmentsList(
                    appointments = upcoming,
                    onAdd = {
                        doctor = ""; date = ""; time = ""; location = ""; notes = ""
                        reminderAmount = "30"; reminderUnit = "minutes"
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
            OutlinedTextField(
                value = doctor,
                onValueChange = { doctor = it; feedback = null },
                label = { Text("Doctor's name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Date", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(
                    onClick = {
                        val initial = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
                        DatePickerDialog(context, { _, year, month, day ->
                            date = LocalDate.of(year, month + 1, day).toString()
                            feedback = null
                        }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                            datePicker.minDate = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }.show()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                ) {
                    MedClockIcon(MedSymbol.Calendar)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (date.isBlank()) "Choose date" else displayAppointmentDate(date),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            ReminderTimeField(
                currentTime = time,
                onTimeSelected = { time = it; feedback = null },
                label = "Appointment time",
                testTag = "appointmentTime"
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it; feedback = null },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
            )
            AppointmentReminderLeadField(
                amount = reminderAmount,
                unit = reminderUnit,
                onAmountChange = { reminderAmount = it; feedback = null },
                onUnitChange = { reminderUnit = it; feedback = null }
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            feedback?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    val errors = AppointmentValidator.validate(doctor, location, date, time)
                    if (errors.isNotEmpty()) {
                        feedback = errors.values.joinToString("\n")
                        return@Button
                    }
                    val parsedTime = parseClockTime(time)
                    if (parsedTime == null) {
                        feedback = "Enter a valid time (HH:mm)."
                        return@Button
                    }
                    val visit = LocalDateTime.of(LocalDate.parse(date.trim()), parsedTime)
                    if (!visit.isAfter(LocalDateTime.now())) {
                        feedback = "Choose a future appointment date and time."
                        return@Button
                    }
                    val minutes = appointmentReminderMinutes(reminderAmount, reminderUnit)
                    if (minutes == null) {
                        feedback = "Enter a reminder between 1 minute and 7 days, or choose No reminder."
                        return@Button
                    }
                    if (!appointmentReminderIsFuture(visit, minutes, LocalDateTime.now())) {
                        feedback = "Choose a shorter reminder interval or No reminder."
                        return@Button
                    }
                    val record = Appointment(
                        id = UUID.randomUUID().toString(),
                        title = doctor.trim(),
                        date = visit.toLocalDate().toString(),
                        time = visit.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                        doctor = doctor.trim(),
                        location = location.trim(),
                        notes = notes.trim()
                    )
                    if (!appointmentStore.saveAppointment(record)) {
                        feedback = "Could not save appointment."
                        return@Button
                    }
                    val reminder = applyAppointmentReminderChoice(record.id, minutes, timingStore, scheduler)
                    if (!reminder.isScheduled() && reminder != AppointmentReminderResult.REMINDER_DISABLED) {
                        // Do not silently save an appointment with a different reminder choice.
                        val removed = appointmentStore.deleteAppointment(record.id)
                        if (removed) {
                            runCatching { scheduler.cancelReminder(record.id) }
                            timingStore.removeLeadTime(record.id)
                            feedback = reminder.message()
                            return@Button
                        }
                        // If rollback fails, show the saved record and the scheduling error.
                        feedback = "Appointment saved, but reminder setup failed. Check Change Reminder."
                    } else {
                        feedback = if (reminder == AppointmentReminderResult.SCHEDULED_INEXACT) reminder.message() else null
                    }
                    records = appointmentStore.getAppointments()
                    selectedId = record.id
                    screen = "details"
                    alarmRevision++
                    if (reminder.isScheduled()) askNotifications()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Text("Save Appointment")
            }
            OutlinedButton(onClick = { backToList() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Cancel")
            }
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
                                when (val result = repository.reschedule(selected.id, newDate, newTime)) {
                                    AppointmentResult.NotFound -> backToList()
                                    is AppointmentResult.Invalid -> feedback = result.errors.values.joinToString("\n")
                                    AppointmentResult.SaveFailed -> feedback = "Could not save appointment changes. Try again."
                                    is AppointmentResult.Success -> {
                                        records = appointmentStore.getAppointments()
                                        alarmRevision++
                                        screen = "details"
                                        feedback = "Appointment rescheduled. ${result.reminder.message()}"
                                        if (result.reminder.isScheduled()) askNotifications()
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
                Column(
                    modifier = screenModifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Draft fields are loaded from the saved record. Nothing is written until Save Changes succeeds.
                    Text("Edit Appointment", style = MaterialTheme.typography.headlineMedium)
                    OutlinedTextField(
                        value = doctor,
                        onValueChange = { doctor = it; feedback = null },
                        label = { Text("Doctor's name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .testTag("appointmentEditDoctor")
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it; feedback = null },
                        label = { Text("Location") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .testTag("appointmentEditLocation")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it; feedback = null },
                        label = { Text("Notes (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("appointmentEditNotes")
                    )
                    feedback?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(
                        onClick = {
                            when (val result = repository.updateDetails(selected.id, doctor, location, notes)) {
                                AppointmentResult.NotFound -> backToList()
                                is AppointmentResult.Invalid -> feedback = result.errors.values.joinToString("\n")
                                AppointmentResult.SaveFailed -> feedback = "Could not save changes."
                                is AppointmentResult.Success -> {
                                    records = appointmentStore.getAppointments()
                                    alarmRevision++
                                    feedback = "Appointment updated. ${result.reminder.message()}"
                                    screen = "details"
                                    if (result.reminder.isScheduled()) askNotifications()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    ) {
                        Text("Save Changes")
                    }
                    OutlinedButton(
                        onClick = { feedback = null; screen = "details" },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
        "details" -> {
            AppointmentDetailsContent(
                appointment = selected,
                onBack = { backToList() },
                modifier = screenModifier,
                reminderContent = {
                    if (selected != null) {
                        OutlinedButton(
                            onClick = {
                                records = appointmentStore.getAppointments()
                                feedback = null
                                screen = "reschedule"
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .testTag("appointmentRescheduleOpen")
                        ) {
                            MedClockIcon(MedSymbol.Calendar)
                            Spacer(Modifier.width(8.dp))
                            Text("Reschedule Appointment")
                        }
                        OutlinedButton(
                            onClick = {
                                // Reload saved values rather than a draft from a cancelled edit.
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
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .testTag("appointmentEditOpen")
                        ) {
                            MedClockIcon(MedSymbol.Edit)
                            Spacer(Modifier.width(8.dp))
                            Text("Edit Appointment")
                        }
                        val minutes = timingStore.getLeadTime(selected.id)
                        val active = remember(now, alarmRevision, selected.id) { scheduler.isReminderScheduled(selected.id) }
                        val reminderEnabled = remember(now, alarmRevision, selected.id) { scheduler.isReminderEnabled(selected.id) }
                        MedSectionCard("Reminder", MedSymbol.Bell) {
                            Text(
                                appointmentReminderLabel(if (reminderEnabled) minutes else NO_APPOINTMENT_REMINDER),
                                style = MaterialTheme.typography.titleLarge
                            )
                            if (reminderEnabled && !notificationsGranted) {
                                Text("Notifications are off.", color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = { askNotifications() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                                    Text("Allow Notifications")
                                }
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            )
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Notification Settings")
                                }
                            }
                            if (reminderEnabled && !exactGranted) {
                                Text("Android may delay alerts.", color = MaterialTheme.colorScheme.error)
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            exactSettings.launch(
                                                Intent(
                                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                    Uri.parse("package:${context.packageName}")
                                                )
                                            )
                                        }.onFailure { feedback = "Open Android settings and allow alarms and reminders for MedClock." }
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                ) {
                                    Text("Allow On-Time Alarms")
                                }
                            }
                            Button(
                                onClick = { feedback = null; screen = "timing" },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            ) {
                                Text("Change Reminder")
                            }
                            if (!active && reminderEnabled && timingStore.calculateReminderTime(selected, minutes)?.isAfter(now) == true) {
                                Text("Reminder not scheduled.", color = MaterialTheme.colorScheme.error)
                                OutlinedButton(
                                    onClick = {
                                        feedback = scheduler.scheduleReminder(selected.id).message()
                                        alarmRevision++
                                        askNotifications()
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Retry Reminder")
                                }
                            }
                            feedback?.takeUnless { active && it == "Appointment reminder scheduled." }?.let { Text(it) }
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirmation = true; feedback = null },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        ) {
                            Text("Delete Appointment")
                        }
                    }
                }
            )
            if (showDeleteConfirmation && selected != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmation = false },
                    title = { Text("Delete appointment?") },
                    text = { Text("${selected.doctor.ifBlank { selected.title }} — ${displayAppointmentDate(selected.date)}\nThe appointment and its reminder will be removed.") },
                    confirmButton = {
                        Button(
                            onClick = {
                                showDeleteConfirmation = false
                                // Delete first so the receiver cannot notify for a missing record.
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
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showDeleteConfirmation = false },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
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
                    initialMinutes = if (scheduler.isReminderEnabled(selected.id)) timingStore.getLeadTime(selected.id) else NO_APPOINTMENT_REMINDER,
                    onSave = { minutes ->
                        val result = applyAppointmentReminderChoice(selected.id, minutes, timingStore, scheduler)
                        alarmRevision++
                        if (result.isScheduled() || result == AppointmentReminderResult.REMINDER_DISABLED) {
                            feedback = if (result == AppointmentReminderResult.SCHEDULED_INEXACT) result.message() else null
                            screen = "details"
                            if (result.isScheduled()) askNotifications()
                            true
                        } else {
                            false
                        }
                    },
                    onCancel = { feedback = null; screen = "details" },
                    modifier = screenModifier
                )
            }
        }
    }
}
