
package com.example.medclock.hashi

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.medclock.data.MedClockDemoMedicationStore

class HashiTestbedActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {

            MaterialTheme {

                val context = LocalContext.current

                val medicationStore = remember(context) {
                    MedClockDemoMedicationStore(context)
                }

                var page by rememberSaveable {
                    mutableStateOf("menu")
                }

                var selectedMedicationId by rememberSaveable {
                    mutableStateOf<String?>(null)
                }

                var message by rememberSaveable {
                    mutableStateOf<String?>(null)
                }

                val medications = remember(page) {
                    medicationStore.getMedications()
                }

                val selectedMedication =
                    medications.firstOrNull {
                        it.id == selectedMedicationId
                    }

                Column(
                    modifier = Modifier.fillMaxSize()
                ) {

                    if (page != "menu") {

                        TextButton(
                            onClick = {
                                page = "menu"
                            }
                        ) {
                            Text("Back to Hashi Testbed")
                        }
                    }

                    when (page) {

                        "menu" -> {

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(
                                        rememberScrollState()
                                    )
                                    .padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(16.dp)
                            ) {

                                Text(
                                    "Hashi Feature Testbed",
                                    style =
                                        MaterialTheme.typography
                                            .headlineMedium
                                )

                                Text(
                                    "Test appointment reminders, " +
                                            "medication supply, and " +
                                            "reminder saving."
                                )

                                message?.let {
                                    Text(it)
                                }

                                Button(
                                    onClick = {
                                        message = null
                                        page = "appointments"
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Appointment Features")
                                }

                                Button(
                                    onClick = {
                                        message = null
                                        page = "supply"
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Medication Supply")
                                }

                                Button(
                                    onClick = {
                                        message = null
                                        page = "medications"
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Medication Reminder Setup")
                                }

                                HorizontalDivider()

                                if (
                                    Build.VERSION.SDK_INT >=
                                    Build.VERSION_CODES.TIRAMISU
                                ) {

                                    OutlinedButton(
                                        onClick = {
                                            notificationPermission.launch(
                                                Manifest.permission
                                                    .POST_NOTIFICATIONS
                                            )
                                        },
                                        modifier =
                                            Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            "Request Notification Permission"
                                        )
                                    }
                                }

                                if (
                                    Build.VERSION.SDK_INT >=
                                    Build.VERSION_CODES.S
                                ) {

                                    OutlinedButton(
                                        onClick = {

                                            val intent = Intent(
                                                Settings
                                                    .ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                                            ).apply {

                                                data = Uri.parse(
                                                    "package:$packageName"
                                                )
                                            }

                                            runCatching {
                                                startActivity(intent)
                                            }.onFailure {
                                                message =
                                                    "Open Android Settings " +
                                                            "and allow alarms " +
                                                            "for MedClock."
                                            }
                                        },
                                        modifier =
                                            Modifier.fillMaxWidth()
                                    ) {
                                        Text("Exact Alarm Settings")
                                    }
                                }
                            }
                        }

                        "appointments" -> {

                            HashiAppointmentWorkflowScreen(
                                modifier = Modifier.weight(1f)
                            )
                        }

                        "supply" -> {

                            HashiMedicationSupplyScreen(
                                modifier = Modifier.weight(1f)
                            )
                        }

                        "medications" -> {

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(
                                        rememberScrollState()
                                    )
                                    .padding(16.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(12.dp)
                            ) {

                                Text(
                                    "Select Medication",
                                    style =
                                        MaterialTheme.typography
                                            .headlineSmall
                                )

                                if (medications.isEmpty()) {
                                    Text(
                                        "Add a medication in " +
                                                "MedClock first."
                                    )
                                }

                                medications.forEach { medication ->

                                    Button(
                                        onClick = {
                                            selectedMedicationId =
                                                medication.id
                                            page = "reminder"
                                        },
                                        modifier =
                                            Modifier.fillMaxWidth()
                                    ) {
                                        Text(medication.name)
                                    }
                                }
                            }
                        }

                        "reminder" -> {

                            if (selectedMedication == null) {

                                Text(
                                    "Medication not found.",
                                    modifier = Modifier.padding(16.dp)
                                )

                            } else {

                                HashiReminderSaveScreen(
                                    medicationId =
                                        selectedMedication.id,
                                    medicationName =
                                        selectedMedication.name,
                                    medicationUnit =
                                        selectedMedication.supplyUnit,
                                    onSaved = { doses ->

                                        message =
                                            "Saved ${doses.size} " +
                                                    "medication dose(s)."

                                        page = "menu"
                                    },
                                    onCancel = {
                                        page = "medications"
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
