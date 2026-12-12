package com.example.medclock.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.medclock.schedule.EVERY_WEEKDAY

@Composable
fun MedicationWeekdayPicker(days: Set<Int>, onChange: (Set<Int>) -> Unit) {
    // Keep the picker open if all seven days are manually selected. The saved
    // schedule is still the same set of weekdays; no storage changes are needed.
    var specificDays by rememberSaveable { mutableStateOf(days != EVERY_WEEKDAY) }
    Text("Repeat on", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !specificDays,
            onClick = { specificDays = false; onChange(EVERY_WEEKDAY) },
            label = { Text("Every day") },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scheduleEveryDay")
        )
        FilterChip(
            selected = specificDays,
            onClick = {
                if (!specificDays) {
                    specificDays = true
                    onChange(emptySet())
                }
            },
            label = { Text("Specific days") },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scheduleSpecificDays")
        )
    }
    if (specificDays) {
        val labels = listOf("M", "T", "W", "T", "F", "S", "S")
        val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            // Seven single-letter cells fit most phone widths without wrapping.
            // Only genuinely narrow layouts scroll horizontally rather than splitting the week.
            val minimumCellWidth = maxOf(40.dp, (20f * fontScale).dp)
            val gap = 2.dp
            val rowWidth = maxOf(maxWidth, minimumCellWidth * 7 + gap * 6)
            Row(
                Modifier.horizontalScroll(rememberScrollState()).width(rowWidth),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                (1..7).forEach { day ->
                    val selected = day in days
                    val shape = MaterialTheme.shapes.small
                    Box(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .clip(shape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
                            .selectable(selected = selected, role = Role.Checkbox,
                                onClick = { onChange(if (selected) days - day else days + day) })
                            .testTag("scheduleDay$day")
                            .semantics { contentDescription = names[day - 1] },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(labels[day - 1], style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, softWrap = false,
                            modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }
        }
        if (days.isEmpty()) {
            Text("Select at least one day.", color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
