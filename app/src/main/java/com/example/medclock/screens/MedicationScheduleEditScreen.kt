package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

private data class DoseDraft(val time: String = "", val quantity: String = "")

@Composable
fun MedicationScheduleEditScreen(
    medication: SavedMedication,
    onSave: (List<DailyMedicationDose>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val drafts = remember(medication.id, medication.doseTimes, medication.doseQuantities) {
        mutableStateListOf<DoseDraft>().apply {
            if (medication.doseTimes.isEmpty()) add(DoseDraft())
            else medication.doseTimes.forEach { time ->
                add(DoseDraft(time, medication.doseQuantities[time]?.toString().orEmpty()))
            }
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    val quantities = drafts.map { it.quantity.trim().toDoubleOrNull() }
    val total = if (quantities.isNotEmpty() && quantities.all { it != null && it.isFinite() && it > 0 }) {
        quantities.filterNotNull().sum().takeIf { it.isFinite() }
    } else null

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Daily Schedule", style = MaterialTheme.typography.headlineMedium)
        Text("${medication.name} — ${medication.dosage}", style = MaterialTheme.typography.titleMedium)
        Text("Use your prescribed dose instructions.")
        drafts.forEachIndexed { index, draft ->
            MedSectionCard("Dose ${index + 1}", MedSymbol.Clock) {
                ReminderTimeField(
                    currentTime = draft.time,
                    onTimeSelected = { time -> drafts[index] = drafts[index].copy(time = time); error = null },
                    label = "Dose time",
                    testTag = "doseTime$index"
                )
                OutlinedTextField(
                    value = draft.quantity,
                    onValueChange = { drafts[index] = drafts[index].copy(quantity = it); error = null },
                    label = { Text("Quantity (${medication.supplyUnit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = { drafts.removeAt(index); error = null },
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove Dose") }
            }
        }
        OutlinedButton(
            onClick = { drafts.add(DoseDraft()); error = null },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            MedClockIcon(MedSymbol.Add)
            Spacer(Modifier.width(8.dp))
            Text("Add Dose")
        }
        Surface(color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Total daily quantity", style = MaterialTheme.typography.titleMedium)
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
                    if (effectiveTimes.distinct().size != effectiveTimes.size) errors.add("The schedule overlaps existing reminder times. Change the reminder times first.")
                    if (errors.isNotEmpty()) error = errors.joinToString("\n")
                    else onSave(drafts.map { DailyMedicationDose(it.time.trim(), it.quantity.trim().toDouble(), medication.supplyUnit) })
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Save Schedule") }
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Cancel") }
        }
    }
}

@Composable
fun MedicationReminderTimesScreen(
    medication: SavedMedication,
    onSave: (Map<String, String>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val times = remember(medication.id, medication.doseTimes, medication.reminderOverrides) {
        mutableStateMapOf<String, String>().apply {
            medication.doseTimes.forEach { put(it, medication.reminderTimeFor(it)) }
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Reminder Times", style = MaterialTheme.typography.headlineMedium)
        Text(medication.name, style = MaterialTheme.typography.titleMedium)
        Text("Dose times stay unchanged.")
        medication.doseTimes.forEachIndexed { index, doseTime ->
            MedSectionCard("Dose: $doseTime", MedSymbol.Bell) {
                ReminderTimeField(
                    currentTime = times[doseTime].orEmpty(),
                    onTimeSelected = { times[doseTime] = it; error = null },
                    testTag = "alertTime$index"
                )
                TextButton(
                    onClick = { times[doseTime] = doseTime; error = null },
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
                ) { Text("Use dose time") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = medication.doseTimes.isNotEmpty(),
                onClick = {
                    val values = times.values.toList()
                    val pattern = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
                    if (values.any { !pattern.matches(it) }) error = "Choose valid reminder times."
                    else if (values.distinct().size != values.size) error = "Reminder times must not repeat."
                    else onSave(times.toMap())
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Save Reminders") }
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Cancel") }
        }
    }
}
