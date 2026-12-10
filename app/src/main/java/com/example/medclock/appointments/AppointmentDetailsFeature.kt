package com.example.medclock.appointments

import com.example.medclock.data.migratedPreferences
import android.content.Context
import androidx.compose.ui.Alignment
import com.example.medclock.ui.theme.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import com.example.medclock.reminders.displayClockTime
import android.text.format.DateFormat

data class Appointment(
    val id: String,
    val title: String,
    val date: String,
    val time: String,
    val doctor: String = "",
    val location: String = "",
    val notes: String = ""
)

/**
 * Independent appointment storage.
 *
 * Keeps appointment data separate from
 * existing MedClock medication storage.
 */
class AppointmentStore(context: Context) {

    private val preferences =
        migratedPreferences(context, "appointment_records")

    private fun key(id: String): String {
        return "appointment_${id.trim()}"
    }

    /**
     * Save an appointment.
     * Returns false for invalid appointment data.
     */
    fun saveAppointment(
        appointment: Appointment
    ): Boolean {

        if (
            appointment.id.isBlank() ||
            appointment.title.isBlank()
        ) {
            return false
        }

        if (AppointmentValidator.validate(
                appointment.doctor, appointment.location,
                appointment.date, appointment.time
            ).isNotEmpty()) return false

        val json = JSONObject().apply {
            put("id", appointment.id.trim())
            put("title", appointment.title.trim())
            put("date", appointment.date)
            put("time", appointment.time)
            put("doctor", appointment.doctor.trim())
            put("location", appointment.location.trim())
            put("notes", appointment.notes.trim())
        }

        return preferences.edit()
            .putString(
                key(appointment.id),
                json.toString()
            )
            .commit()
    }

    /** Update contact information only. The visit and its alert timing stay unchanged. */
    fun updateContactDetails(
        appointmentId: String,
        doctor: String,
        location: String,
        notes: String
    ): Boolean {
        val original = getAppointment(appointmentId) ?: return false
        if (AppointmentValidator.validate(doctor, location, original.date, original.time).isNotEmpty()) {
            return false
        }
        return saveAppointment(original.copy(
            title = if (original.title == original.doctor || original.title.isBlank()) doctor.trim() else original.title,
            doctor = doctor.trim(),
            location = location.trim(),
            notes = notes.trim()
        ))
    }

    /** Remove the selected record. Receivers cannot deliver an alert for a missing record. */
    fun deleteAppointment(appointmentId: String): Boolean {
        if (getAppointment(appointmentId) == null) return false
        return preferences.edit().remove(key(appointmentId)).commit()
    }

    // Read the records themselves, avoiding a second index write on every save.
    fun getAppointments(): List<Appointment> = preferences.all.keys
        .filter { it.startsWith("appointment_") }
        .mapNotNull { getAppointment(it.removePrefix("appointment_")) }

    /**
     * Retrieve one appointment by its unique ID.
     * Returns null if the appointment is not found.
     */
    fun getAppointment(
        appointmentId: String
    ): Appointment? {

        if (appointmentId.isBlank()) {
            return null
        }

        val json = preferences.getString(
            key(appointmentId),
            null
        ) ?: return null

        return runCatching {

            val item = JSONObject(json)

            Appointment(
                id = item.getString("id"),
                title = item.getString("title"),
                date = item.getString("date"),
                time = item.getString("time"),
                doctor = item.optString("doctor", ""),
                location = item.optString("location", ""),
                notes = item.optString("notes", "")
            )

        }.getOrNull()
    }
}

/**
 * Loads the selected appointment from storage
 * and displays its saved details.
 */
@Composable
fun AppointmentDetailsScreen(
    appointmentId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val store = remember(context) {
        AppointmentStore(context)
    }

    val appointment = remember(
        appointmentId,
        store
    ) {
        store.getAppointment(appointmentId)
    }

    AppointmentDetailsContent(
        appointment = appointment,
        onBack = onBack,
        modifier = modifier
    )
}

/**
 * Displays appointment information.
 * Also supports a missing appointment state.
 */
@Composable
fun AppointmentDetailsContent(
    appointment: Appointment?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    reminderContent: @Composable () -> Unit = {}
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
            MedClockIcon(MedSymbol.Back)
            Spacer(Modifier.width(8.dp))
            Text("Back")
        }
        if (appointment == null) {
            Text("Appointment not found.", style = MaterialTheme.typography.titleLarge)
        } else {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MedClockIcon(MedSymbol.Calendar, Modifier.size(40.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(appointment.doctor.ifBlank { appointment.title }, style = MaterialTheme.typography.headlineSmall)
                        Text(displayAppointmentDate(appointment.date), style = MaterialTheme.typography.bodyLarge)
                        Text(displayClockTime(appointment.time, is24Hour), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            MedSectionCard("Location", MedSymbol.Calendar) {
                Text(appointment.location.ifBlank { "Not specified" }, style = MaterialTheme.typography.bodyLarge)
            }
            if (appointment.notes.isNotBlank()) {
                MedSectionCard("Notes", MedSymbol.Edit) {
                    Text(appointment.notes, style = MaterialTheme.typography.bodyLarge)
                }
            }
            reminderContent()
        }
    }
}

/**
 * Preview with example appointment information.
 * Preview data is not written to storage.
 */
@Preview(showBackground = true)
@Composable
private fun AppointmentDetailsPreview() {

    MaterialTheme {

        AppointmentDetailsContent(
            appointment = Appointment(
                id = "preview-appointment-1",
                title = "Annual Health Checkup",
                date = "2026-12-02",
                time = "10:30",
                doctor = "Dr. Smith",
                location = "Medical Clinic",
                notes = "Bring medication list"
            ),
            onBack = {}
        )
    }
}
