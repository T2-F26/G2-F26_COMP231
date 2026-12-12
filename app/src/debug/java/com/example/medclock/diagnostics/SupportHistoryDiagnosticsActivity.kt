package com.example.medclock.diagnostics

import com.example.medclock.history.LocalDoseHistoryStore
import com.example.medclock.history.DoseHistoryUpdate

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.medclock.support.ConfiguredTechnicalSupportDetails
import com.example.medclock.screens.DoseHistoryDetailsScreen
import com.example.medclock.ui.theme.MedClockTheme
import org.json.JSONArray
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

class SupportHistoryDiagnosticsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MedClockTheme { SupportHistoryDiagnostics() } }
    }
}

@Composable
private fun SupportHistoryDiagnostics() {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("medclock_diagnostics_samples", Context.MODE_PRIVATE)
    }
    val store = remember(preferences) { LocalDoseHistoryStore(preferences) }
    var page by rememberSaveable { mutableStateOf("support") }
    var selectedId by rememberSaveable { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var tracking by rememberSaveable { mutableStateOf(true) }
    var notice by rememberSaveable { mutableStateOf("") }
    val history = remember(refresh) { JSONArray(store.loadJson()) }
    val records = (0 until history.length()).mapNotNull { history.optJSONObject(it) }
    val selected = records.firstOrNull { it.optString("doseId") == selectedId }

    fun recordAction(action: String) {
        val id = preferences.getString("historySampleDose", "").orEmpty()
        val scheduled = preferences.getLong("historySampleScheduled", 0)
        val delivered = preferences.getLong("historySampleDelivered", 0)
        if (id.isBlank()) {
            notice = "Create a sample dose first."
            return
        }
        val saved = when (action) {
            "Taken" -> store.recordTaken(id, "sample-medication", "Sample medication", scheduled)
            "Not Taken" -> store.recordNotTaken(id, "sample-medication", "Sample medication", scheduled)
            else -> store.recordMissed(id, "sample-medication", "Sample medication", scheduled, delivered, tracking)
        }
        refresh++
        notice = if (saved) "Action handled. Check the saved status below."
            else "No change: the action is not eligible or the saved data is invalid."
    }

    Scaffold { innerPadding ->
        if (page == "details" && selected != null) {
            Box(Modifier.padding(innerPadding)) {
                DoseHistoryDetailsScreen(
                    medicationName = selected.getString("medicationName"),
                    scheduledTime = formattedTime(selected.getLong("scheduledTime")),
                    responseStatus = selected.getString("status"),
                    responseTime = if (selected.isNull("responseTime")) null
                        else formattedTime(selected.getLong("responseTime")),
                    onBack = { page = "history" }
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (page == "support") {
                    Text("US-25: technical support details")
                    ConfiguredTechnicalSupportDetails()
                    Button(onClick = { page = "history" }) { Text("Open dose history diagnostics") }
                } else {
                    Text("US-26, US-27 and US-28: sample dose history")
                    Text("Sample data uses separate test storage.")
                    OutlinedButton(onClick = { page = "support" }) { Text("Support details") }
                    Button(onClick = {
                        val now = System.currentTimeMillis()
                        val saved = preferences.edit().putString("historySampleDose", UUID.randomUUID().toString())
                            .putLong("historySampleScheduled", now).putLong("historySampleDelivered", now).commit()
                        notice = if (saved) "New sample dose is ready." else "Sample could not be saved."
                    }) { Text("New sample dose") }
                    Button(onClick = { recordAction("Taken") }) { Text("Record Taken") }
                    Button(onClick = { recordAction("Not Taken") }) { Text("Record Not Taken") }
                    Text("Automatic unanswered-reminder tracking")
                    Switch(checked = tracking, onCheckedChange = { tracking = it })
                    OutlinedButton(onClick = {
                        if (preferences.contains("historySampleDose")) {
                            val saved = preferences.edit().putLong("historySampleDelivered",
                                System.currentTimeMillis() - DoseHistoryUpdate.MISSED_DELAY_MILLIS).commit()
                            notice = if (saved) "Sample delivery time is five minutes ago." else "Sample could not be changed."
                        } else notice = "Create a sample dose first."
                    }) { Text("Set sample delivery to five minutes ago") }
                    Button(onClick = { recordAction("Missed") }) { Text("Check unanswered sample reminder") }
                    Text(notice)
                    Text("Saved records: ${records.size}")
                    records.forEach { record ->
                        OutlinedButton(onClick = {
                            selectedId = record.getString("doseId")
                            page = "details"
                        }) { Text("${record.getString("status")} — ${formattedTime(record.getLong("scheduledTime"))}") }
                    }
                }
            }
        }
    }
}

private fun formattedTime(value: Long): String = Instant.ofEpochMilli(value)
    .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
