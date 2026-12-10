package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.SavedMedication
import com.example.medclock.ui.theme.*

@Composable
fun MedicationListScreen(
    medications: List<SavedMedication>,
    onMedicationSelected: (SavedMedication) -> Unit,
    modifier: Modifier = Modifier
) {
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
            items(medications, key = { it.id }) { medication ->
                OutlinedCard(onClick = { onMedicationSelected(medication) }, modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MedIconTile(MedSymbol.Medication, Modifier.size(56.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(medication.name, style = MaterialTheme.typography.titleMedium)
                            Text(medication.dosage, style = MaterialTheme.typography.bodyLarge)
                        }
                        MedClockIcon(MedSymbol.Chevron, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicationListScreenPreview() {
    MedClockTheme { MedicationListScreen(listOf(SavedMedication("1", "Sample medication", "500 mg", doseTimes = listOf("08:00", "20:00"))), {}) }
}
