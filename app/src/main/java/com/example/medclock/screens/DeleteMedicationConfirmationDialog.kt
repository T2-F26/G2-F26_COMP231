package com.example.medclock.screens

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.example.medclock.ui.theme.MedClockTheme


@Composable
fun DeleteMedicationConfirmationDialog(
    medicationName: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Delete medication?") },
        text = {
            Text(
                "$medicationName and its future reminders will be removed.",
                style = MaterialTheme.typography.bodyLarge
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirmDeleteMedication")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 48.dp).testTag("cancelDeleteMedication")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun DeleteMedicationConfirmationDialogPreview() {
    MedClockTheme {
        DeleteMedicationConfirmationDialog(
            medicationName = "Ibuprofen",
            onConfirm = {},
            onCancel = {}
        )
    }
}
