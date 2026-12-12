package com.example.medclock.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationNotificationSetupUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun setupHasOneScheduleAndNoSeparateReminderCard() {
        compose.setContent { MedClockTheme { MedicationSetupScreen({ true }, {}) } }
        compose.onNodeWithText("Medication Schedule").assertExists()
        compose.onNodeWithText("Reminders").assertDoesNotExist()
        compose.onNodeWithTag("setupNotifyMe").assertDoesNotExist()
        compose.onNodeWithTag("setupAdvancedNotifications").assertDoesNotExist()
    }

    @Test fun addingDoseDoesNotRevealSeparateNotificationInputs() {
        compose.setContent { MedClockTheme { MedicationSetupScreen({ true }, {}) } }
        compose.onNodeWithTag("addMedicationDose").performScrollTo().performClick()
        compose.onNodeWithTag("setupDoseTime0-change").assertExists()
        compose.onNodeWithTag("setupDoseQuantity0").assertExists()
        compose.onNodeWithTag("setupNotifyMe").assertDoesNotExist()
        compose.onNodeWithTag("setupAdvancedNotifications").assertDoesNotExist()
        compose.onNodeWithTag("setupCustomAlerts").assertDoesNotExist()
        compose.onNodeWithTag("setupAlertTime0").assertDoesNotExist()
    }

    @Test fun appSettingsProvidesNotificationEntry() {
        var opened = false
        compose.setContent { MedClockTheme { AppSettingsMenu({}, { opened = true }, {}, {}) } }
        compose.onNodeWithText("Display & text").assertExists()
        compose.onNodeWithTag("openMedicationNotifications").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }
}
