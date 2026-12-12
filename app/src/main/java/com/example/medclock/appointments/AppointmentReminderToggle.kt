package com.example.medclock.appointments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedClockTheme

object AppointmentReminderToggleTags {
    const val ROW = "appointment_reminder_toggle"
    const val ERROR = "appointment_reminder_toggle_error"
}


@Composable
fun AppointmentReminderToggleRow(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    statusText: String? = null,
    errorText: String? = null,
    toggleAllowed: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(
                    value = enabled,
                    enabled = toggleAllowed,
                    role = Role.Switch,
                    onValueChange = onEnabledChange
                )
                .padding(vertical = 8.dp)
                .testTag(AppointmentReminderToggleTags.ROW),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Appointment reminder", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = statusText ?: if (enabled) "On - you will be reminded" else "Off - no reminder",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = null, enabled = toggleAllowed)
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(AppointmentReminderToggleTags.ERROR)
            )
        }
    }
}

@Preview(showBackground = true, name = "Reminder toggle - interactive")
@Composable
private fun AppointmentReminderToggleRowPreview() {
    var enabled by remember { mutableStateOf(true) }
    MedClockTheme {
        Surface {
            AppointmentReminderToggleRow(
                enabled = enabled,
                onEnabledChange = { enabled = it },
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(showBackground = true, name = "Reminder toggle - off with error")
@Composable
private fun AppointmentReminderToggleRowErrorPreview() {
    MedClockTheme {
        Surface {
            AppointmentReminderToggleRow(
                enabled = false,
                onEnabledChange = {},
                errorText = "This appointment has already passed, so no reminder can be set.",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(showBackground = true, name = "Reminder toggle - disabled")
@Composable
private fun AppointmentReminderToggleRowDisabledPreview() {
    MedClockTheme {
        Surface {
            AppointmentReminderToggleRow(
                enabled = false,
                onEnabledChange = {},
                statusText = "Add a date and time to use reminders",
                toggleAllowed = false,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
