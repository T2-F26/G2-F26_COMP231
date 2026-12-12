
package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedSectionCard
import com.example.medclock.ui.theme.MedSymbol
import com.example.medclock.ui.theme.MedClockTheme

@Composable
fun MedicationSupplyScreen(
    medicationName: String,
    quantity: String,
    unit: String,
    onQuantityChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Update Supply", style = MaterialTheme.typography.headlineMedium)
        Text(medicationName, style = MaterialTheme.typography.titleMedium)

        MedSectionCard("Current supply", MedSymbol.Stock) {
            OutlinedTextField(
                value = quantity,
                onValueChange = onQuantityChange,
                label = { Text("Quantity ($unit)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.headlineSmall,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Save")
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Cancel")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicationSupplyScreenPreview() {
    var quantity by remember { mutableStateOf("30") }

    MedClockTheme {
        MedicationSupplyScreen(
            medicationName = "Paracetamol",
            quantity = quantity,
            unit = "tablets",
            onQuantityChange = { quantity = it },
            onSave = {},
            onCancel = {}
        )
    }
}
