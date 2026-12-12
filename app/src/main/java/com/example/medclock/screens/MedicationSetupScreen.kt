package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.medclock.data.*
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.reminders.ReminderTimeField
import com.example.medclock.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MedicationSetupScreen(
    onSave: (MedicationSetup) -> Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var dosageUnit by rememberSaveable { mutableStateOf("") }
    var supplyUnit by rememberSaveable { mutableStateOf("") }
    var supply by rememberSaveable { mutableStateOf("") }
    // Strings are bundle-saveable; a stable key keeps time-picker state attached to each row.
    var doseIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var times by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var quantities by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var nextId by rememberSaveable { mutableIntStateOf(0) }
    var selectedDays by rememberSaveable { mutableStateOf(ArrayList(EVERY_WEEKDAY.sorted())) }
    var pendingForm by rememberSaveable { mutableStateOf<String?>(null) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val advance = rememberEntryAdvance()
    val formTarget = remember { BringIntoViewRequester() }
    val strengthFocus = remember { FocusRequester() }
    val unitTarget = remember { BringIntoViewRequester() }
    val supplyTarget = remember { BringIntoViewRequester() }
    val scheduleTarget = remember { BringIntoViewRequester() }
    val addDoseTarget = remember { BringIntoViewRequester() }
    val timeTargets = doseIds.map { id -> key(id) { remember { BringIntoViewRequester() } } }
    var revealDose by remember { mutableStateOf<String?>(null) }
    var focusStrength by remember { mutableStateOf(false) }
    LaunchedEffect(focusStrength) {
        if (focusStrength) {
            focusNextEntry(strengthFocus)
            focusStrength = false
        }
    }
    LaunchedEffect(revealDose) {
        val index = doseIds.indexOf(revealDose)
        if (index >= 0) {
            withFrameNanos { }
            timeTargets[index].bringIntoView()
            revealDose = null
        }
    }

    fun clearErrors() { errors = emptyMap(); saveError = null }
    fun replace(values: ArrayList<String>, index: Int, value: String): ArrayList<String> =
        ArrayList(values).apply { this[index] = value }
    fun remove(values: ArrayList<String>, index: Int): ArrayList<String> =
        ArrayList(values).apply { removeAt(index) }

    fun applyForm(newUnit: String, resetQuantities: Boolean) {
        if (supplyUnit != newUnit) {
            // Do not reinterpret an entered strength as a different form or concentration.
            amount = ""
            dosageUnit = ""
        }
        supplyUnit = newUnit
        if (resetQuantities) {
            supply = ""
            quantities = ArrayList(quantities.map { "" })
        }
        clearErrors()
        focusStrength = true
    }

    pendingForm?.let { newUnit ->
        AlertDialog(
            onDismissRequest = { pendingForm = null },
            title = { Text("Change medication form?") },
            text = { Text("Changing medication form clears entered strength, supply and per-dose quantities. Schedule times will be kept.") },
            confirmButton = {
                TextButton(onClick = {
                    applyForm(newUnit, resetQuantities = true)
                    pendingForm = null
                }, modifier = Modifier.testTag("confirmMedicationFormChange")) { Text("Change form") }
            },
            dismissButton = { TextButton(onClick = { pendingForm = null }) { Text("Cancel") } }
        )
    }

    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Add Medication", style = MaterialTheme.typography.headlineMedium)
        MedicationFormFields(name = name, onNameChange = { name = it; clearErrors() },
            dosage = amount, onDosageChange = { amount = it; clearErrors() }, dosageUnit = dosageUnit,
            onDosageUnitChange = { dosageUnit = it; clearErrors(); advance(supplyTarget) }, errors = errors,
            onNameNext = { advance(formTarget) },
            onStrengthNext = { advance(unitTarget) },
            strengthModifier = Modifier.focusRequester(strengthFocus),
            strengthUnitModifier = Modifier.bringIntoViewRequester(unitTarget),
            strengthUnits = strengthUnitsForForm(supplyUnit),
            formContent = {
                DosageUnitDropdown(
                    modifier = Modifier.bringIntoViewRequester(formTarget),
                    selectedUnit = supplyUnit,
                    onUnitSelected = { unit ->
                        if (unit != supplyUnit) {
                            if (requiresQuantityReset(supplyUnit, unit, supply, quantities) || amount.isNotBlank()) pendingForm = unit
                            else applyForm(unit, resetQuantities = false)
                        }
                    },
                    units = MEDICATION_FORMS.map { it.unit },
                    fieldLabel = "Medication form",
                    displayUnit = ::medicationFormLabel,
                    error = errors["supplyUnit"],
                    testTag = "setupMedicationForm"
                )
            })
        Text("Use the strength on your medication label.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        MedSectionCard("Medication Supply", MedSymbol.Stock) {
            val form = medicationFormForUnit(supplyUnit)
            Text(form?.supplyQuestion ?: "Choose your medication form above.", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(value = supply, onValueChange = { supply = it; clearErrors() },
                label = { Text(if (form != null) "Quantity (${form.unit})" else "Quantity") },
                enabled = form != null, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { advance(scheduleTarget) }),
                isError = errors.containsKey("supplyQuantity"),
                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(supplyTarget).testTag("setupSupplyQuantity"))
            Text("Optional — used for refill reminders.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            errors["supplyQuantity"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }

        MedSectionCard("Medication Schedule", MedSymbol.Clock) {
            Column(Modifier.fillMaxWidth().bringIntoViewRequester(scheduleTarget),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MedicationWeekdayPicker(selectedDays.toSet()) { selectedDays = ArrayList(it.sorted()); clearErrors() }
            }
            errors["weekdays"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            times.forEachIndexed { index, time -> key(doseIds[index]) {
                if (index > 0) HorizontalDivider()
                Text("Dose ${index + 1}", style = MaterialTheme.typography.titleMedium)
                val quantityFocus = remember { FocusRequester() }
                var focusQuantity by remember { mutableStateOf(false) }
                LaunchedEffect(focusQuantity) {
                    if (focusQuantity) {
                        focusNextEntry(quantityFocus)
                        focusQuantity = false
                    }
                }
                ReminderTimeField(currentTime = time, onTimeSelected = {
                    times = replace(times, index, it); clearErrors()
                    if (medicationFormForUnit(supplyUnit) != null) focusQuantity = true
                }, modifier = Modifier.bringIntoViewRequester(timeTargets[index]),
                    label = "Dose time", testTag = "setupDoseTime$index", showLabel = false)
                OutlinedTextField(value = quantities[index], onValueChange = { quantities = replace(quantities, index, it); clearErrors() },
                    label = { Text(doseQuantityLabel(supplyUnit)) },
                    enabled = medicationFormForUnit(supplyUnit) != null, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal,
                        imeAction = if (index < times.lastIndex) ImeAction.Next else ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onNext = { advance(timeTargets.getOrElse(index + 1) { addDoseTarget }) },
                        onDone = { advance(addDoseTarget) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(quantityFocus).testTag("setupDoseQuantity$index"))
                errors["dose$index"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = {
                    doseIds = remove(doseIds, index); times = remove(times, index); quantities = remove(quantities, index); clearErrors()
                }, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Remove Dose") }
            } }
            OutlinedButton(onClick = {
                val id = (nextId++).toString()
                doseIds = ArrayList(doseIds + id); times = ArrayList(times + ""); quantities = ArrayList(quantities + ""); clearErrors()
                revealDose = id
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).bringIntoViewRequester(addDoseTarget).testTag("addMedicationDose")) {
                MedClockIcon(MedSymbol.Add); Spacer(Modifier.width(8.dp)); Text(if (times.isEmpty()) "Add Dose" else "Add Another Dose")
            }
            errors["schedule"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val setup = MedicationSetup(name, amount, dosageUnit, supplyUnit, supply,
                times.mapIndexed { i, time -> MedicationSetupDose(time, quantities[i]) }, true, selectedDays.toSet())
            errors = validateMedicationSetup(setup)
            saveError = null
            if (errors.isNotEmpty()) saveError = "Check the highlighted fields before saving."
            else if (!onSave(setup)) saveError = "Could not save this medication. Try again."
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Save Medication") }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Cancel") }
    }
}
