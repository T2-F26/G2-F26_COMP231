package com.example.medclock.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import com.example.medclock.history.DoseRecord
import com.example.medclock.history.latestUnansweredDoses
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.SavedMedication
import com.example.medclock.ui.theme.*
import com.example.medclock.schedule.MedicationReminderSchedule
import com.example.medclock.schedule.orderMedicationReminders
import com.example.medclock.schedule.formatMedicationReminder
import java.time.ZonedDateTime

@Composable
fun MedicationListScreen(
    medications: List<SavedMedication>,
    onMedicationSelected: (SavedMedication) -> Unit,
    modifier: Modifier = Modifier,
    remindersEnabledById: Map<String, Boolean> = emptyMap(),
    now: ZonedDateTime = ZonedDateTime.now(),
    doseRecords: List<DoseRecord> = emptyList(),
    onRecordMissedResponse: ((String, Boolean) -> Unit)? = null
) {
    val medicationById = medications.associateBy { it.id }
    val unanswered = if (onRecordMissedResponse != null)
        latestUnansweredDoses(doseRecords, medicationById.keys) else emptyMap()
    var confirmation by remember { mutableStateOf<Pair<DoseRecord, Boolean>?>(null) }
    confirmation?.let { (dose, taken) ->
        val label = if (taken) "Taken" else "Not Taken"
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text("Record $label?") },
            text = { Text("${dose.name}\nScheduled dose: ${formatMissedDoseTime(dose.scheduledTime, now.zone)}\n\nRecord what happened for this dose only. This is not an instruction to take medication.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmation = null
                    onRecordMissedResponse?.invoke(dose.id, taken)
                }) { Text("Confirm $label") }
            },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text("Cancel") } }
        )
    }
    val rows = orderMedicationReminders(medications.map { medication ->
        MedicationReminderSchedule(medication.id,
            medication.doseTimes.map { medication.reminderTimeFor(it) },
            medication.weekdays, remindersEnabledById[medication.id] ?: true)
    }, now)
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("My Medications", style = MaterialTheme.typography.headlineMedium)
        }
        if (medications.isEmpty()) {
            item {
                OutlinedCard(Modifier.fillMaxWidth(), colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        MedIconTile(MedSymbol.Medication)
                        Text("No medications yet", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            val upcoming = rows.filter { it.nextReminder != null }
            val other = rows.filter { it.nextReminder == null }
            if (upcoming.isNotEmpty()) item {
                Text("Upcoming reminders", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(upcoming, key = { it.medicationId }) { row ->
                val medication = medicationById.getValue(row.medicationId)
                MedicationReminderListCard(medication,
                    "Next reminder: ${formatMedicationReminder(requireNotNull(row.nextReminder), now)}",
                    onMedicationSelected, unanswered[row.medicationId], now.zone,
                    onMissedResponse = { dose, taken -> confirmation = dose to taken })
            }
            if (other.isNotEmpty()) item {
                Text(if (upcoming.isEmpty()) "Saved medications" else "Other medications",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(other, key = { it.medicationId }) { row ->
                MedicationReminderListCard(medicationById.getValue(row.medicationId),
                    if (!row.enabled) "Reminders off" else "No reminder scheduled",
                    onMedicationSelected, unanswered[row.medicationId], now.zone,
                    onMissedResponse = { dose, taken -> confirmation = dose to taken })
            }
        }
    }
}

@Composable
private fun MedicationReminderListCard(
    medication: SavedMedication,
    reminderText: String,
    onMedicationSelected: (SavedMedication) -> Unit,
    missedDose: DoseRecord?,
    zone: ZoneId,
    onMissedResponse: (DoseRecord, Boolean) -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().clickable { onMedicationSelected(medication) }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MedIconTile(MedSymbol.Medication, Modifier.size(44.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(medication.name, style = MaterialTheme.typography.titleMedium)
                Text(medication.dosage, style = MaterialTheme.typography.bodyLarge)
                Text(reminderText, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MedClockIcon(MedSymbol.Chevron, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (missedDose != null) {
            HorizontalDivider(Modifier.padding(horizontal = 12.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("missedDose:${missedDose.id}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Unanswered reminder", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatMissedDoseTime(missedDose.scheduledTime, zone),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Prefer a single compact row; allow larger text to wrap without clipping.
                val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 224.dp * fontScale) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MissedResponseButton(missedDose, true, onMissedResponse)
                            MissedResponseButton(missedDose, false, onMissedResponse)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MissedResponseButton(missedDose, true, onMissedResponse)
                            MissedResponseButton(missedDose, false, onMissedResponse)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissedResponseButton(
    dose: DoseRecord,
    taken: Boolean,
    onResponse: (DoseRecord, Boolean) -> Unit
) {
    Button(onClick = { onResponse(dose, taken) },
        modifier = Modifier.heightIn(min = 48.dp).testTag(
            if (taken) "missedTaken:${dose.id}" else "missedNotTaken:${dose.id}"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (taken) Color(0xFF176B36) else Color(0xFFB3261E),
            contentColor = Color.White)) {
        Text(if (taken) "Taken" else "Not Taken", style = MaterialTheme.typography.labelLarge)
    }
}

private fun formatMissedDoseTime(value: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(value).atZone(zone).format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a"))

@Preview(showBackground = true)
@Composable
private fun MedicationListScreenPreview() {
    MedClockTheme { MedicationListScreen(listOf(SavedMedication("1", "Sample medication", "500 mg", doseTimes = listOf("08:00", "20:00"))), {}) }
}
