package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Per-medication notification controls, shown only from the app Settings. */
@Composable
fun MedicationReminderControls(
    medicationId: String,
    medicationName: String,
    remindersEnabled: Boolean,
    hasSchedule: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(medicationName, style = MaterialTheme.typography.titleMedium)
                Text(when {
                    !remindersEnabled -> "Notifications off"
                    !hasSchedule -> "No dose times set"
                    else -> "At scheduled dose times"
                }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = remindersEnabled, onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag("medicationReminderToggle:$medicationId").semantics {
                    contentDescription = "Notifications for $medicationName"
                })
        }

    }
}
