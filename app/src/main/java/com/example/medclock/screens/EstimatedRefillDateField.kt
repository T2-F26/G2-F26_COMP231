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
fun EstimatedRefillDateField(value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.estimated_refill_date_label),
            style = MaterialTheme.typography.titleMedium
        )
        Text(text = value)
    }
}

@Preview(showBackground = true)
@Composable
private fun EstimatedRefillDateFieldPreview() {
    MedClockTheme {
        EstimatedRefillDateField(value = "2026-12-12")
    }
}
