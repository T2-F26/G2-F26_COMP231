package com.example.medclock.diagnostics

import com.example.medclock.supply.LowSupplyNotifier
import com.example.medclock.supply.LowSupplyMessage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.medclock.screens.EstimatedRefillDateField
import com.example.medclock.ui.theme.MedClockTheme
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SupplyAppointmentDiagnosticsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MedClockTheme { SupplyAppointmentDiagnostics() } }
    }
}

@Composable
private fun SupplyAppointmentDiagnostics() {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("medclock_diagnostics_samples", Context.MODE_PRIVATE)
    }
    val source = remember(preferences) { LocalMedicationSupplyScheduleSource(preferences) }
    val appointmentStore = remember(preferences) { LocalAppointmentScheduleStore(preferences) }
    val notifier = remember(context) { LowSupplyNotifier(context) }
    var reload by remember { mutableStateOf(0) }
    val medication = remember(reload) { source.load("sample-medication") }
    val appointment = remember(reload) {
        val records = JSONArray(preferences.getString("appointments", "[]") ?: "[]")
        (0 until records.length()).mapNotNull { records.optJSONObject(it) }
            .firstOrNull { it.optString("id") == "sample-appointment" }
    }
    var date by rememberSaveable { mutableStateOf(appointment?.optString("date").orEmpty()) }
    var time by rememberSaveable { mutableStateOf(appointment?.optString("time").orEmpty()) }
    var estimatedDays by rememberSaveable { mutableStateOf("5") }
    var notice by rememberSaveable { mutableStateOf("") }

    fun postNotification() {
        val saved = source.load("sample-medication")
        val days = estimatedDays.trim().toIntOrNull()
        notice = if (saved == null) {
            "Load the sample records first."
        } else if (LowSupplyMessage.create(saved.medicationName, days) == null) {
            "A low-supply message needs a valid estimate from 0 to 7 days."
        } else if (notifier.show(saved.medicationId, saved.medicationName, days)) {
            "Notification posted. Open the notification drawer to check it."
        } else {
            "Notification was not posted. Check the app and channel notification settings."
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) postNotification() else notice = "Notification permission was denied. No notification was posted."
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Supply and appointment diagnostics")
            Text("US-13, US-14 and US-18. These controls use separate sample records.")
            Button(
                onClick = {
                    val originalDate = LocalDate.now().plusDays(2).toString()
                    val sampleMedication = JSONObject().put("id", "sample-medication")
                        .put("name", "Sample medication").put("supplyQuantity", 30)
                        .put("supplyUnit", "tablets").put("dosage", "1")
                        .put("doseTimes", JSONArray().put("08:00").put("20:00"))
                        .put("stockUpdatedAtMillis", System.currentTimeMillis())
                    val sampleAppointment = JSONObject().put("id", "sample-appointment")
                        .put("doctorName", "Example doctor").put("date", originalDate)
                        .put("time", "09:00").put("notes", "Example test record")
                    if (preferences.edit()
                            .putString("medications", JSONArray().put(sampleMedication).toString())
                            .putString("appointments", JSONArray().put(sampleAppointment).toString()).commit()
                    ) {
                        date = originalDate
                        time = "09:00"
                        reload++
                        notice = "Sample records loaded."
                    } else notice = "Sample records could not be saved."
                },
                modifier = Modifier.testTag("seedIteration2Fixtures")
            ) { Text("Load sample records") }
            OutlinedButton(
                onClick = { reload++; notice = "Saved records reloaded." },
                modifier = Modifier.testTag("reloadIteration2Data")
            ) { Text("Reload saved records") }

            Text("US-13: saved supply and daily schedule")
            Text(
                medication?.let { "Supply: ${it.supplyQuantity ?: "Not recorded"} ${it.supplyUnit}" }
                    ?: "Supply: Not recorded",
                modifier = Modifier.testTag("iteration2SavedSupply")
            )
            Text(
                "Daily times: " + (medication?.doseTimes?.joinToString()?.ifBlank { "Not recorded" } ?: "Not recorded"),
                modifier = Modifier.testTag("iteration2DoseTimes")
            )
            EstimatedRefillDateField(value = fixtureRefillDate(medication))

            Text("US-14: low-supply notification")
            OutlinedTextField(
                value = estimatedDays, onValueChange = { estimatedDays = it },
                label = { Text("Estimated days from calculation (test input)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val saved = source.load("sample-medication")
                    if (saved == null || LowSupplyMessage.create(saved.medicationName, estimatedDays.toIntOrNull()) == null) {
                        postNotification()
                    } else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                            context, Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else postNotification()
                },
                modifier = Modifier.testTag("iteration2Notification")
            ) { Text("Post test notification") }

            Text("US-18: save appointment schedule changes")
            Text(
                appointment?.let { "Saved: ${it.optString("date")} ${it.optString("time")}" }
                    ?: "No sample appointment saved.",
                modifier = Modifier.testTag("iteration2StoredAppointmentDateTime")
            )
            OutlinedTextField(
                value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = time, onValueChange = { time = it }, label = { Text("Time (HH:mm)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (appointmentStore.save("sample-appointment", date, time)) {
                        reload++
                        notice = "Appointment changes saved."
                    } else notice = "Changes were not saved. Check the date, time and saved appointment."
                },
                modifier = Modifier.testTag("iteration2SaveAppointment")
            ) { Text("Save changes") }
            OutlinedButton(
                onClick = {
                    date = appointment?.optString("date").orEmpty()
                    time = appointment?.optString("time").orEmpty()
                    notice = "Draft changes cancelled."
                },
                modifier = Modifier.testTag("iteration2CancelAppointment")
            ) { Text("Cancel changes") }
            Text(notice, modifier = Modifier.testTag("iteration2Status"))
        }
    }
}

private fun fixtureRefillDate(record: MedicationSupplySchedule?): String {
    record ?: return "Not recorded"
    val quantity = record.supplyQuantity ?: return "Not recorded"
    val amount = record.dosage.toDoubleOrNull() ?: return "Not recorded"
    val savedAt = record.stockUpdatedAtMillis ?: return "Not recorded"
    if (!amount.isFinite() || amount <= 0 || record.doseTimes.isEmpty()) return "Not recorded"
    val days = quantity / (amount * record.doseTimes.size)
    if (!days.isFinite() || days > Int.MAX_VALUE) return "Not recorded"
    return Instant.ofEpochMilli(savedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        .plusDays(days.toLong()).toString()
}
