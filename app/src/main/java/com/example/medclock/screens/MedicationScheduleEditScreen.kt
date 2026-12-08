package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Daily Medication Schedule", style = MaterialTheme.typography.headlineSmall)
        Text("${medication.name} — ${medication.dosage}")
        Text("Enter the dose times and quantities from your existing instructions. Quantities must use ${medication.supplyUnit}.")
        drafts.forEachIndexed { index, draft ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dose ${index + 1}", style = MaterialTheme.typography.titleMedium)
                    ReminderTimeField(
                        currentTime = draft.time,
                        onTimeSelected = { time -> drafts[index] = drafts[index].copy(time = time); error = null },
                        label = "Dose time",
                        testTag = "doseTime$index"
                    )
                    OutlinedTextField(
                        value = draft.quantity,
                        onValueChange = { drafts[index] = drafts[index].copy(quantity = it); error = null },
                        label = { Text("Dose quantity (${medication.supplyUnit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { drafts.removeAt(index); error = null }) { Text("Remove Dose") }
                }
            }
        }
        OutlinedButton(onClick = { drafts.add(DoseDraft()); error = null }) { Text("+ Add Dose") }
        Text(total?.let { "Total daily quantity: $it ${medication.supplyUnit}" } ?: "Total daily quantity: Not recorded")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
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
                modifier = Modifier.weight(1f)
            ) { Text("Save Schedule") }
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
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Medication Reminder Times", style = MaterialTheme.typography.headlineSmall)
        Text(medication.name)
        Text("Adjust alert times without changing the recorded dose schedule.")
        medication.doseTimes.forEachIndexed { index, doseTime ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Scheduled dose: $doseTime")
                    ReminderTimeField(
                        currentTime = times[doseTime].orEmpty(),
                        onTimeSelected = { times[doseTime] = it; error = null },
                        testTag = "alertTime$index"
                    )
                    TextButton(onClick = { times[doseTime] = doseTime; error = null }) { Text("Use dose time") }
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                enabled = medication.doseTimes.isNotEmpty(),
                onClick = {
                    val values = times.values.toList()
                    val pattern = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
                    if (values.any { !pattern.matches(it) }) error = "Choose valid reminder times."
                    else if (values.distinct().size != values.size) error = "Reminder times must not repeat."
                    else onSave(times.toMap())
                },
                modifier = Modifier.weight(1f)
            ) { Text("Save Reminders") }
        }
    }
}
