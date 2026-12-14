package com.example.medclock.appointments

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.data.migratedPreferences
import com.example.medclock.reminders.displayClockTime
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedIconTile
import com.example.medclock.ui.theme.MedSymbol
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/**
 * Data model for upcoming appointment items.
 *
 * @property id Unique identifier.
 * @property doctorName Doctor or provider name.
 * @property date ISO date string (`YYYY-MM-DD`).
 * @property time 24-hour time string (`HH:mm`).
 * @property location Optional location description.
 * @property notes Optional visit notes.
 */
data class UpcomingAppointment(
    val id: String,
    val doctorName: String,
    val date: String,
    val time: String,
    val location: String,
    val notes: String
) {
    /** Parses date and time into a [LocalDateTime] instance. */
    fun dateTime(): LocalDateTime? {
        return runCatching {
            LocalDateTime.of(
                LocalDate.parse(date),
                LocalTime.parse(time)
            )
        }.getOrNull()
    }
}

/**
 * Standalone storage manager for upcoming appointment records.
 *
 * @param context Application context used for preferences access.
 */
class UpcomingAppointmentStore(context: Context) {

    private val preferences = migratedPreferences(context, "upcoming_appointment_records")
    private val storageKey = "appointments"

    /** Retrieves all saved upcoming appointments. */
    fun getAppointments(): List<UpcomingAppointment> {
        val saved = preferences.getString(storageKey, "[]") ?: "[]"

        return runCatching {
            val array = JSONArray(saved)
            (0 until array.length()).mapNotNull { index ->
                runCatching {
                    val item = array.getJSONObject(index)
                    UpcomingAppointment(
                        id = item.getString("id"),
                        doctorName = item.getString("doctorName"),
                        date = item.getString("date"),
                        time = item.getString("time"),
                        location = item.optString("location"),
                        notes = item.optString("notes")
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    /** Adds a new upcoming appointment to storage. */
    fun addAppointment(
        doctorName: String,
        date: String,
        time: String,
        location: String,
        notes: String
    ): Boolean {
        if (doctorName.isBlank()) return false

        val appointment = UpcomingAppointment(
            id = UUID.randomUUID().toString(),
            doctorName = doctorName.trim(),
            date = date.trim(),
            time = time.trim(),
            location = location.trim(),
            notes = notes.trim()
        )

        val appointmentTime = appointment.dateTime() ?: return false
        if (!appointmentTime.isAfter(LocalDateTime.now())) {
            return false
        }

        val updated = getAppointments() + appointment
        val array = JSONArray()

        updated.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("doctorName", item.doctorName)
                    put("date", item.date)
                    put("time", item.time)
                    put("location", item.location)
                    put("notes", item.notes)
                }
            )
        }

        return preferences.edit()
            .putString(storageKey, array.toString())
            .commit()
    }
}

/**
 * Standalone upcoming appointments workflow screen.
 *
 * @param modifier Layout modifier.
 */
@Composable
fun UpcomingAppointmentsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { UpcomingAppointmentStore(context) }
    var appointments by remember(store) { mutableStateOf(store.getAppointments()) }
    var screen by rememberSaveable { mutableStateOf("list") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var doctor by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val upcoming = appointments
        .filter { it.dateTime()?.isAfter(LocalDateTime.now()) == true }
        .sortedBy { it.dateTime() }

    when (screen) {
        "list" -> {
            UpcomingAppointmentsList(
                appointments = upcoming,
                onAdd = {
                    doctor = ""
                    date = ""
                    time = ""
                    location = ""
                    notes = ""
                    error = null
                    screen = "add"
                },
                onSelect = { appointment ->
                    selectedId = appointment.id
                    screen = "details"
                },
                onRefresh = { appointments = store.getAppointments() },
                modifier = modifier
            )
        }

        "add" -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add New Appointment", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(
                    value = doctor,
                    onValueChange = { doctor = it },
                    label = { Text("Doctor's Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    placeholder = { Text("2026-12-10") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Time (HH:mm)") },
                    placeholder = { Text("10:30") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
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
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = {
                        val validTimeFormat = Regex("""(?:[01]\d|2[0-3]):[0-5]\d""").matches(time.trim())
                        val parsedDateTime = if (validTimeFormat) {
                            runCatching {
                                LocalDateTime.of(
                                    LocalDate.parse(date.trim()),
                                    LocalTime.parse(time.trim())
                                )
                            }.getOrNull()
                        } else {
                            null
                        }

                        when {
                            doctor.isBlank() -> {
                                error = "Enter the doctor's name."
                            }
                            parsedDateTime == null -> {
                                error = "Enter a valid date and time."
                            }
                            !parsedDateTime.isAfter(LocalDateTime.now()) -> {
                                error = "Choose a future appointment."
                            }
                            store.addAppointment(
                                doctorName = doctor,
                                date = date,
                                time = time,
                                location = location,
                                notes = notes
                            ) -> {
                                appointments = store.getAppointments()
                                error = null
                                screen = "list"
                            }
                            else -> {
                                error = "Could not save the appointment."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Appointment")
                }
                OutlinedButton(
                    onClick = {
                        error = null
                        screen = "list"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel")
                }
            }
        }

        "details" -> {
            val appointment = appointments.firstOrNull { it.id == selectedId }
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TextButton(onClick = { screen = "list" }) {
                    Text("Back to Appointments")
                }
                Text("Appointment Details", style = MaterialTheme.typography.headlineMedium)
                if (appointment == null) {
                    Text("Appointment not found.")
                } else {
                    Text("Doctor: ${appointment.doctorName}")
                    Text("Date: ${appointment.date}")
                    Text("Time: ${appointment.time}")
                    Text("Location: " + appointment.location.ifBlank { "Not specified" })
                    Text("Notes: " + appointment.notes.ifBlank { "No notes" })
                }
            }
        }
    }
}

/**
 * Scrollable list displaying upcoming appointments and empty state when no visits are scheduled.
 *
 * @param appointments List of upcoming appointments.
 * @param onAdd Callback when add appointment button is clicked.
 * @param onSelect Callback when an appointment item card is tapped.
 * @param onRefresh Callback when list data is refreshed.
 * @param modifier Layout modifier.
 */
@Composable
fun UpcomingAppointmentsList(
    appointments: List<UpcomingAppointment>,
    onAdd: () -> Unit,
    onSelect: (UpcomingAppointment) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    LaunchedEffect(Unit) { onRefresh() }
    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Appointments", style = MaterialTheme.typography.headlineMedium) }
            if (appointments.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MedIconTile(MedSymbol.Calendar)
                            Text("No upcoming appointments", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            } else {
                items(appointments, key = { it.id }) { appointment ->
                    OutlinedCard(
                        onClick = { onSelect(appointment) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MedIconTile(MedSymbol.Calendar, Modifier.size(56.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(appointment.doctorName, style = MaterialTheme.typography.titleMedium)
                                Text(displayAppointmentDate(appointment.date), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    displayClockTime(appointment.time, is24Hour),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (appointment.location.isNotBlank()) {
                                    Text(appointment.location, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            MedClockIcon(MedSymbol.Chevron, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Button(
            onClick = onAdd,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 56.dp)
        ) {
            MedClockIcon(MedSymbol.Add)
            Spacer(Modifier.width(8.dp))
            Text("Add Appointment")
        }
    }
}

/** Preview for empty appointments list. */
@Preview(showBackground = true)
@Composable
private fun EmptyAppointmentsPreview() {
    MaterialTheme {
        UpcomingAppointmentsList(
            appointments = emptyList(),
            onAdd = {},
            onSelect = {},
            onRefresh = {}
        )
    }
}

/** Preview for saved upcoming appointments list. */
@Preview(showBackground = true)
@Composable
private fun SavedAppointmentsPreview() {
    MaterialTheme {
        UpcomingAppointmentsList(
            appointments = listOf(
                UpcomingAppointment(
                    id = "preview-1",
                    doctorName = "Dr. Smith",
                    date = "2027-02-12",
                    time = "10:30",
                    location = "Medical Clinic",
                    notes = "Bring medication list"
                )
            ),
            onAdd = {},
            onSelect = {},
            onRefresh = {}
        )
    }
}
