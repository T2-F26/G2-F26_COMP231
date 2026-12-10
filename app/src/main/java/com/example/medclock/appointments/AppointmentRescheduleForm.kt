package com.example.medclock.appointments

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedClockTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object AppointmentRescheduleTags {
    const val DATE_BUTTON = "appointment_reschedule_date"
    const val TIME_BUTTON = "appointment_reschedule_time"
    const val MESSAGE = "appointment_reschedule_message"
    const val SAVE_BUTTON = "appointment_reschedule_save"
    const val CANCEL_BUTTON = "appointment_reschedule_cancel"
}


@Composable
fun AppointmentRescheduleForm(
    currentDate: String,
    currentTime: String,
    onSave: (date: String, time: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    now: LocalDateTime = LocalDateTime.now()
) {
    val context = LocalContext.current
    var date by rememberSaveable(currentDate) { mutableStateOf(currentDate) }
    var time by rememberSaveable(currentTime) { mutableStateOf(currentTime) }
    val check = validateAppointmentReschedule(date, time, currentDate, currentTime, now)
    val message = appointmentRescheduleMessage(check)

    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Reschedule Appointment", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Currently: ${currentDate.ifBlank { "No date" }} at ${currentTime.ifBlank { "No time" }}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedButton(
            onClick = { showAppointmentDatePicker(context, date, now.toLocalDate()) { date = it } },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(AppointmentRescheduleTags.DATE_BUTTON)
        ) {
            Text("Date: ${date.ifBlank { "Pick a date" }}")
        }
        OutlinedButton(
            onClick = { showAppointmentTimePicker(context, time, now.toLocalTime()) { time = it } },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(AppointmentRescheduleTags.TIME_BUTTON)
        ) {
            Text("Time: ${time.ifBlank { "Pick a time" }}")
        }

        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (check == AppointmentRescheduleCheck.Unchanged) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.testTag(AppointmentRescheduleTags.MESSAGE)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag(AppointmentRescheduleTags.CANCEL_BUTTON)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = { (check as? AppointmentRescheduleCheck.Valid)?.let { onSave(it.date, it.time) } },
                enabled = check is AppointmentRescheduleCheck.Valid,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag(AppointmentRescheduleTags.SAVE_BUTTON)
            ) {
                Text("Save")
            }
        }
    }
}

private fun showAppointmentDatePicker(
    context: Context,
    selected: String,
    today: LocalDate,
    onPicked: (String) -> Unit
) {
    val initial = parseAppointmentRescheduleDate(selected)?.takeIf { !it.isBefore(today) } ?: today
    DatePickerDialog(
        context,
        { _, year, month, day -> onPicked(formatAppointmentRescheduleDate(LocalDate.of(year, month + 1, day))) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    ).apply {
        datePicker.minDate = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.show()
}

private fun showAppointmentTimePicker(
    context: Context,
    selected: String,
    fallback: LocalTime,
    onPicked: (String) -> Unit
) {
    val initial = parseAppointmentRescheduleTime(selected) ?: fallback
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(formatAppointmentRescheduleTime(LocalTime.of(hour, minute))) },
        initial.hour,
        initial.minute,
        DateFormat.is24HourFormat(context)
    ).show()
}

private val previewNow: LocalDateTime = LocalDateTime.of(2026, 12, 9, 12, 0)

@Preview(showBackground = true, name = "Reschedule - unchanged")
@Composable
private fun AppointmentRescheduleFormPreview() {
    MedClockTheme {
        Surface {
            AppointmentRescheduleForm(
                currentDate = "2026-12-15",
                currentTime = "10:30",
                onSave = { _, _ -> },
                onCancel = {},
                now = previewNow
            )
        }
    }
}

@Preview(showBackground = true, name = "Reschedule - past appointment")
@Composable
private fun AppointmentRescheduleFormPastPreview() {
    MedClockTheme {
        Surface {
            AppointmentRescheduleForm(
                currentDate = "2026-12-01",
                currentTime = "09:00",
                onSave = { _, _ -> },
                onCancel = {},
                now = previewNow
            )
        }
    }
}
