
package com.example.medclock.hashi

import android.content.Context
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
class HashiAppointmentTimingStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            "hashi_appointment_reminder_timing",
            Context.MODE_PRIVATE
        )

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
        appointment: HashiAppointment,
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
fun HashiAppointmentReminderTimingScreen(
    appointmentId: String,
    onSaved: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val timingStore = remember(context) {
        HashiAppointmentTimingStore(context)
    }

    val appointmentStore = remember(context) {
        HashiAppointmentStore(context)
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

        HashiAppointmentReminderTimingContent(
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
fun HashiAppointmentReminderTimingContent(
    appointment: HashiAppointment,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        Text(
            "Appointment Reminder Timing",
            style = MaterialTheme.typography.headlineSmall
        )

        Text("Appointment: ${appointment.title}")

        Text(
            "Date: ${appointment.date}"
        )

        Text(
            "Time: ${appointment.time}"
        )

        HorizontalDivider()

        Text(
            "When should we remind you?",
            style = MaterialTheme.typography.titleMedium
        )

        standardOptions.forEach { option ->

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment =
                    androidx.compose.ui.Alignment.CenterVertically
            ) {

                RadioButton(
                    selected = selectedOption == option.first,
                    onClick = {
                        selectedOption = option.first
                        error = null
                    }
                )

                Text(option.second)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment =
                androidx.compose.ui.Alignment.CenterVertically
        ) {

            RadioButton(
                selected = selectedOption == -1,
                onClick = {
                    selectedOption = -1
                    error = null
                }
            )

            Text("Custom reminder time")
        }

        if (selectedOption == -1) {

            OutlinedTextField(
                value = customMinutes,
                onValueChange = {
                    customMinutes = it
                    error = null
                },
                label = {
                    Text("Minutes before appointment")
                },
                supportingText = {
                    Text("Enter 1 to 10080 minutes")
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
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

            Text(
                "Reminder will be scheduled for:",
                style = MaterialTheme.typography.labelLarge
            )

            Text(
                reminderTime.format(
                    DateTimeFormatter.ofPattern(
                        "MMM d, yyyy 'at' h:mm a"
                    )
                ),
                style = MaterialTheme.typography.bodyLarge
            )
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
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Reminder Timing")
        }

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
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
private fun HashiAppointmentReminderTimingPreview() {

    MaterialTheme {

        HashiAppointmentReminderTimingContent(
            appointment = HashiAppointment(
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
