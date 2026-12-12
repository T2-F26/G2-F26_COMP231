package com.example.medclock.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.R
import com.example.medclock.ui.theme.MedClockTheme

@Composable
fun DoseHistoryDetailsContent(
    medicationName: String,
    scheduledTime: String,
    responseStatus: String,
    responseTime: String?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DoseHistoryValue(stringResource(R.string.dose_history_medication_label), medicationName)
        DoseHistoryValue(stringResource(R.string.dose_history_scheduled_time_label), scheduledTime)
        DoseHistoryValue(stringResource(R.string.dose_history_response_status_label), responseStatus)
        if (!responseTime.isNullOrBlank()) {
            DoseHistoryValue(stringResource(R.string.dose_history_response_time_label), responseTime)
        }
    }
}

@Composable
private fun DoseHistoryValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.titleMedium)
        Text(text = value)
    }
}

@Preview(showBackground = true, name = "Taken dose")
@Composable
private fun TakenDoseHistoryDetailsPreview() {
    MedClockTheme {
        DoseHistoryDetailsContent(
            medicationName = "Sample medication",
            scheduledTime = "2026-12-03 08:00",
            responseStatus = "Taken",
            responseTime = "2026-12-03 08:02"
        )
    }
}

@Preview(showBackground = true, name = "No recorded response")
@Composable
private fun UnansweredDoseHistoryDetailsPreview() {
    MedClockTheme {
        DoseHistoryDetailsContent(
            medicationName = "Sample medication",
            scheduledTime = "2026-12-03 08:00",
            responseStatus = "Missed",
            responseTime = null
        )
    }
}
