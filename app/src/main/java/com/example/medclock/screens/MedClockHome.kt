package com.example.medclock.screens
import android.Manifest
import android.app.AlarmManager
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.medclock.data.DOSAGE_UNITS
import com.example.medclock.data.MedicationInputValidator
import com.example.medclock.data.normalizeDosageUnit
import com.example.medclock.data.MedClockDemoMedicationStore
import com.example.medclock.data.MedicationReminderStatusStore
import com.example.medclock.reminders.MedicationReminderScheduler
import com.example.medclock.schedule.DemoMedicationScheduleSource
import com.example.medclock.schedule.UpcomingDoseFinder
import com.example.medclock.supply.projectRemainingSupply
import com.example.medclock.supply.formatSupplyQuantity
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.text.DateFormat
import java.time.format.DateTimeFormatter
import java.util.Date

@Composable
fun MedClockHome(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { MedClockDemoMedicationStore(context) }
    val statusStore = remember(context) { MedicationReminderStatusStore(context) }
    val scheduler = remember(context) { MedicationReminderScheduler(context) }

    var medications by remember(store) { mutableStateOf(store.getMedications()) }
    var selectedMedicationId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSupply by remember { mutableStateOf(false) }
    var editingDetails by rememberSaveable { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf(false) }
    var editingReminderTimes by remember { mutableStateOf(false) }
    var addingMedication by rememberSaveable { mutableStateOf(false) }
    var editErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var supplyInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    var notificationPermissionGranted by remember(context) {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationPermissionGranted = granted
        if (!granted) {
            message = "Android notification permission is off. Dose times will be saved, " +
                    "but MedClock cannot show reminder notifications."
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationPermissionGranted = true
        }
    }

    // Re-arm reminders previously saved before this screen was connected.
    LaunchedEffect(scheduler) {
        scheduler.restoreAllReminders()
    }

    val selectedMedication = medications.firstOrNull { it.id == selectedMedicationId }

    // Refresh time-dependent information while a saved record is open.
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(selectedMedicationId) {
        while (selectedMedicationId != null) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val exactAlarmSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        nowMillis = System.currentTimeMillis()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (context.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager)
                .canScheduleExactAlarms()
        ) {
            scheduler.restoreAllReminders()
        }
    }

    BackHandler(enabled = addingMedication || selectedMedication != null) {
        when {
            addingMedication -> addingMedication = false
            editingDetails -> { editingDetails = false; editErrors = emptyMap() }
            editingSchedule -> editingSchedule = false
            editingReminderTimes -> editingReminderTimes = false
            editingSupply -> editingSupply = false
            else -> selectedMedicationId = null
        }
    }

    when {
        addingMedication -> {
            ValidatedAddMedicationScreen(
                onSave = { name, amount, dosageUnit, supplyUnit ->
                    val saved = store.addValidatedMedication(name, amount, dosageUnit, supplyUnit)
                    if (saved != null) {
                        medications = store.getMedications()
                        addingMedication = false
                        true
                    } else false
                },
                onCancel = { addingMedication = false },
                modifier = modifier
            )
        }

        // SCREEN 1: List of saved medications.
        selectedMedication == null -> {
            Column(modifier = modifier.fillMaxSize()) {
                MedicationListScreen(
                    medications = medications,
                    onMedicationSelected = { medication ->
                        selectedMedicationId = medication.id
                        editingSupply = false
                        editingSchedule = false
                        editingDetails = false
                        editErrors = emptyMap()
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                Button(
                    onClick = { addingMedication = true },
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    Text("Add Medication")
                }
            }
        }


        editingDetails -> {
            // Reuse Josefina's validated edit form for the selected record.
            // Existing invalid legacy text is kept visible until the user corrects it.
            val parts = remember(selectedMedication.dosage) {
                splitMedicationDosage(selectedMedication.dosage)
            }
            EditMedicationDetailsScreen(
                currentName = selectedMedication.name,
                currentDosage = parts.first,
                currentDosageUnit = parts.second,
                errors = editErrors,
                onSave = { name, amount, unit ->
                    editErrors = MedicationInputValidator.validate(name, amount, unit)
                    if (editErrors.isEmpty()) {
                        if (store.updateValidatedMedicationDetails(selectedMedication.id, name, amount, unit)) {
                            medications = store.getMedications()
                            editingDetails = false
                        } else {
                            message = "Could not save medication changes. Try again."
                        }
                    }
                },
                onCancel = {
                    editErrors = emptyMap()
                    editingDetails = false
                },
                modifier = modifier
            )
        }

        // SCREEN 2: Edit daily dose times.
        editingSchedule -> {
            MedicationScheduleEditScreen(
                medication = selectedMedication,
                onSave = { updatedDoses ->
                    val saved = store.updateDailySchedule(selectedMedication.id, updatedDoses)
                    if (saved) {
                        val updated = store.getMedications()
                            .first { it.id == selectedMedication.id }
                        val alarmsUpdated = scheduler.rescheduleMedication(
                            oldMedication = selectedMedication,
                            updatedMedication = updated
                        )
                        medications = store.getMedications()
                        editingSchedule = false
                        if (!alarmsUpdated) {
                            message = "Dose times were saved, but one or more reminders " +
                                    "could not be scheduled. Check alarm access."
                        } else {
                            requestNotificationPermissionIfNeeded()
                        }
                    } else {
                        message = "Could not save the schedule. Check dose quantities, units and duplicate reminder times."
                    }
                },
                onCancel = { editingSchedule = false },
                modifier = modifier
            )
        }

        editingReminderTimes -> {
            MedicationReminderTimesScreen(
                medication = selectedMedication,
                onSave = { times ->
                    if (store.updateReminderTimes(selectedMedication.id, times)) {
                        val updated = store.getMedications().first { it.id == selectedMedication.id }
                        val alarmsUpdated = scheduler.rescheduleMedication(selectedMedication, updated)
                        medications = store.getMedications()
                        editingReminderTimes = false
                        if (alarmsUpdated) {
                            if (statusStore.getReminderEnabled(updated.id) != false) requestNotificationPermissionIfNeeded()
                        } else {
                            message = "Reminder times saved, but some alarms could not be scheduled. Check alarm access."
                        }
                    } else {
                        message = "Could not save reminder times. Use valid, unique times."
                    }
                },
                onCancel = { editingReminderTimes = false },
                modifier = modifier
            )
        }

        // SCREEN 3: Edit medication supply.
        editingSupply -> {
            MedicationSupplyScreen(
                medicationName = selectedMedication.name,
                quantity = supplyInput,
                unit = selectedMedication.supplyUnit,
                onQuantityChange = { supplyInput = it },
                onSave = {
                    val saved = store.updateSupply(
                        medicationId = selectedMedication.id,
                        quantityInput = supplyInput,
                        unit = selectedMedication.supplyUnit
                    )
                    if (saved) {
                        medications = store.getMedications()
                        editingSupply = false
                    } else {
                        message = "Enter a valid non-negative supply quantity."
                    }
                },
                onCancel = { editingSupply = false },
                modifier = modifier
            )
        }

        // SCREEN 4: Medication details and reminder controls.
        else -> {
            var remindersEnabled by remember(selectedMedication.id) {
                mutableStateOf(statusStore.getReminderEnabled(selectedMedication.id) ?: true)
            }

            val localNow = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
            val nextReminder = if (remindersEnabled) {
                selectedMedication.doseTimes.mapNotNull { dose ->
                    val time = runCatching { LocalTime.parse(selectedMedication.reminderTimeFor(dose)) }.getOrNull()
                        ?: return@mapNotNull null
                    val today = localNow.toLocalDate().atTime(time)
                    if (today.isAfter(localNow)) today else today.plusDays(1)
                }.minOrNull()
            } else null
            val nextDose = UpcomingDoseFinder(
                DemoMedicationScheduleSource(
                    medicationStore = store,
                    reminderStore = statusStore
                )
            ).findUpcomingDoses(localNow).firstOrNull {
                it.medicationId == selectedMedication.id
            }

            val exactAlarmAvailable = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    (context.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager)
                        .canScheduleExactAlarms()

            Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                TextButton(
                    onClick = {
                        selectedMedicationId = null
                        editingSupply = false
                        editingSchedule = false
                    }
                ) {
                    Text("Back to Medications")
                }

                MedicationDetailsScreen(
                    medicationName = selectedMedication.name,
                    dosage = selectedMedication.dosage,
                    schedule = selectedMedication.doseTimes.joinToString("\n") { time ->
                        val amount = selectedMedication.doseQuantities[time]
                        if (amount == null) time else "$time — $amount ${selectedMedication.supplyUnit}"
                    }.ifBlank { "Schedule not set" },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = selectedMedication.dailyDoseTotal?.let {
                        "Total daily dose: $it ${selectedMedication.supplyUnit}"
                    } ?: "Total daily dose: Not recorded",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                if (selectedMedication.doseTimes.isNotEmpty()) {
                    Text(
                        text = "Reminder times: " + selectedMedication.doseTimes.joinToString(", ") {
                            selectedMedication.reminderTimeFor(it)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    TextButton(onClick = { editingReminderTimes = true }) {
                        Text("Change Reminder Times")
                    }
                }

                val projectedSupply = projectRemainingSupply(
                    recordedSupply = selectedMedication.supplyQuantity,
                    stockUpdatedAtMillis = selectedMedication.stockUpdatedAtMillis,
                    doseTimes = selectedMedication.doseTimes,
                    doseQuantities = selectedMedication.doseQuantities,
                    nowMillis = nowMillis
                )
                Text(
                    text = selectedMedication.supplyQuantity?.let {
                        "Last recorded supply: ${formatSupplyQuantity(it)} ${selectedMedication.supplyUnit}"
                    } ?: "Current supply: Not recorded",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                RemainingSupplyText(
                    remainingQuantity = projectedSupply,
                    unit = selectedMedication.supplyUnit,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    notRecordedText = if (selectedMedication.supplyQuantity == null) "Not recorded"
                    else "Unavailable — record supply and a complete daily schedule"
                )
                if (projectedSupply != null) {
                    Text(
                        "Estimate assumes every scheduled dose was taken and the current schedule applied since the last stock update. Actual stock is not confirmed. Update supply after schedule changes.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                selectedMedication.stockUpdatedAtMillis?.let { timestamp ->
                    Text(
                        text = "Updated: " + DateFormat.getDateTimeInstance()
                            .format(Date(timestamp)),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Medication Reminders", modifier = Modifier.weight(1f))
                    Switch(
                        checked = remindersEnabled,
                        onCheckedChange = { enabled ->
                            val saved = scheduler.setReminderEnabled(selectedMedication, enabled)
                            remindersEnabled = statusStore.getReminderEnabled(selectedMedication.id) ?: true
                            if (saved && enabled) requestNotificationPermissionIfNeeded()
                            if (!saved) message = "Could not update reminder settings or alarms."
                        }
                    )
                }

                Text(
                    text = if (!remindersEnabled) {
                        "Reminders are off"
                    } else if (nextDose != null) {
                        "Next Dose: " + nextDose.scheduledAt.format(
                            DateTimeFormatter.ofPattern("MMM d, h:mm a")
                        )
                    } else {
                        "Next Dose: Not scheduled"
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                if (nextReminder != null) {
                    Text(
                        text = "Next reminder: " + nextReminder.format(DateTimeFormatter.ofPattern("MMM d, h:mm a")),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                if (remindersEnabled && !notificationPermissionGranted &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    TextButton(
                        onClick = { requestNotificationPermissionIfNeeded() },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text("Allow Android Notifications")
                    }
                }

                if (remindersEnabled && !exactAlarmAvailable) {
                    TextButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { exactAlarmSettingsLauncher.launch(intent) }
                                    .onFailure {
                                        message = "Open Android Settings to allow exact alarms " +
                                                "for MedClock, if available."
                                    }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text("Allow On-Time Alarms")
                    }
                    Text(
                        "Exact alarm access is off. Android may delay reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = {
                        supplyInput = selectedMedication.supplyQuantity?.toString() ?: ""
                        editingSupply = true
                    }) {
                        Text("Update Supply")
                    }
                    Button(onClick = { editingSchedule = true }) {
                        Text(if (selectedMedication.doseTimes.isEmpty()) "Set Schedule" else "Edit Schedule")
                    }
                }

                TextButton(
                    onClick = {
                        editErrors = emptyMap()
                        editingDetails = true
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text("Edit Medication Details")
                }

                TextButton(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text("Delete Medication")
                }

            }
        }
    }

    if (showDeleteDialog && selectedMedication != null) {
        DeleteMedicationConfirmationDialog(
            medicationName = selectedMedication.name,
            onConfirm = {
                val deleted = scheduler.deleteMedicationWithReminders(selectedMedication)
                showDeleteDialog = false
                if (deleted) {
                    medications = store.getMedications()
                    selectedMedicationId = null
                    editingSupply = false
                    editingSchedule = false
                    editingDetails = false
                } else {
                    message = "Could not delete this medication."
                }
            },
            onCancel = { showDeleteDialog = false }
        )
    }

    if (message != null) {
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("MedClock") },
            text = { Text(message.orEmpty()) },
            confirmButton = {
                TextButton(onClick = { message = null }) { Text("OK") }
            }
        )
    }

}

// Accept the saved numeric strength and unit, including older strings like 500mg.
// Do not guess a missing unit or a missing quantity.
private fun splitMedicationDosage(value: String): Pair<String, String> {
    val text = value.trim()
    val match = Regex("""^([0-9]+(?:\.[0-9]+)?|\.[0-9]+)\s*(.*)$""")
        .matchEntire(text) ?: return text to ""
    val amount = match.groupValues[1]
    val unit = normalizeDosageUnit(match.groupValues[2]).orEmpty()
    return amount to unit
}

@Composable
private fun ValidatedAddMedicationScreen(
    onSave: (String, String, String, String) -> Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var dosageUnit by rememberSaveable { mutableStateOf("") }
    var supplyUnit by rememberSaveable { mutableStateOf("") }
    var unitMenuOpen by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saveError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Add a new medication", style = MaterialTheme.typography.headlineSmall)
        MedicationFormFields(
            name = name,
            onNameChange = { name = it; errors = errors - "name"; saveError = null },
            dosage = amount,
            onDosageChange = { amount = it; errors = errors - "dosage"; saveError = null },
            dosageUnit = dosageUnit,
            onDosageUnitChange = { dosageUnit = it; errors = errors - "dosageUnit"; saveError = null },
            errors = errors
        )

        Text("Supply unit", style = MaterialTheme.typography.titleSmall)
        Text(
            "Choose how your stock and daily dose quantities are measured. This may differ from the medication strength unit.",
            style = MaterialTheme.typography.bodySmall
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { unitMenuOpen = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(supplyUnit.ifBlank { "Select supply unit" }) }
            DropdownMenu(expanded = unitMenuOpen, onDismissRequest = { unitMenuOpen = false }) {
                DOSAGE_UNITS.forEach { unit ->
                    DropdownMenuItem(
                        text = { Text(unit) },
                        onClick = {
                            supplyUnit = unit
                            errors = errors - "supplyUnit"
                            saveError = null
                            unitMenuOpen = false
                        }
                    )
                }
            }
        }
        errors["supplyUnit"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val validation = MedicationInputValidator.validate(name, amount, dosageUnit).toMutableMap()
                    if (normalizeDosageUnit(supplyUnit) == null) validation["supplyUnit"] = "Choose a supply unit."
                    errors = validation
                    saveError = null
                    if (validation.isEmpty() && !onSave(name, amount, dosageUnit, supplyUnit)) {
                        saveError = "Could not save this medication. Try again."
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("Save") }
        }
    }
}
