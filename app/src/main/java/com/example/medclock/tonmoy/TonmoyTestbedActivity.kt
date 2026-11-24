
package com.example.medclock.tonmoy

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.medclock.data.SavedMedication

/**
 * Separate debug testbed for Tonmoy's Iteration 1 features.
 *
 * Does not edit the original MedClock medication records.
 */
class TonmoyTestbedActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                TonmoyTestbedScreen()
            }
        }
    }
}

@Composable
private fun TonmoyTestbedScreen() {

    val context = LocalContext.current

    val demoPreferences = remember(context) {
        context.getSharedPreferences(
            "tonmoy_medication_edit_testbed",
            Context.MODE_PRIVATE
        )
    }

    var page by rememberSaveable {
        mutableStateOf("menu")
    }

    var message by remember {
        mutableStateOf<String?>(null)
    }

    var demoMedication by remember(demoPreferences) {
        mutableStateOf(
            SavedMedication(
                id = "tonmoy-test-medication",
                name = demoPreferences.getString(
                    "name",
                    "Paracetamol"
                ) ?: "Paracetamol",
                dosage = demoPreferences.getString(
                    "dosage",
                    "500 mg"
                ) ?: "500 mg"
            )
        )
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {

        if (page != "menu") {

            TextButton(
                onClick = {
                    page = "menu"
                },
                modifier = Modifier.padding(8.dp)
            ) {
                Text("Back to Tonmoy Testbed")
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
                        "Tonmoy Feature Testbed",
                        style =
                            MaterialTheme.typography.headlineMedium
                    )

                    Text(
                        "Test medication editing, upcoming " +
                                "appointments, and notifications."
                    )

                    HorizontalDivider()

                    Button(
                        onClick = {
                            page = "edit"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Medication Edit Feature")
                    }

                    Button(
                        onClick = {
                            page = "appointments"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Upcoming Appointments")
                    }

                    Button(
                        onClick = {
                            page = "notifications"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Appointment Notifications")
                    }

                    HorizontalDivider()

                    if (
                        Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.S
                    ) {

                        OutlinedButton(
                            onClick = {

                                val alarmManager =
                                    context.getSystemService(
                                        Context.ALARM_SERVICE
                                    ) as AlarmManager

                                if (
                                    alarmManager
                                        .canScheduleExactAlarms()
                                ) {

                                    message =
                                        "Exact alarm access is already allowed."

                                } else {

                                    val intent = Intent(
                                        Settings
                                            .ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse(
                                            "package:${context.packageName}"
                                        )
                                    )

                                    runCatching {
                                        context.startActivity(intent)
                                    }.onFailure {

                                        message =
                                            "Open MedClock's Alarms " +
                                                    "and reminders settings."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Exact Alarm Settings")
                        }
                    }

                    Text(
                        "Notification permission can be " +
                                "requested from the Appointment " +
                                "Notifications screen.",
                        style =
                            MaterialTheme.typography.bodySmall
                    )

                    message?.let {
                        Text(it)
                    }
                }
            }

            "edit" -> {

                TonmoyMedicationEditFeature(
                    medication = demoMedication,

                    onSave = { medicationId,
                               newName,
                               newDosage ->

                        if (
                            medicationId !=
                            demoMedication.id
                        ) {

                            false

                        } else {

                            val saved =
                                demoPreferences.edit()
                                    .putString(
                                        "name",
                                        newName
                                    )
                                    .putString(
                                        "dosage",
                                        newDosage
                                    )
                                    .commit()

                            if (saved) {

                                demoMedication =
                                    demoMedication.copy(
                                        name = newName,
                                        dosage = newDosage
                                    )
                            }

                            saved
                        }
                    },

                    onBack = {
                        page = "menu"
                    },

                    modifier = Modifier.weight(1f)
                )
            }

            "appointments" -> {

                TonmoyUpcomingAppointmentsScreen(
                    modifier = Modifier.weight(1f)
                )
            }

            "notifications" -> {

                TonmoyAppointmentNotificationScreen(
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
