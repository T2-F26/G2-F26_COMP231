package com.example.medclock.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationEntryFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun identicalInitialsStillSelectDifferentDays() {
        var days by mutableStateOf(EVERY_WEEKDAY)
        compose.setContent { MedClockTheme {
            Column(Modifier.fillMaxWidth()) { MedicationWeekdayPicker(days) { days = it } }
        } }
        compose.onNodeWithTag("scheduleSpecificDays").performClick()
        compose.onNodeWithTag("scheduleDay2").performClick().assertIsSelected()
        compose.onNodeWithTag("scheduleDay4").assertIsNotSelected()
        compose.onNodeWithTag("scheduleDay7").performClick().assertIsSelected()
        compose.onNodeWithTag("scheduleDay6").assertIsNotSelected()
        compose.runOnIdle { check(days == setOf(2, 7)) }
    }

    @Test fun allSevenDaysStayOnOneRowAt300dp() {
        compose.setContent { MedClockTheme {
            Column(Modifier.width(300.dp)) { MedicationWeekdayPicker(setOf(1, 3, 5)) {} }
        } }
        val first = compose.onNodeWithTag("scheduleDay1").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        (2..7).forEach { day ->
            val bounds = compose.onNodeWithTag("scheduleDay$day").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            check(kotlin.math.abs(bounds.top - first.top) < 1f)
        }
    }

    @Test fun quantityLabelFollowsFormAndAddButtonUpdates() {
        compose.setContent { MedClockTheme { MedicationSetupScreen({ true }, {}) } }
        compose.onNodeWithText("Add Dose").performScrollTo().performClick()
        compose.onNodeWithTag("setupDoseQuantity0").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Select medication form first", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("setupMedicationForm-open").performScrollTo().performClick()
        compose.onNodeWithTag("setupMedicationForm-option-tablets").performClick()
        compose.onNodeWithTag("setupDoseQuantity0").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Number of tablets", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Add Another Dose").performScrollTo().assertIsDisplayed()
    }

    @Test fun confirmingDoseTimeMovesFocusToQuantityWithoutExtraLabel() {
        compose.setContent { MedClockTheme { MedicationSetupScreen({ true }, {}) } }
        compose.onNodeWithTag("setupMedicationForm-open").performScrollTo().performClick()
        compose.onNodeWithTag("setupMedicationForm-option-tablets").performClick()
        compose.onNodeWithTag("addMedicationDose").performScrollTo().performClick()
        compose.onNodeWithText("Dose time", substring = false).assertDoesNotExist()
        compose.onNodeWithTag("setupDoseTime0-change").performScrollTo().performClick()
        compose.onNodeWithTag("confirmReminderTime").performClick()
        compose.onNodeWithTag("setupDoseQuantity0").assertIsFocused()
    }
}
