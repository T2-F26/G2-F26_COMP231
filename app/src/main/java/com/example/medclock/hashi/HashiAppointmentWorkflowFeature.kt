
package com.example.medclock.hashi

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.UUID

/**
 * Independent appointment index.
 * Tracks appointments created through Hashi's workflow.
 */
class HashiAppointmentIndex(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            "hashi_appointment_index",
            Context.MODE_PRIVATE
        )

    fun getIds(): List<String> {
        return preferences.getStringSet(
            "appointment_ids",
            emptySet()
        )?.toList()?.sorted() ?: emptyList()
    }

    fun addId(id: String): Boolean {
        if (id.isBlank()) return false

        val ids = getIds().toMutableSet()
        ids.add(id)

        return preferences.edit()
            .putStringSet("appointment_ids", ids)
            .commit()
    }
}

/**
 * Standalone workflow for Hashi's appointment features.
 *
 * Does not modify the existing MedClock home screen,
 * medication records, or medication notifications.
 */
@Composable
fun HashiAppointmentWorkflowScreen(
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val appointmentStore = remember(context) {
        HashiAppointmentStore(context)
    }

    val timingStore = remember(context) {
        HashiAppointmentTimingStore(context)
    }

    val scheduler = remember(context) {
        HashiAppointmentReminderScheduler(context)
    }

    val index = remember(context) {
        HashiAppointmentIndex(context)
    }

    var appointmentIds by remember {
        mutableStateOf(index.getIds())
    }

    var screen by rememberSaveable {
        mutableStateOf("list")
    }

    var selectedId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var feedback by remember {
        mutableStateOf<String?>(null)
    }

    var title by rememberSaveable {
        mutableStateOf("")
    }

    var date by rememberSaveable {
        mutableStateOf("")
    }

    var time by rememberSaveable {
        mutableStateOf("")
    }

    var doctor by rememberSaveable {
        mutableStateOf("")
    }

    var location by rememberSaveable {
        mutableStateOf("")
    }

    var notes by rememberSaveable {
        mutableStateOf("")
    }

    val selectedAppointment = selectedId?.let {
        appointmentStore.getAppointment(it)
    }

    when (screen) {

        "list" -> {

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    "Hashi — Appointments",
                    style = MaterialTheme.typography.headlineMedium
                )

                Button(
                    onClick = {
                        title = ""
                        date = ""
                        time = ""
                        doctor = ""
                        location = ""
                        notes = ""
                        feedback = null
                        screen = "add"
                    }
                ) {
                    Text("Add Appointment")
                }

                if (appointmentIds.isEmpty()) {
                    Text("No appointments saved yet.")
                }

                appointmentIds.forEach { id ->

                    val appointment =
                        appointmentStore.getAppointment(id)

                    if (appointment != null) {

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {

                                Text(
                                    appointment.title,
                                    style =
                                        MaterialTheme.typography.titleMedium
                                )

                                Text(
                                    "${appointment.date} at " +
                                            appointment.time
                                )

                                Button(
                                    onClick = {
                                        selectedId = appointment.id
                                        feedback = null
                                        screen = "details"
                                    }
                                ) {
                                    Text("View Appointment")
                                }
                            }
                        }
                    }
                }
            }
        }

        "add" -> {

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    "Add Appointment",
                    style = MaterialTheme.typography.headlineMedium
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Appointment Title") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    placeholder = { Text("2026-12-10") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Time (HH:mm)") },
                    placeholder = { Text("10:30") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = doctor,
                    onValueChange = { doctor = it },
                    label = { Text("Doctor / Provider") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )

                feedback?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {

                        val appointment = HashiAppointment(
                            id = UUID.randomUUID().toString(),
                            title = title.trim(),
                            date = date.trim(),
                            time = time.trim(),
                            doctor = doctor.trim(),
                            location = location.trim(),
                            notes = notes.trim()
                        )

                        if (
                            appointmentStore.saveAppointment(
                                appointment
                            )
                        ) {

                            if (index.addId(appointment.id)) {
                                appointmentIds = index.getIds()
                                selectedId = appointment.id
                                feedback = null
                                screen = "details"
                            } else {
                                feedback =
                                    "Could not update appointment list."
                            }

                        } else {
                            feedback =
                                "Enter a title, valid date " +
                                        "(YYYY-MM-DD), and time (HH:mm)."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Appointment")
                }

                OutlinedButton(
                    onClick = {
                        feedback = null
                        screen = "list"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel")
                }
            }
        }

        "details" -> {

            if (selectedAppointment == null) {

                Column(
                    modifier = modifier.padding(16.dp)
                ) {

                    Text("Appointment not found.")

                    TextButton(
                        onClick = { screen = "list" }
                    ) {
                        Text("Back")
                    }
                }

            } else {

                Column(
                    modifier = modifier.fillMaxSize()
                ) {

                    HashiAppointmentDetailsContent(
                        appointment = selectedAppointment,
                        onBack = {
                            feedback = null
                            screen = "list"
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Button(
                            onClick = {
                                feedback = null
                                screen = "timing"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Set Reminder Timing")
                        }

                        Button(
                            onClick = {

                                val result =
                                    scheduler.scheduleReminder(
                                        selectedAppointment.id
                                    )

                                feedback = when (result) {

                                    HashiReminderResult.SCHEDULED_EXACT ->
                                        "Exact appointment alarm scheduled."

                                    HashiReminderResult.SCHEDULED_INEXACT ->
                                        "Appointment alarm scheduled. " +
                                                "Delivery may be delayed."

                                    HashiReminderResult.REMINDER_TIME_PASSED ->
                                        "Reminder time has already passed."

                                    HashiReminderResult.APPOINTMENT_NOT_FOUND ->
                                        "Appointment not found."

                                    HashiReminderResult.INVALID_APPOINTMENT_TIME ->
                                        "Invalid appointment date or time."

                                    HashiReminderResult.SCHEDULING_FAILED ->
                                        "Could not schedule the alarm."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Schedule Reminder")
                        }

                        OutlinedButton(
                            onClick = {

                                val cancelled =
                                    scheduler.cancelReminder(
                                        selectedAppointment.id
                                    )

                                feedback = if (cancelled) {
                                    "Appointment alarm cancelled."
                                } else {
                                    "Could not update alarm status."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel Reminder")
                        }

                        feedback?.let {
                            Text(
                                it,
                                style =
                                    MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        "timing" -> {

            if (selectedAppointment == null) {

                LaunchedEffect(Unit) {
                    screen = "list"
                }

            } else {

                HashiAppointmentReminderTimingContent(
                    appointment = selectedAppointment,
                    initialMinutes =
                        timingStore.getLeadTime(
                            selectedAppointment.id
                        ),
                    onSave = { minutes ->

                        val saved =
                            timingStore.saveLeadTime(
                                selectedAppointment.id,
                                minutes
                            )

                        if (saved) {

                            val result =
                                scheduler.scheduleReminder(
                                    selectedAppointment.id
                                )

                            feedback = when (result) {

                                HashiReminderResult.SCHEDULED_EXACT ->
                                    "Reminder timing saved. " +
                                            "Exact alarm scheduled."

                                HashiReminderResult.SCHEDULED_INEXACT ->
                                    "Reminder timing saved. " +
                                            "Alarm may be delayed."

                                else ->
                                    "Timing saved, but the " +
                                            "alarm could not be scheduled."
                            }

                            screen = "details"
                        }

                        saved
                    },
                    onCancel = {
                        screen = "details"
                    },
                    modifier = modifier
                )
            }
        }
    }
}
