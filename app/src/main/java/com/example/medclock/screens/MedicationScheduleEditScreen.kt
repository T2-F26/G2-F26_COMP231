package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.validWeekdays
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSectionCard
import com.example.medclock.ui.theme.MedSymbol
import com.example.medclock.data.DailyMedicationDose
import com.example.medclock.data.SavedMedication
import com.example.medclock.reminders.ReminderTimeField
import com.example.medclock.schedule.ScheduleValidator

private data class DoseDraft(val id: Int, val time: String = "", val quantity: String = "")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MedicationScheduleEditScreen(
    medication: SavedMedication,
    onSave: (List<DailyMedicationDose>, Set<Int>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val drafts = remember(medication.id, medication.doseTimes, medication.doseQuantities) {
        mutableStateListOf<DoseDraft>().apply {
            if (medication.doseTimes.isEmpty()) add(DoseDraft(0))
            else medication.doseTimes.forEachIndexed { index, time ->
                add(DoseDraft(index, time, medication.doseQuantities[time]?.toString().orEmpty()))
            }
        }
    }
    var nextId by remember(medication.id) { mutableIntStateOf(drafts.size) }
    val advance = rememberEntryAdvance()
    val timeTargets = drafts.map { draft -> key(draft.id) { remember { BringIntoViewRequester() } } }
    val addDoseTarget = remember { BringIntoViewRequester() }
    var revealDose by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(revealDose) {
        val index = drafts.indexOfFirst { it.id == revealDose }
        if (index >= 0) {
            withFrameNanos { }
            timeTargets[index].bringIntoView()
            revealDose = null
        }
    }
    var selectedDays by rememberSaveable(medication.id) { mutableStateOf(ArrayList(medication.weekdays.sorted())) }
    var error by remember { mutableStateOf<String?>(null) }
    val quantities = drafts.map { it.quantity.trim().toDoubleOrNull() }
    val total = if (quantities.isNotEmpty() && quantities.all { it != null && it.isFinite() && it > 0 }) {
        quantities.filterNotNull().sum().takeIf { it.isFinite() }
    } else null

    Column(
        modifier = modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Medication Schedule", style = MaterialTheme.typography.headlineMedium)
        MedicationWeekdayPicker(selectedDays.toSet()) { selectedDays = ArrayList(it.sorted()); error = null }
        Text("${medication.name} — ${medication.dosage}", style = MaterialTheme.typography.titleMedium)
        drafts.forEachIndexed { index, draft -> key(draft.id) {
            val quantityFocus = remember { FocusRequester() }
            var focusQuantity by remember { mutableStateOf(false) }
            LaunchedEffect(focusQuantity) {
                if (focusQuantity) {
                    focusNextEntry(quantityFocus)
                    focusQuantity = false
                }
            }
            MedSectionCard("Dose ${index + 1}", MedSymbol.Clock) {
                ReminderTimeField(
                    currentTime = draft.time,
                    onTimeSelected = { time ->
                        drafts[index] = drafts[index].copy(time = time); error = null
                        focusQuantity = true
                    },
                    modifier = Modifier.bringIntoViewRequester(timeTargets[index]),
                    label = "Dose time",
                    testTag = "doseTime$index", showLabel = false
                )
                OutlinedTextField(
                    value = draft.quantity,
                    onValueChange = { drafts[index] = drafts[index].copy(quantity = it); error = null },
                    label = { Text(doseQuantityLabel(medication.supplyUnit)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal,
                        imeAction = if (index < drafts.lastIndex) ImeAction.Next else ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onNext = { advance(timeTargets.getOrElse(index + 1) { addDoseTarget }) },
                        onDone = { advance(addDoseTarget) }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(quantityFocus).testTag("doseQuantity$index")
                )
                TextButton(
                    onClick = { drafts.removeAt(index); error = null },
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove Dose") }
            }
        } }
        OutlinedButton(
            onClick = {
                val id = nextId++
                drafts.add(DoseDraft(id)); error = null; revealDose = id
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).bringIntoViewRequester(addDoseTarget).testTag("addMedicationDose")
        ) {
            MedClockIcon(MedSymbol.Add)
            Spacer(Modifier.width(8.dp))
            Text(if (drafts.isEmpty()) "Add Dose" else "Add Another Dose")
        }
        Surface(color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (selectedDays.toSet() == EVERY_WEEKDAY) "Total daily quantity" else "Total per scheduled day", style = MaterialTheme.typography.titleMedium)
                Text(total?.let { "${if (it % 1.0 == 0.0 && it < Long.MAX_VALUE.toDouble()) it.toLong().toString() else it.toString()} ${medication.supplyUnit}" } ?: "Not recorded",
                    style = MaterialTheme.typography.headlineSmall)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val times = drafts.map { it.time.trim() }
                    val errors = mutableListOf<String>()
                    if (!validWeekdays(selectedDays.toSet())) errors.add("Select at least one day.")
                    if (times.isEmpty()) errors.add("Add at least one dose.")
                    if (times.distinct().size != times.size) errors.add("Dose times must not repeat.")
                    drafts.forEachIndexed { index, draft ->
                        val amount = draft.quantity.trim().toDoubleOrNull()
                        val result = ScheduleValidator.validate(listOf(draft.time), amount, medication.supplyUnit, medication.supplyUnit)
                        result.errors.forEach { errors.add("Dose ${index + 1}: $it") }
                        if (amount != null && !amount.isFinite()) errors.add("Dose ${index + 1}: enter a finite quantity.")
                    }
                    if (total == null && errors.isEmpty()) errors.add("Enter valid positive quantities.")
                    val effectiveTimes = times.map { medication.reminderTimeFor(it) }
                    if (effectiveTimes.distinct().size != effectiveTimes.size) errors.add("The schedule overlaps old notification times. Reopen MedClock before editing.")
                    if (errors.isNotEmpty()) error = errors.joinToString("\n")
                    else onSave(drafts.map { DailyMedicationDose(it.time.trim(), it.quantity.trim().toDouble(), medication.supplyUnit) }, selectedDays.toSet())
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Save Schedule") }
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Cancel") }
        }
    }
}
