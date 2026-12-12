package com.example.medclock.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationManagementUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun saveEnablesOnlyForAnActualChangeAndDisablesAfterReverting() {
        var saves = 0
        compose.setContent {
            MedClockTheme {
                EditMedicationDetailsScreen("Sample", "200", "mg", { _, _, _ -> saves++ }, {})
            }
        }
        compose.onNodeWithTag("saveEditMedication").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("medicationNameInput").performTextReplacement("Updated")
        compose.onNodeWithTag("saveEditMedication").assertIsEnabled()
        compose.onNodeWithTag("medicationNameInput").performTextReplacement("Sample")
        compose.onNodeWithTag("saveEditMedication").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(0, saves) }
    }

    @Test fun cancelDoesNotCommitDraft() {
        var saves = 0
        var cancelled = false
        compose.setContent {
            MedClockTheme {
                EditMedicationDetailsScreen("Sample", "200", "mg", { _, _, _ -> saves++ }, { cancelled = true })
            }
        }
        compose.onNodeWithTag("medicationNameInput").performTextReplacement("Updated")
        compose.onNodeWithTag("cancelEditMedication").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(cancelled); assertEquals(0, saves) }
    }

    @Test fun settingsShowsOnlyNotificationToggle() {
        compose.setContent {
            MedClockTheme {
                MedicationReminderControls("sample", "Sample", true, true, {})
            }
        }
        compose.onNodeWithText("At scheduled dose times").assertExists()
        compose.onNodeWithTag("medicationReminderToggle:sample").assertIsOn()
        compose.onNodeWithTag("changeAlertTimes:sample").assertDoesNotExist()
        compose.onNodeWithText("Custom notification times").assertDoesNotExist()
    }

    @Test fun disablingNotificationsKeepsOnlyTheToggle() {
        var enabled = true
        compose.setContent {
            var active by remember { mutableStateOf(true) }
            MedClockTheme {
                MedicationReminderControls("sample", "Sample", active, true,
                    { enabled = it; active = it })
            }
        }
        compose.onNodeWithTag("medicationReminderToggle:sample").performClick()
        compose.onNodeWithText("Notifications off").assertExists()
        compose.onNodeWithTag("changeAlertTimes:sample").assertDoesNotExist()
        compose.runOnIdle { assertFalse(enabled) }
    }

    @Test fun togglingOneMedicationDoesNotToggleAnother() {
        compose.setContent {
            var first by remember { mutableStateOf(true) }
            var second by remember { mutableStateOf(true) }
            MedClockTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MedicationReminderControls("first", "First", first, true, { first = it })
                    MedicationReminderControls("second", "Second", second, true, { second = it })
                }
            }
        }
        compose.onNodeWithTag("medicationReminderToggle:first").performClick().assertIsOff()
        compose.onNodeWithTag("medicationReminderToggle:second").assertIsOn()
    }
}
