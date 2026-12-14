package com.example.medclock.appointments

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.migratedPreferences
import com.example.medclock.reminders.displayClockTime
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSectionCard
import com.example.medclock.ui.theme.MedSymbol
import org.json.JSONObject

/**
 * On-device persistence implementation for appointment records backed by [SharedPreferences].
 *
 * Stores appointment data independently of medication records.
 *
 * @param context Application context used to retrieve shared preferences.
 */
class AppointmentStore(context: Context) : AppointmentPersistence {

    private val preferences = migratedPreferences(context, "appointment_records")

    private fun key(id: String): String = "appointment_${id.trim()}"

    /**
     * Persists or updates an appointment record.
     *
     * @param appointment The [Appointment] to save.
     * @return `true` if saved successfully; `false` if input is invalid or commit failed.
     */
    override fun saveAppointment(appointment: Appointment): Boolean {
        if (appointment.id.isBlank() || appointment.title.isBlank()) {
            return false
        }

        if (AppointmentValidator.validate(
                appointment.doctor,
                appointment.location,
                appointment.date,
                appointment.time
            ).isNotEmpty()
        ) {
            return false
        }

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
            .putString(key(appointment.id), json.toString())
            .commit()
    }

    /**
     * Updates contact details (doctor, location, notes) without altering visit date or time.
     *
     * @param appointmentId Unique identifier of the appointment.
     * @param doctor Updated doctor name.
     * @param location Updated location description.
     * @param notes Updated notes text.
     * @return `true` if update succeeded; `false` otherwise.
     */
    override fun updateContactDetails(
        appointmentId: String,
        doctor: String,
        location: String,
        notes: String
    ): Boolean {
        val original = getAppointment(appointmentId) ?: return false
        if (AppointmentValidator.validate(doctor, location, original.date, original.time).isNotEmpty()) {
            return false
        }
        return saveAppointment(
            original.copy(
                title = if (original.title == original.doctor || original.title.isBlank()) doctor.trim() else original.title,
                doctor = doctor.trim(),
                location = location.trim(),
                notes = notes.trim()
            )
        )
    }

    /**
     * Removes the specified appointment record from storage.
     *
     * @param appointmentId Unique identifier of the appointment to delete.
     * @return `true` if the record existed and was removed; `false` otherwise.
     */
    fun deleteAppointment(appointmentId: String): Boolean {
        if (getAppointment(appointmentId) == null) return false
        return preferences.edit().remove(key(appointmentId)).commit()
    }

    /**
     * Retrieves all saved appointment records from storage.
     *
     * @return List of all stored [Appointment] instances.
     */
    fun getAppointments(): List<Appointment> = preferences.all.keys
        .filter { it.startsWith("appointment_") }
        .mapNotNull { getAppointment(it.removePrefix("appointment_")) }

    /**
     * Retrieves a single appointment record by its ID.
     *
     * @param appointmentId Unique identifier of the target appointment.
     * @return The [Appointment] record if found and valid; `null` otherwise.
     */
    override fun getAppointment(appointmentId: String): Appointment? {
        if (appointmentId.isBlank()) {
            return null
        }

        val json = preferences.getString(key(appointmentId), null) ?: return null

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
 * Stateful composable that loads an appointment by ID and presents its details.
 *
 * @param appointmentId ID of the appointment to view.
 * @param onBack Callback invoked when the user taps the Back button.
 * @param modifier Layout modifier.
 */
@Composable
fun AppointmentDetailsScreen(
    appointmentId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember(context) { AppointmentStore(context) }
    val appointment = remember(appointmentId, store) { store.getAppointment(appointmentId) }

    AppointmentDetailsContent(
        appointment = appointment,
        onBack = onBack,
        modifier = modifier
    )
}

/**
 * Render component displaying appointment information, cards, and optional reminder actions.
 * Supports missing appointment state gracefully.
 *
 * @param appointment The [Appointment] to render, or `null` if not found.
 * @param onBack Navigation callback when back action is triggered.
 * @param modifier Layout modifier.
 * @param reminderContent Additional Compose content slot for reminder controls or options.
 */
@Composable
fun AppointmentDetailsContent(
    appointment: Appointment?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    reminderContent: @Composable () -> Unit = {}
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
            MedClockIcon(MedSymbol.Back)
            Spacer(Modifier.width(8.dp))
            Text("Back")
        }
        if (appointment == null) {
            Text("Appointment not found.", style = MaterialTheme.typography.titleLarge)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MedClockIcon(MedSymbol.Calendar, Modifier.size(40.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            appointment.doctor.ifBlank { appointment.title },
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(displayAppointmentDate(appointment.date), style = MaterialTheme.typography.bodyLarge)
                        Text(displayClockTime(appointment.time, is24Hour), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            MedSectionCard("Location", MedSymbol.Location) {
                Text(
                    appointment.location.ifBlank { "Not specified" },
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            if (appointment.notes.isNotBlank()) {
                MedSectionCard("Notes", MedSymbol.Notes) {
                    Text(appointment.notes, style = MaterialTheme.typography.bodyLarge)
                }
            }
            reminderContent()
        }
    }
}

/** Preview component displaying sample appointment content. */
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
