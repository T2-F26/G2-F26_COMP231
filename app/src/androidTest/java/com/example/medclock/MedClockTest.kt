package com.example.medclock

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedClockTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun medicationListIsTheStartScreen() {
        composeTestRule.onNodeWithText("My Medications").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add Medication").assertIsDisplayed()
    }

    @Test
    fun navigationBetweenMedicationAndAppointmentLists() {
        composeTestRule.onNode(hasText("Appointments") and hasClickAction()).performClick()
        composeTestRule.onNodeWithText("Add Appointment").assertIsDisplayed()
        composeTestRule.onNode(hasText("Medications") and hasClickAction()).performClick()
        composeTestRule.onNodeWithText("My Medications").assertIsDisplayed()
    }
}
