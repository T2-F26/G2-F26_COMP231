package com.example.medclock.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.medicationFormLabel
import com.example.medclock.data.strengthUnitsForForm
import com.example.medclock.data.strengthFormError
import com.example.medclock.data.DOSAGE_UNITS
import com.example.medclock.ui.theme.MedClockTheme
import com.example.medclock.ui.theme.MedIconTile
import com.example.medclock.ui.theme.MedSymbol


@Composable
fun EditMedicationDetailsScreen(
    currentName: String,
    currentDosage: String,
    currentDosageUnit: String,
    onSave: (name: String, dosage: String, dosageUnit: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    errors: Map<String, String> = emptyMap(),
    currentSupplyUnit: String? = null
) {
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    var dosage by rememberSaveable(currentDosage) { mutableStateOf(currentDosage) }
    var dosageUnit by rememberSaveable(currentDosageUnit) { mutableStateOf(currentDosageUnit) }

    val hasChanges = name.trim() != currentName ||
            dosage.trim() != currentDosage ||
            dosageUnit != currentDosageUnit

    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MedIconTile(MedSymbol.Medication)
            Text("Edit Medication", style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f))
        }
        // Keep the actual save action above the scrollable form.
        Button(
            onClick = {
                focusManager.clearFocus()
                onSave(name.trim(), dosage.trim(), dosageUnit)
            },
            enabled = hasChanges,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("saveEditMedication")
        ) { Text("Save Changes") }
        HorizontalDivider()
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val compatibilityError = currentSupplyUnit?.let { strengthFormError(it, dosageUnit) }
            MedicationFormFields(
                name = name,
                onNameChange = { name = it },
                dosage = dosage,
                onDosageChange = { dosage = it },
                dosageUnit = dosageUnit,
                onDosageUnitChange = { dosageUnit = it },
                errors = if (compatibilityError == null) errors else errors + ("dosageUnit" to compatibilityError),
                strengthUnits = currentSupplyUnit?.let(::strengthUnitsForForm) ?: DOSAGE_UNITS,
                formContent = {
                    currentSupplyUnit?.let { unit ->
                        OutlinedTextField(
                            value = medicationFormLabel(unit), onValueChange = {}, readOnly = true,
                            label = { Text("Medication form") },
                            supportingText = { Text("Used for supply and scheduled quantities.") },
                            modifier = Modifier.fillMaxWidth().testTag("savedMedicationForm")
                        )
                    }
                }
            )
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("cancelEditMedication")
            ) { Text("Cancel") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditMedicationDetailsScreenPreview() {
    MedClockTheme {
        EditMedicationDetailsScreen(
            currentName = "Ibuprofen",
            currentDosage = "200",
            currentDosageUnit = "mg",
            onSave = { _, _, _ -> },
            onCancel = {}
        )
    }
}
