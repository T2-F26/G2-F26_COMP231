
package com.example.medclock.tonmoy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.SavedMedication

/**
 * Tonmoy's medication details and edit interface.
 *
 * Related task:
 * #126 - Add an Edit button to medication details.
 *
 * Related parent story:
 * #125 - Correct a saved medication name or dosage.
 *
 * This UI does not directly change MedClock storage.
 * The calling screen provides the save operation.
 */
@Composable
fun TonmoyMedicationEditFeature(
    medication: SavedMedication,
    onSave: (
        medicationId: String,
        newName: String,
        newDosage: String
    ) -> Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {

    var displayedName by remember(medication.id) {
        mutableStateOf(medication.name)
    }

    var displayedDosage by remember(medication.id) {
        mutableStateOf(medication.dosage)
    }

    var editing by remember(medication.id) {
        mutableStateOf(false)
    }

    var nameInput by remember(medication.id) {
        mutableStateOf(medication.name)
    }

    var dosageInput by remember(medication.id) {
        mutableStateOf(medication.dosage)
    }

    var error by remember(medication.id) {
        mutableStateOf<String?>(null)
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
            text = if (editing) {
                "Edit Medication"
            } else {
                "Medication Details"
            },
            style = MaterialTheme.typography.headlineMedium
        )

        HorizontalDivider()

        if (!editing) {

            Text(
                "Medication Name",
                style = MaterialTheme.typography.labelLarge
            )

            Text(
                displayedName,
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                "Dosage",
                style = MaterialTheme.typography.labelLarge
            )

            Text(
                displayedDosage,
                style = MaterialTheme.typography.bodyLarge
            )

            Button(
                onClick = {
                    nameInput = displayedName
                    dosageInput = displayedDosage
                    error = null
                    editing = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Edit Medication")
            }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back to Medications")
            }

        } else {

            OutlinedTextField(
                value = nameInput,
                onValueChange = {
                    nameInput = it
                    error = null
                },
                label = {
                    Text("Medication Name")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = dosageInput,
                onValueChange = {
                    dosageInput = it
                    error = null
                },
                label = {
                    Text("Dosage")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {

                    val newName = nameInput.trim()
                    val newDosage = dosageInput.trim()

                    when {

                        newName.isBlank() -> {
                            error =
                                "Medication name cannot be empty."
                        }

                        newDosage.isBlank() -> {
                            error =
                                "Dosage cannot be empty."
                        }

                        newName.length > 100 -> {
                            error =
                                "Medication name is too long."
                        }

                        newDosage.length > 100 -> {
                            error =
                                "Dosage is too long."
                        }

                        else -> {

                            val saved = onSave(
                                medication.id,
                                newName,
                                newDosage
                            )

                            if (saved) {

                                displayedName = newName
                                displayedDosage = newDosage

                                editing = false
                                error = null

                            } else {

                                error =
                                    "Unable to save medication changes."
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Changes")
            }

            OutlinedButton(
                onClick = {
                    nameInput = displayedName
                    dosageInput = displayedDosage

                    editing = false
                    error = null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel")
            }
        }
    }
}

/**
 * Preview for Tonmoy's medication edit feature.
 *
 * The sample save callback updates the preview UI,
 * but does not write to the medication database.
 */
@Preview(showBackground = true)
@Composable
private fun TonmoyMedicationEditPreview() {

    MaterialTheme {

        TonmoyMedicationEditFeature(
            medication = SavedMedication(
                id = "tonmoy-preview-1",
                name = "Paracetamol",
                dosage = "500 mg",
                doseTimes = listOf(
                    "08:00",
                    "20:00"
                )
            ),
            onSave = { _, _, _ ->
                true
            },
            onBack = {}
        )
    }
}
