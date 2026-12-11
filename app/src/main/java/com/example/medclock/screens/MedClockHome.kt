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
import com.example.medclock.ui.theme.*
import com.example.medclock.data.DOSAGE_UNITS
import com.example.medclock.data.MedicationInputValidator
import com.example.medclock.data.normalizeDosageUnit
import com.example.medclock.data.MedClockDemoMedicationStore
import com.example.medclock.data.MedicationReminderStatusStore
import com.example.medclock.reminders.MedicationReminderScheduler
import com.example.medclock.schedule.DemoMedicationScheduleSource
import com.example.medclock.schedule.UpcomingDoseFinder
import com.example.medclock.supply.projectRemainingSupply
import com.example.medclock.supply.estimateRefill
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

    val screenKey = when {
        addingMedication -> "add"
        selectedMedication == null -> "list"
        editingDetails -> "edit:${selectedMedication.id}"
        editingSchedule -> "schedule:${selectedMedication.id}"
        editingReminderTimes -> "reminders:${selectedMedication.id}"
        editingSupply -> "supply:${selectedMedication.id}"
        else -> "details:${selectedMedication.id}"
    }
    val screenModifier = modifier.medClockScreenTransition(screenKey)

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
                modifier = screenModifier
            )
        }

        // SCREEN 1: List of saved medications.
        selectedMedication == null -> {
            Column(modifier = screenModifier.fillMaxSize()) {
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
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    Button(
                        onClick = { addingMedication = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 56.dp)
                    ) {
                        MedClockIcon(MedSymbol.Add, Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add Medication")
                    }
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
                modifier = screenModifier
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
                modifier = screenModifier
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
                modifier = screenModifier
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
                modifier = screenModifier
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

            Column(
                modifier = screenModifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = {
                        selectedMedicationId = null
                        editingSupply = false
                        editingSchedule = false
                    }
                ) {
                    MedClockIcon(MedSymbol.Back, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Back")
                }

                MedicationDetailsScreen(
                    medicationName = selectedMedication.name,
                    dosage = selectedMedication.dosage,
                    schedule = selectedMedication.doseTimes.joinToString("\n") { time ->
                        val amount = selectedMedication.doseQuantities[time]
                        val displayTime = runCatching { LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a")) }.getOrDefault(time)
                        if (amount == null) displayTime else "$displayTime — ${formatSupplyQuantity(amount)} ${selectedMedication.supplyUnit}"
                    }.ifBlank { "Schedule not set" },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = selectedMedication.dailyDoseTotal?.let {
                            "Daily total: ${formatSupplyQuantity(it)} ${selectedMedication.supplyUnit}"
                        } ?: "Daily total: Not recorded"
                    )

                    Button(onClick = { editingSchedule = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(if (selectedMedication.doseTimes.isEmpty()) "Set Schedule" else "Edit Schedule")
                    }
                }

                val projectedSupply = projectRemainingSupply(
                    recordedSupply = selectedMedication.supplyQuantity,
                    stockUpdatedAtMillis = selectedMedication.stockUpdatedAtMillis,
                    doseTimes = selectedMedication.doseTimes,
                    doseQuantities = selectedMedication.doseQuantities,
                    nowMillis = nowMillis
                )
                val refillEstimate = estimateRefill(
                    recordedSupply = selectedMedication.supplyQuantity,
                    dailyConsumption = selectedMedication.dailyDoseTotal,
                    projectedSupply = projectedSupply,
                    today = localNow.toLocalDate()
                )
                MedSectionCard("Medication supply", MedSymbol.Stock) {
                    selectedMedication.supplyQuantity?.let {
                        Text("Recorded: ${formatSupplyQuantity(it)} ${selectedMedication.supplyUnit}")
                    }
                    RemainingSupplyText(
                        remainingQuantity = projectedSupply,
                        unit = selectedMedication.supplyUnit,
                        notRecordedText = if (selectedMedication.supplyQuantity == null) "Not recorded"
                        else "Set a complete daily schedule"
                    )
                    if (projectedSupply != null) {
                        Text(
                            "Estimate assumes doses were taken as scheduled. Check actual stock after schedule changes.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    selectedMedication.stockUpdatedAtMillis?.let { timestamp ->
                        Text(
                            text = "Updated: " + DateFormat.getDateTimeInstance()
                                .format(Date(timestamp))
                        )
                    }

                    HorizontalDivider()
                    EstimatedRefillDateField(
                        value = refillEstimate.displayDate(),
                        remainingDays = refillEstimate.remainingDays,
                        missingInformation = refillEstimate.missingInformation
                    )

                    OutlinedButton(onClick = {
                        supplyInput = selectedMedication.supplyQuantity?.toString() ?: ""
                        editingSupply = true
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Update Supply") }
                }

                MedSectionCard("Reminders", MedSymbol.Bell) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (remindersEnabled) "On" else "Off", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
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

                    if (remindersEnabled) {
                        Text("Next dose: " + (nextDose?.scheduledAt?.format(
                            DateTimeFormatter.ofPattern("MMM d, h:mm a")
                        ) ?: "Not scheduled"))
                    }

                    if (nextReminder != null) {
                        Text(
                            text = "Next reminder: " + nextReminder.format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
                        )
                    }

                    if (remindersEnabled && !notificationPermissionGranted &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        TextButton(
                            onClick = { requestNotificationPermissionIfNeeded() }
                        ) {
                            Text("Allow Notifications")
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
                            }
                        ) {
                            Text("Allow Exact Alarms")
                        }
                        Text(
                            "Without exact alarms, alerts may be late.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (selectedMedication.doseTimes.isNotEmpty()) {
                        Text(
                            text = "Alert times: " + selectedMedication.doseTimes.joinToString(", ") {
                                val time = selectedMedication.reminderTimeFor(it)
                                runCatching { LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a")) }.getOrDefault(time)
                            }
                        )
                        OutlinedButton(onClick = { editingReminderTimes = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text("Change Alert Times")
                        }
                    }

                }

                MedSectionCard("Manage medication", MedSymbol.Edit) {
                    OutlinedButton(onClick = {
                        editErrors = emptyMap()
                        editingDetails = true
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Edit Medication") }
                    TextButton(onClick = { showDeleteDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Delete Medication") }
                }
                Spacer(Modifier.height(8.dp))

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
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Add Medication", style = MaterialTheme.typography.headlineMedium)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MedicationFormFields(
                name = name,
                onNameChange = { name = it; errors = errors - "name"; saveError = null },
                dosage = amount,
                onDosageChange = { amount = it; errors = errors - "dosage"; saveError = null },
                dosageUnit = dosageUnit,
                onDosageUnitChange = { dosageUnit = it; errors = errors - "dosageUnit"; saveError = null },
                errors = errors
            )
        }

        MedSectionCard("Supply unit", MedSymbol.Stock) {
            Text(
                "Unit you count, e.g. tablets or mL.",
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
        }
        saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Cancel") }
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
                modifier = Modifier.weight(1f).heightIn(min = 56.dp)
            ) { Text("Save") }
        }
    }
}
