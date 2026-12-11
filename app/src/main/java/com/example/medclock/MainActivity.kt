package com.example.medclock

import android.os.Bundle
import android.util.Log
import com.example.medclock.supply.LowSupplyCoordinator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.example.medclock.ui.theme.*
import com.example.medclock.screens.MedClockHome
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
                        IconButton(onClick = { showAppearance = true }, modifier = Modifier.size(56.dp)) {
                            Icon(painterResource(R.drawable.ic_settings), contentDescription = "Display and text settings",
                                modifier = Modifier.size(28.dp))
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                        icon = { MedClockIcon(MedSymbol.Medication) }, label = { Text("Medications", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                        icon = { MedClockIcon(MedSymbol.Calendar) }, label = { Text("Appointments", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 },
                        icon = { Icon(painterResource(R.drawable.ic_support), contentDescription = null, modifier = Modifier.size(24.dp)) },
                        label = { Text("Support", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                    NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 },
                        icon = { MedClockIcon(MedSymbol.Clock) }, label = { Text("History", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) })
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selectedTab) {
                    0 -> MedClockHome(Modifier.fillMaxSize())
                    1 -> AppointmentWorkflowScreen(Modifier.fillMaxSize())
                    2 -> SupportScreen(Modifier.fillMaxSize())
                    3 -> HistoryScreen(Modifier.fillMaxSize())
                }
            }
        }
        if (showAppearance) {
            AppearanceSettingsDialog(appearance, onClose = { showAppearance = false })
        }
    }
}
