package com.example.medclock.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedIconTile
import com.example.medclock.ui.theme.MedSectionCard
import com.example.medclock.ui.theme.MedSymbol
import com.example.medclock.ui.theme.medClockScreenTransition
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatHistoryTime(value: Long): String = Instant.ofEpochMilli(value)
    .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a"))

/**
 * Screen composable presenting medication dose history logs, details views, and tracking settings.
 *
 * @param modifier Layout modifier.
 * @param preferenceName Shared preference file name backing history records.
 */
@Composable
fun HistoryScreen(
    modifier: Modifier = Modifier,
    preferenceName: String = "medclock_dose_history"
) {
    val context = LocalContext.current
    val controller = remember(context, preferenceName) { DoseResponseController(context, preferenceName) }
    var records by remember(controller) { mutableStateOf(controller.records()) }
    var tracking by remember(controller) { mutableStateOf(controller.trackingEnabled()) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controller) {
        controller.restoreTimeouts()
        while (true) {
            controller.reconcileDue()
            records = controller.records()
            tracking = controller.trackingEnabled()
            delay(1000)
        }
    }
    val selected = records.firstOrNull { it.id == selectedId }
    BackHandler(enabled = selected != null) { selectedId = null }

    LazyColumn(
        modifier = modifier.medClockScreenTransition(selected?.id ?: "history-list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selected != null) {
            item {
                OutlinedButton(
                    onClick = { selectedId = null },
                    modifier = Modifier.heightIn(min = 56.dp).testTag("doseHistoryBack")
                ) {
                    MedClockIcon(MedSymbol.Back)
                    Spacer(Modifier.width(8.dp))
                    Text("Back")
                }
            }
            item {
                Text(
                    "Dose details",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag("doseHistoryDetails")
                )
                MedSectionCard(selected.name, MedSymbol.Medication) {
                    StatusLabel(selected.status)
                    Text("Scheduled dose", style = MaterialTheme.typography.titleMedium)
                    Text(formatHistoryTime(selected.scheduledTime))
                    if (selected.status == "Missed") {
                        Text("No response recorded.")
                    } else {
                        selected.responseTime?.let {
                            Text("Response time", style = MaterialTheme.typography.titleMedium)
                            Text(formatHistoryTime(it))
                        }
                        if (selected.wasMissed) {
                            Text(
                                "Reminder originally unanswered after 5 minutes. Response recorded later.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item { Text("History", style = MaterialTheme.typography.headlineSmall) }
            item {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .testTag("doseTrackingToggle")
                                .toggleable(
                                    value = tracking,
                                    role = Role.Switch,
                                    onValueChange = {
                                        if (controller.setTrackingEnabled(it)) {
                                            tracking = it
                                            message = null
                                        } else {
                                            message = "Could not save setting. Try again."
                                        }
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Track missed reminders", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Switch(checked = tracking, onCheckedChange = null)
                        }
                        Text("Records unanswered alerts after 5 minutes.", style = MaterialTheme.typography.bodyLarge)
                        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            if (records.isEmpty()) {
                item {
                    MedSectionCard("No medication history available", MedSymbol.Clock) { }
                }
            }
            items(records, key = { it.id }) { record ->
                OutlinedCard(
                    onClick = { selectedId = record.id },
                    modifier = Modifier.fillMaxWidth().testTag("doseHistoryRecord:${record.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MedIconTile(MedSymbol.Medication)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(record.name, style = MaterialTheme.typography.titleMedium)
                            Text(formatHistoryTime(record.scheduledTime))
                            StatusLabel(record.status)
                        }
                        MedClockIcon(MedSymbol.Chevron)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusLabel(status: String) {
    val colors = MaterialTheme.colorScheme
    val container = when (status) {
        "Taken" -> colors.primaryContainer
        "Not Taken" -> colors.errorContainer
        else -> colors.secondaryContainer
    }
    val foreground = when (status) {
        "Taken" -> colors.onPrimaryContainer
        "Not Taken" -> colors.onErrorContainer
        else -> colors.onSecondaryContainer
    }
    Surface(color = container, contentColor = foreground, shape = MaterialTheme.shapes.medium) {
        Text(status, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium)
    }
}
