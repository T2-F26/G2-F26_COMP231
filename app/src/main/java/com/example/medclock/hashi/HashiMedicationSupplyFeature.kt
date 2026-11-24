
package com.example.medclock.hashi

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.MedClockDemoMedicationStore
import com.example.medclock.data.SavedMedication
import java.text.DateFormat
import java.util.Date

/**
 * Hashi's medication supply lookup feature.
 *
 * Reads existing MedClock medication records.
 * Does not modify or delete any medication data.
 */
@Composable
fun HashiMedicationSupplyScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val store = remember(context) {
        MedClockDemoMedicationStore(context)
    }

    var medications by remember(store) {
        mutableStateOf(store.getMedications())
    }

    HashiMedicationSupplyContent(
        medications = medications,
        onRefresh = {
            medications = store.getMedications()
        },
        modifier = modifier
    )
}

/**
 * Displays saved supply and schedule information.
 */
@Composable
fun HashiMedicationSupplyContent(
    medications: List<SavedMedication>,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMedicationId by remember {
        mutableStateOf<String?>(null)
    }

    val selectedMedication =
        medications.firstOrNull {
            it.id == selectedMedicationId
        }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "Medication Supply",
            style = MaterialTheme.typography.headlineMedium
        )

        OutlinedButton(
            onClick = onRefresh
        ) {
            Text("Refresh Saved Information")
        }

        HorizontalDivider()

        if (medications.isEmpty()) {

            Text(
                "No saved medications found."
            )

        } else if (selectedMedication == null) {

            Text(
                "Select a medication to view its " +
                        "remaining supply and daily schedule.",
                style = MaterialTheme.typography.bodyMedium
            )

            medications.forEach { medication ->

                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Text(
                            medication.name,
                            style =
                                MaterialTheme.typography.titleMedium
                        )

                        Text(
                            "Dosage: ${medication.dosage}"
                        )

                        Text(
                            "Remaining Supply: " +
                                    formatSupply(medication)
                        )

                        Button(
                            onClick = {
                                selectedMedicationId =
                                    medication.id
                            }
                        ) {
                            Text("View Supply Details")
                        }
                    }
                }
            }

        } else {

            TextButton(
                onClick = {
                    selectedMedicationId = null
                }
            ) {
                Text("Back to Medication List")
            }

            Text(
                selectedMedication.name,
                style = MaterialTheme.typography.titleLarge
            )

            SupplyDetailRow(
                label = "Medication Dosage",
                value = selectedMedication.dosage
            )

            SupplyDetailRow(
                label = "Current Remaining Supply",
                value = formatSupply(selectedMedication)
            )

            SupplyDetailRow(
                label = "Supply Unit",
                value = selectedMedication.supplyUnit
            )

            val lastUpdated =
                selectedMedication.stockUpdatedAtMillis

            SupplyDetailRow(
                label = "Last Supply Update",
                value = if (lastUpdated == null) {
                    "Not recorded"
                } else {
                    DateFormat.getDateTimeInstance()
                        .format(Date(lastUpdated))
                }
            )

            HorizontalDivider()

            Text(
                "Saved Daily Schedule",
                style = MaterialTheme.typography.titleMedium
            )

            if (selectedMedication.doseTimes.isEmpty()) {

                Text("No daily dose times saved.")

            } else {

                selectedMedication.doseTimes.forEachIndexed {
                        index, time ->

                    Text(
                        "Dose ${index + 1}: $time"
                    )
                }
            }

            HorizontalDivider()

            Text(
                "Information is retrieved from " +
                        "existing MedClock records.",
                style = MaterialTheme.typography.bodySmall,
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SupplyDetailRow(
    label: String,
    value: String
) {
    Column(
        verticalArrangement =
            Arrangement.spacedBy(4.dp)
    ) {

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

/**
 * Formats the current supply quantity for display.
 */
private fun formatSupply(
    medication: SavedMedication
): String {

    val quantity =
        medication.supplyQuantity
            ?: return "Not recorded"

    val formattedQuantity =
        java.math.BigDecimal.valueOf(quantity)
            .stripTrailingZeros()
            .toPlainString()

    return "$formattedQuantity ${medication.supplyUnit}"
}

/**
 * Example screen preview.
 * Does not save or change any data.
 */
@Preview(showBackground = true)
@Composable
private fun HashiMedicationSupplyPreview() {

    MaterialTheme {

        HashiMedicationSupplyContent(
            medications = listOf(
                SavedMedication(
                    id = "preview-1",
                    name = "Paracetamol",
                    dosage = "500 mg",
                    supplyQuantity = 30.0,
                    supplyUnit = "tablets",
                    doseTimes = listOf(
                        "08:00",
                        "20:00"
                    )
                ),
                SavedMedication(
                    id = "preview-2",
                    name = "Vitamin D",
                    dosage = "1000 IU",
                    supplyQuantity = 15.0,
                    supplyUnit = "capsules",
                    doseTimes = listOf("09:00")
                )
            ),
            onRefresh = {}
        )
    }
}
