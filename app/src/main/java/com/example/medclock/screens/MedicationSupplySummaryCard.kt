package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.medclock.supply.SupplySummary
import com.example.medclock.ui.theme.MedSectionCard
import com.example.medclock.ui.theme.MedSymbol

/** Compact, readable supply summary with the original update action. */
@Composable
fun MedicationSupplySummaryCard(
    summary: SupplySummary,
    onUpdateSupply: () -> Unit,
    modifier: Modifier = Modifier
) {
    MedSectionCard("Medication supply", MedSymbol.Stock, modifier) {
        SupplySummaryRow("Recorded", summary.recorded)
        SupplySummaryRow("Remaining Supply", summary.remaining)
        SupplySummaryRow("Refill Date", summary.refillDate)
        SupplySummaryRow("Days Left", summary.daysLeft)
        summary.updated?.let {
            Text("Updated: $it", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        summary.note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onUpdateSupply,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Update Supply")
        }
    }
}

@Composable
private fun SupplySummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top) {
        Text(label, modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.End,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface)
    }
}
