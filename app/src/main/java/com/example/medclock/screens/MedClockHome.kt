package com.example.medclock.screens
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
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
import com.example.medclock.data.MedicationInputValidator
import com.example.medclock.data.normalizeStrengthUnit
import com.example.medclock.data.strengthFormError
import com.example.medclock.data.normalizeDosageUnit
import com.example.medclock.history.DoseResponseController
import com.example.medclock.data.MedicationStore
import com.example.medclock.data.MedicationReminderStatusStore
import com.example.medclock.reminders.MedicationReminderScheduler
import com.example.medclock.supply.projectMedicationSupply
import com.example.medclock.supply.medicationRefillEstimate
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.weekdayDescription
import com.example.medclock.supply.LowSupplyCoordinator
import com.example.medclock.supply.projectedSupplyCheck
import com.example.medclock.supply.SupplyCheckResult
import com.example.medclock.supply.SupplyCalculator
import com.example.medclock.supply.formatSupplyQuantity
import com.example.medclock.supply.buildSupplySummary
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZonedDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MedClockHome(modifier: Modifier = Modifier, reminderSettingsRevision: Int = 0) {
    val context = LocalContext.current
    val store = remember(context) { MedicationStore(context) }
    val statusStore = remember(context) { MedicationReminderStatusStore(context) }
    val scheduler = remember(context) { MedicationReminderScheduler(context) }
    val responses = remember(context) { DoseResponseController(context) }
    var doseRecords by remember(responses) { mutableStateOf(responses.records()) }

    var medications by remember(store) { mutableStateOf(store.getMedications()) }
    var selectedMedicationId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSupply by remember { mutableStateOf(false) }
    var editingDetails by rememberSaveable { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf(false) }
    var addingMedication by rememberSaveable { mutableStateOf(false) }
    var editErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var supplyInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            // Retry a low-supply warning that could not be posted before permission was granted.
            runCatching { LowSupplyCoordinator(context).refresh() }
                .onFailure { Log.w("MedClock", "Could not refresh low-supply reminders after permission grant", it) }
        } else {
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
        }
    }

    // Re-arm reminders previously saved before this screen was connected.
    LaunchedEffect(scheduler) {
        scheduler.restoreAllReminders()
        medications = store.getMedications()
    }

    val selectedMedication = medications.firstOrNull { it.id == selectedMedicationId }

    // Refresh time-dependent information on the list and details screens.
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(selectedMedicationId) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            responses.reconcileDue(nowMillis)
            doseRecords = responses.records()
            delay(15_000L)
        }
    }
    // Settings edits the same persisted records; reload without discarding form drafts.
    LaunchedEffect(reminderSettingsRevision) {
        medications = store.getMedications()
        nowMillis = System.currentTimeMillis()
    }

    BackHandler(enabled = addingMedication || selectedMedication != null) {
        when {
            addingMedication -> addingMedication = false
            editingDetails -> { editingDetails = false; editErrors = emptyMap() }
            editingSchedule -> editingSchedule = false
            editingSupply -> editingSupply = false
            else -> selectedMedicationId = null
        }
    }

    val screenKey = when {
        addingMedication -> "add"
        selectedMedication == null -> "list"
        editingDetails -> "edit:${selectedMedication.id}"
        editingSchedule -> "schedule:${selectedMedication.id}"
        editingSupply -> "supply:${selectedMedication.id}"
        else -> "details:${selectedMedication.id}"
    }
    val screenModifier = modifier.medClockScreenTransition(screenKey)

    when {
        addingMedication -> {
            MedicationSetupScreen(
                onSave = { setup ->
                    val saved = store.addConfiguredMedication(setup)
                    if (saved != null) {
                        medications = store.getMedications()
                        nowMillis = System.currentTimeMillis()
                        addingMedication = false
                        if (setup.remindersEnabled && saved.doseTimes.isNotEmpty()) {
                            val scheduled = runCatching { scheduler.scheduleMedication(saved) }.getOrDefault(false)
                            if (!scheduled) {
                                message = "Medication saved, but some reminders could not be scheduled. Check notification access in Settings."
                            }
                            requestNotificationPermissionIfNeeded()
                        }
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
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    remindersEnabledById = medications.associate { medication ->
                        medication.id to (statusStore.getReminderEnabled(medication.id) ?: true)
                    },
                    now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault()),
                    doseRecords = doseRecords,
                    onRecordMissedResponse = { doseId, taken ->
                        val saved = responses.recordMissedResponse(doseId, taken)
                        doseRecords = responses.records()
                        if (!saved) message = "This dose may already have a response, or could not be saved. Check History."
                    }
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
            // Reuse the validated edit form for the selected record.
            // Existing invalid legacy text is kept visible until the user corrects it.
            val parts = remember(selectedMedication.dosage) {
                splitMedicationDosage(selectedMedication.dosage)
            }
            EditMedicationDetailsScreen(
                currentName = selectedMedication.name,
                currentDosage = parts.first,
                currentDosageUnit = parts.second,
                currentSupplyUnit = selectedMedication.supplyUnit,
                errors = editErrors,
                onSave = { name, amount, unit ->
                    editErrors = MedicationInputValidator.validate(name, amount, unit).toMutableMap().apply {
                        strengthFormError(selectedMedication.supplyUnit, unit)?.let { put("dosageUnit", it) }
                    }
                    if (editErrors.isEmpty()) {
                        if (store.updateValidatedMedicationDetails(selectedMedication.id, name, amount, unit)) {
                            medications = store.getMedications()
                            nowMillis = System.currentTimeMillis()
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
                onSave = { updatedDoses, weekdays ->
                    val saved = store.updateDailySchedule(selectedMedication.id, updatedDoses, weekdays)
                    if (saved) {
                        val updated = store.getMedications()
                            .first { it.id == selectedMedication.id }
                        val alarmsUpdated = scheduler.rescheduleMedication(
                            oldMedication = selectedMedication,
                            updatedMedication = updated
                        )
                        medications = store.getMedications()
                        nowMillis = System.currentTimeMillis()
                        editingSchedule = false
                        if (!alarmsUpdated) {
                            message = "Dose times were saved, but one or more reminders " +
                                    "could not be scheduled. Check notification access in Settings."
                        } else if (statusStore.getReminderEnabled(updated.id) != false && updated.doseTimes.isNotEmpty()) {
                            requestNotificationPermissionIfNeeded()
                        }
                    } else {
                        message = "Could not save the schedule. Check dose quantities, units and duplicate notification times."
                    }
                },
                onCancel = { editingSchedule = false },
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
                        nowMillis = System.currentTimeMillis()
                        editingSupply = false
                        val updated = medications.firstOrNull { it.id == selectedMedication.id }
                        val check = updated?.let { projectedSupplyCheck(it, System.currentTimeMillis()) }
                        if (check is SupplyCheckResult.Ready &&
                            check.daysLeft <= SupplyCalculator.LOW_SUPPLY_THRESHOLD_DAYS) {
                            requestNotificationPermissionIfNeeded()
                        }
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
            val remindersEnabled = statusStore.getReminderEnabled(selectedMedication.id) ?: true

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
                    Text(weekdayDescription(selectedMedication.weekdays))
                    val totalLabel = if (selectedMedication.weekdays == EVERY_WEEKDAY) "Daily total" else "Total per scheduled day"
                    Text(text = selectedMedication.dailyDoseTotal?.let {
                        "$totalLabel: ${formatSupplyQuantity(it)} ${selectedMedication.supplyUnit}"
                    } ?: "$totalLabel: Not recorded")

                    Button(onClick = { editingSchedule = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(if (selectedMedication.doseTimes.isEmpty()) "Set Schedule" else "Edit Schedule")
                    }

                    // Normal schedules need no second time or notification controls.
                    if (!remindersEnabled) {
                        Text("Notifications off", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (selectedMedication.reminderOverrides.isNotEmpty()) {
                        Text("Previous notification settings need to be restored. Reopen MedClock to try again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                }

                if (strengthFormError(selectedMedication.supplyUnit, splitMedicationDosage(selectedMedication.dosage).second) != null) {
                    Text("Check medication strength and form in Edit Medication.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                val projectedSupply = projectMedicationSupply(selectedMedication, nowMillis)
                val refillEstimate = medicationRefillEstimate(selectedMedication, projectedSupply, nowMillis)
                MedicationSupplySummaryCard(
                    summary = buildSupplySummary(
                        recordedSupply = selectedMedication.supplyQuantity,
                        projectedSupply = projectedSupply,
                        unit = selectedMedication.supplyUnit,
                        refill = refillEstimate,
                        updatedAtMillis = selectedMedication.stockUpdatedAtMillis
                    ),
                    onUpdateSupply = {
                        supplyInput = selectedMedication.supplyQuantity?.toString() ?: ""
                        editingSupply = true
                    }
                )



                MedSectionCard("Manage medication", MedSymbol.Medication) {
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
    val unit = normalizeStrengthUnit(match.groupValues[2]) ?: match.groupValues[2].trim()
    return amount to unit
}
