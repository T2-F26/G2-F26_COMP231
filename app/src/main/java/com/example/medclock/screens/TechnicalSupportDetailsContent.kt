package com.example.medclock.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.medclock.R
import com.example.medclock.support.SupportInfo
import com.example.medclock.support.loadSupportInfo

@Composable
fun ConfiguredTechnicalSupportDetails(modifier: Modifier = Modifier) {
    TechnicalSupportDetailsContent(
        supportInfo = loadSupportInfo(LocalContext.current.resources),
        modifier = modifier
    )
}

@Composable
fun TechnicalSupportDetailsContent(
    supportInfo: SupportInfo,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.support_information_label),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = supportInfo.information.ifBlank {
                stringResource(R.string.support_information_unavailable)
            },
            modifier = Modifier.testTag("supportInformationValue")
        )
        Text(
            text = stringResource(R.string.support_email_label),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = supportInfo.email.ifBlank {
                stringResource(R.string.support_email_unavailable)
            },
            modifier = Modifier.testTag("supportEmailValue")
        )
    }
}
