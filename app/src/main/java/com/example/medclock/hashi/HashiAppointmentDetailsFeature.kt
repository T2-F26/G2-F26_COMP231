package com.example.medclock.hashi

import android.content.Context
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class HashiAppointment(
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
 * Keeps Hashi's appointment data separate from
 * existing MedClock medication storage.
 */
class HashiAppointmentStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            "hashi_appointment_records",
            Context.MODE_PRIVATE
        )

    private fun key(id: String): String {
        return "appointment_${id.trim()}"
    }

    /**
     * Save an appointment.
     * Returns false for invalid appointment data.
     */
    fun saveAppointment(
        appointment: HashiAppointment
    ): Boolean {

        if (
            appointment.id.isBlank() ||
            appointment.title.isBlank()
        ) {
            return false
        }

        val validDate = runCatching {
            LocalDate.parse(appointment.date)
        }.isSuccess

        val validTime = runCatching {
            LocalTime.parse(appointment.time)
        }.isSuccess

        if (!validDate || !validTime) {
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
            .putString(
                key(appointment.id),
                json.toString()
            )
            .commit()
    }

    /**
     * Retrieve one appointment by its unique ID.
     * Returns null if the appointment is not found.
     */
    fun getAppointment(
        appointmentId: String
    ): HashiAppointment? {

        if (appointmentId.isBlank()) {
            return null
        }

        val json = preferences.getString(
            key(appointmentId),
            null
        ) ?: return null

        return runCatching {

            val item = JSONObject(json)

            HashiAppointment(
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
fun HashiAppointmentDetailsScreen(
    appointmentId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val store = remember(context) {
        HashiAppointmentStore(context)
    }

    val appointment = remember(
        appointmentId,
        store
    ) {
        store.getAppointment(appointmentId)
    }

    HashiAppointmentDetailsContent(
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
fun HashiAppointmentDetailsContent(
    appointment: HashiAppointment?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(16.dp)
    ) {

        TextButton(
            onClick = onBack
        ) {
            Text("Back to Appointments")
        }

        Text(
            text = "Appointment Details",
            style = MaterialTheme.typography.headlineMedium
        )

        HorizontalDivider()

        if (appointment == null) {

            Text(
                text = "Appointment not found.",
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = "The selected appointment may " +
                        "have been removed or is unavailable.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

        } else {

            AppointmentDetailRow(
                label = "Appointment",
                value = appointment.title
            )

            AppointmentDetailRow(
                label = "Date",
                value = formatAppointmentDate(
                    appointment.date
                )
            )

            AppointmentDetailRow(
                label = "Time",
                value = formatAppointmentTime(
                    appointment.time
                )
            )

            AppointmentDetailRow(
                label = "Doctor / Provider",
                value = appointment.doctor.ifBlank {
                    "Not specified"
                }
            )

            AppointmentDetailRow(
                label = "Location",
                value = appointment.location.ifBlank {
                    "Not specified"
                }
            )

            AppointmentDetailRow(
                label = "Notes",
                value = appointment.notes.ifBlank {
                    "No notes added"
                }
            )
        }
    }
}

@Composable
private fun AppointmentDetailRow(
    label: String,
    value: String
) {

    Column(
        verticalArrangement =
            Arrangement.spacedBy(4.dp)
    ) {

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

private fun formatAppointmentDate(
    date: String
): String {

    return runCatching {

        LocalDate.parse(date).format(
            DateTimeFormatter.ofPattern("MMM d, yyyy")
        )

    }.getOrDefault(date)
}

private fun formatAppointmentTime(
    time: String
): String {

    return runCatching {

        LocalTime.parse(time).format(
            DateTimeFormatter.ofPattern("h:mm a")
        )

    }.getOrDefault(time)
}

/**
 * Preview with example appointment information.
 * Preview data is not written to storage.
 */
@Preview(showBackground = true)
@Composable
private fun HashiAppointmentDetailsPreview() {

    MaterialTheme {

        HashiAppointmentDetailsContent(
            appointment = HashiAppointment(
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
