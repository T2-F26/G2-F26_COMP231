package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.*

@Composable
fun MedicationDetailsScreen(medicationName: String, dosage: String, schedule: String, modifier: Modifier = Modifier, scheduleActions: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MedClockIcon(MedSymbol.Medication, Modifier.size(36.dp))
                    Column(Modifier.weight(1f)) {
                        Text(medicationName, style = MaterialTheme.typography.headlineSmall)
                        Text(dosage, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        MedSectionCard("Medication Schedule", MedSymbol.Clock) {
            schedule.lines().filter { it.isNotBlank() }.ifEmpty { listOf("Schedule not set") }.forEach { entry ->
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MedClockIcon(MedSymbol.Clock, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
                        Text(entry, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            scheduleActions()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicationDetailsScreenPreview() {
    MedClockTheme { MedicationDetailsScreen("Sample medication", "500 mg", "08:00 — 1 tablet\n20:00 — 1 tablet") }
}
