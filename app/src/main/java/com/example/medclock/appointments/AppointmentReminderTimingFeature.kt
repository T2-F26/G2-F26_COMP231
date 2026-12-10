
package com.example.medclock.appointments

import com.example.medclock.data.migratedPreferences
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import com.example.medclock.ui.theme.*
import com.example.medclock.reminders.displayClockTime
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Independent appointment reminder timing storage.
 *
 * Does not modify existing MedClock medication records,
 * medication reminders, or appointment records.
 */
class AppointmentTimingStore(context: Context) {

    private val preferences =
        migratedPreferences(context, "appointment_reminder_timing")

    private fun key(appointmentId: String): String {
        return "lead_minutes_$appointmentId"
    }

    /**
     * Save how many minutes before an appointment
     * the reminder should occur.
     */
    fun saveLeadTime(
        appointmentId: String,
        minutesBefore: Int
    ): Boolean {

        if (appointmentId.isBlank()) {
            return false
        }

        if (minutesBefore !in 1..10080) {
            return false
        }

        return preferences.edit()
            .putInt(
                key(appointmentId),
                minutesBefore
            )
            .commit()
    }

    /** Remove timing settings for a deleted appointment. */
    fun removeLeadTime(appointmentId: String): Boolean =
        appointmentId.isNotBlank() && preferences.edit().remove(key(appointmentId)).commit()

    /**
     * Return the saved reminder lead time.
     * Default: 30 minutes before the appointment.
     */
    fun getLeadTime(
        appointmentId: String
    ): Int {

        if (appointmentId.isBlank()) {
            return 30
        }

        val saved = preferences.getInt(
            key(appointmentId),
            30
        )

        return if (saved in 1..10080) saved else 30
    }

    /**
     * Calculate when the reminder should occur.
     *
     * Example:
     * Appointment: 10:30 AM
     * Lead time: 30 minutes
     * Reminder: 10:00 AM
     */
    fun calculateReminderTime(
        appointment: Appointment,
        minutesBefore: Int
    ): LocalDateTime? {

        if (minutesBefore !in 1..10080) {
            return null
        }

        return runCatching {

            val date = LocalDate.parse(appointment.date)
            val time = LocalTime.parse(appointment.time)

            LocalDateTime.of(date, time)
                .minusMinutes(minutesBefore.toLong())

        }.getOrNull()
    }
}

/**
 * Loads the selected appointment and its reminder
 * timing setting.
 */
@Composable
fun AppointmentReminderTimingScreen(
    appointmentId: String,
    onSaved: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val timingStore = remember(context) {
        AppointmentTimingStore(context)
    }

    val appointmentStore = remember(context) {
        AppointmentStore(context)
    }

    val appointment = remember(
        appointmentId,
        appointmentStore
    ) {
        appointmentStore.getAppointment(appointmentId)
    }

    if (appointment == null) {

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {

            Text(
                "Appointment not found.",
                style = MaterialTheme.typography.headlineSmall
            )

            TextButton(onClick = onCancel) {
                Text("Back")
            }
        }

    } else {

        AppointmentReminderTimingContent(
            appointment = appointment,
            initialMinutes = timingStore.getLeadTime(
                appointment.id
            ),
            onSave = { minutes ->

                val saved = timingStore.saveLeadTime(
                    appointment.id,
                    minutes
                )

                if (saved) {
                    onSaved(minutes)
                }

                saved
            },
            onCancel = onCancel,
            modifier = modifier
        )
    }
}

/**
 * Reminder timing form.
 *
 * Changes are only saved when Save is pressed.
 * Cancel does not modify stored settings.
 */
@Composable
fun AppointmentReminderTimingContent(
    appointment: Appointment,
    initialMinutes: Int,
    onSave: (Int) -> Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {

    val standardOptions = listOf(
        15 to "15 minutes before",
        30 to "30 minutes before",
        60 to "1 hour before",
        1440 to "1 day before",
        2880 to "2 days before"
    )

    var selectedOption by remember(
        appointment.id,
        initialMinutes
    ) {
        mutableIntStateOf(
            if (standardOptions.any {
                    it.first == initialMinutes
                }
            ) {
                initialMinutes
            } else {
                -1
            }
        )
    }

    var customMinutes by remember(
        appointment.id,
        initialMinutes
    ) {
        mutableStateOf(
            initialMinutes.toString()
        )
    }

    var error by remember(appointment.id) {
        mutableStateOf<String?>(null)
    }

    val appointmentTime = remember(appointment) {
        runCatching {
            LocalDateTime.of(
                LocalDate.parse(appointment.date),
                LocalTime.parse(appointment.time)
            )
        }.getOrNull()
    }

    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Reminder Timing", style = MaterialTheme.typography.headlineMedium)
        MedSectionCard(appointment.doctor.ifBlank { appointment.title }, MedSymbol.Calendar) {
            Text("${displayAppointmentDate(appointment.date)}, ${displayClockTime(appointment.time, is24Hour)}",
                style = MaterialTheme.typography.bodyLarge)
        }
        Text("Remind me", style = MaterialTheme.typography.titleLarge)
        (standardOptions + (-1 to "Custom")).forEach { option ->
            val selected = selectedOption == option.first
            OutlinedCard(modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton,
                    onClick = { selectedOption = option.first; error = null }).heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RadioButton(selected = selected, onClick = null)
                    Text(option.second, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        }
        if (selectedOption == -1) {
            OutlinedTextField(value = customMinutes, onValueChange = { customMinutes = it; error = null },
                label = { Text("Minutes before") }, supportingText = { Text("1 minute to 7 days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        val chosenMinutes = if (
            selectedOption == -1
        ) {
            customMinutes.trim().toIntOrNull()
        } else {
            selectedOption
        }

        if (
            chosenMinutes != null &&
            chosenMinutes in 1..10080 &&
            appointmentTime != null
        ) {

            val reminderTime =
                appointmentTime.minusMinutes(
                    chosenMinutes.toLong()
                )

            MedSectionCard("Alert time", MedSymbol.Bell) {
                Text(displayAppointmentDate(reminderTime.toLocalDate().toString()), style = MaterialTheme.typography.bodyLarge)
                Text(displayClockTime(reminderTime.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")), is24Hour),
                    style = MaterialTheme.typography.titleLarge)
            }
        }

        error?.let { message ->

            Text(
                message,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(
            modifier = Modifier.height(8.dp)
        )

        Button(
            onClick = {

                when {

                    chosenMinutes == null -> {
                        error = "Enter a valid number of minutes."
                    }

                    chosenMinutes !in 1..10080 -> {
                        error =
                            "Reminder time must be between " +
                                    "1 minute and 7 days."
                    }

                    appointmentTime == null -> {
                        error = "Invalid appointment date or time."
                    }

                    !appointmentTime
                        .minusMinutes(chosenMinutes.toLong())
                        .isAfter(LocalDateTime.now()) -> {

                        error =
                            "The reminder time must be in the future."
                    }

                    else -> {

                        val saved = onSave(chosenMinutes)

                        if (!saved) {
                            error = "Could not save reminder timing."
                        } else {
                            error = null
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text("Save Reminder")
        }

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text("Cancel")
        }
    }
}

/**
 * Design preview.
 *
 * This example does not modify stored appointments.
 */
@Preview(showBackground = true)
@Composable
private fun AppointmentReminderTimingPreview() {

    MaterialTheme {

        AppointmentReminderTimingContent(
            appointment = Appointment(
                id = "preview-appointment",
                title = "Medical Checkup",
                date = "2027-12-02",
                time = "10:30",
                doctor = "Dr. Smith",
                location = "Medical Clinic"
            ),
            initialMinutes = 30,
            onSave = { true },
            onCancel = {}
        )
    }
}
