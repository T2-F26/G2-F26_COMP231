package com.example.medclock.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Adapts Mahammad's refill field to the current MedClock UI and US-13 missing-data states. */
@Composable
fun EstimatedRefillDateField(
    value: String,
    modifier: Modifier = Modifier,
    remainingDays: Int? = null,
    missingInformation: String? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Estimated refill date", style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.titleLarge)
        if (remainingDays != null) {
            Text(if (remainingDays == 1) "1 day of estimated supply" else "$remainingDays days of estimated supply",
                style = MaterialTheme.typography.bodyLarge)
        } else if (missingInformation != null) {
            Text(missingInformation, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
