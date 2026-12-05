package com.example.medclock.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.medclock.R

@Composable
fun DoseHistoryDetailsScreen(
    medicationName: String,
    scheduledTime: String,
    responseStatus: String,
    responseTime: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) {
            Text(text = stringResource(R.string.dose_history_back_button))
        }
        Text(
            text = stringResource(R.string.dose_history_details_title),
            style = MaterialTheme.typography.headlineSmall
        )
        DoseHistoryDetailsContent(
            medicationName = medicationName,
            scheduledTime = scheduledTime,
            responseStatus = responseStatus,
            responseTime = responseTime
        )
    }
}
