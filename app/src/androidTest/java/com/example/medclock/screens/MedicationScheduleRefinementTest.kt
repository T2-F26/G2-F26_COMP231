package com.example.medclock.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
class MedicationScheduleRefinementTest {
    @get:Rule val compose = createComposeRule()

    @Test fun weekdaysAreHiddenInDailyModeAndSelectionRemainsEditable() {
        var selected by mutableStateOf(EVERY_WEEKDAY)
        compose.setContent { MedClockTheme {
            Column(Modifier.fillMaxWidth()) {
                MedicationWeekdayPicker(selected) { selected = it }
            }
        } }
        compose.onNodeWithTag("scheduleEveryDay").assertIsSelected()
        (1..7).forEach { compose.onNodeWithTag("scheduleDay$it").assertDoesNotExist() }
        compose.onNodeWithTag("scheduleSpecificDays").performClick().assertIsSelected()
        compose.runOnIdle { check(selected.isEmpty()) }
        (1..7).forEach { compose.onNodeWithTag("scheduleDay$it").performClick() }
        compose.runOnIdle { check(selected == EVERY_WEEKDAY) }
        compose.onNodeWithTag("scheduleDay1").assertIsSelected().performClick()
        compose.runOnIdle { check(selected == EVERY_WEEKDAY - 1) }
        compose.onNodeWithTag("scheduleEveryDay").performClick().assertIsSelected()
        (1..7).forEach { compose.onNodeWithTag("scheduleDay$it").assertDoesNotExist() }
        compose.runOnIdle { check(selected == EVERY_WEEKDAY) }
    }

    @Test fun existingSpecificScheduleShowsSelectedDays() {
        compose.setContent { MedClockTheme {
            Column(Modifier.fillMaxWidth()) {
                MedicationWeekdayPicker(setOf(1, 3, 5)) {}
            }
        } }
        compose.onNodeWithTag("scheduleSpecificDays").assertIsSelected()
        compose.onNodeWithTag("scheduleDay1").assertIsSelected()
        compose.onNodeWithTag("scheduleDay2").assertIsNotSelected()
        compose.onNodeWithTag("scheduleDay3").assertIsSelected()
        compose.onNodeWithTag("scheduleDay5").assertIsSelected()
    }

    @Test fun setupUsesNewButtonAndOmitsOldInstruction() {
        compose.setContent { MedClockTheme {
            MedicationSetupScreen(onSave = { true }, onCancel = {})
        } }
        compose.onNodeWithText("Add Dose").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add Dose Time").assertDoesNotExist()
        compose.onNodeWithText("Enter your prescribed dose times and quantities, or set them later.").assertDoesNotExist()
        compose.onNodeWithTag("scheduleDay1").assertDoesNotExist()
    }
}
