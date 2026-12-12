package com.example.medclock

import android.os.Bundle
import android.util.Log
import com.example.medclock.supply.LowSupplyCoordinator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.example.medclock.ui.theme.*
import com.example.medclock.screens.MedClockHome
import com.example.medclock.data.MedicationStore
import com.example.medclock.reminders.MedicationReminderScheduler
import com.example.medclock.screens.AppSettingsMenu
import com.example.medclock.screens.MedicationNotificationSettings
import com.example.medclock.support.SupportScreen
import com.example.medclock.history.DoseResponseController
import com.example.medclock.history.HistoryScreen
import com.example.medclock.appointments.AppointmentWorkflowScreen
import com.example.medclock.appointments.AppointmentReminderScheduler

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppointmentReminderScheduler(this).restoreReminders()
        DoseResponseController(this).restoreTimeouts()
        // Apply the notification-time upgrade before showing any medication records.
        runCatching {
            if (MedicationStore(this).getMedications().any { it.reminderOverrides.isNotEmpty() }) {
                MedicationReminderScheduler(this).restoreAllReminders()
            }
        }.onFailure { Log.w("MedClock", "Could not reset previous notification times", it) }
        setContent { MedClockTheme { MedClockMainScreen() } }
    }

    override fun onResume() {
        super.onResume()
        runCatching { LowSupplyCoordinator(this).refresh() }
            .onFailure { Log.w("MedClock", "Could not restore low-supply reminders", it) }
    }
}

@Composable
fun MedClockMainScreen(modifier: Modifier = Modifier) {
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val context = LocalContext.current
    val appearance = remember(context) { AppearancePreferences(context) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var showSupport by rememberSaveable { mutableStateOf(false) }
    val mainContentState = rememberSaveableStateHolder()
    val closeSupport = { showSupport = false; showSettings = true }
    // Register before the nested Support screens, which handle their own Back actions.
    BackHandler(enabled = showSupport, onBack = closeSupport)
    LaunchedEffect(selectedTab) {
        if (selectedTab !in listOf(0, 1, 3)) selectedTab = 0
    }
    var reminderSettingsRevision by rememberSaveable { mutableIntStateOf(0) }

    AppearanceScale(appearance) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = Color(0xFF006B60)
                        ) {
                            Image(painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null, modifier = Modifier.fillMaxSize())
                        }
                        Text("MedClock", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        if (!showSupport) {
                            IconButton(onClick = { showSettings = true }, modifier = Modifier.size(56.dp)) {
                                Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings",
                                    modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!showSupport) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                        icon = { MedClockIcon(MedSymbol.Medication) }, label = { Text("Medications", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                        icon = { MedClockIcon(MedSymbol.Calendar) }, label = { Text("Appointments", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                    NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 },
                        icon = { MedClockIcon(MedSymbol.Clock) }, label = { Text("History", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (showSupport) {
                    SupportScreen(Modifier.fillMaxSize(), onBack = closeSupport)
                } else {
                    mainContentState.SaveableStateProvider("mainTabs") {
                        when (selectedTab) {
                            1 -> AppointmentWorkflowScreen(Modifier.fillMaxSize())
                            3 -> HistoryScreen(Modifier.fillMaxSize())
                            else -> MedClockHome(Modifier.fillMaxSize(), reminderSettingsRevision)
                        }
                    }
                }
            }
        }
        if (showSettings) {
            AppSettingsMenu(
                onDisplay = { showSettings = false; showAppearance = true },
                onNotifications = { showSettings = false; showNotifications = true },
                onSupport = { showSettings = false; showSupport = true },
                onClose = { showSettings = false }
            )
        }
        if (showAppearance) {
            AppearanceSettingsDialog(appearance, onClose = { showAppearance = false; showSettings = true })
        }
        if (showNotifications) {
            MedicationNotificationSettings(onClose = {
                reminderSettingsRevision++
                showNotifications = false
                showSettings = true
            })
        }
    }
}
