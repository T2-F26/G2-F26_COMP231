package com.example.medclock.support

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun supportMovesToSettingsAndRetainsSelectedTab() {
        rule.onNode(hasText("Support") and hasClickAction()).assertDoesNotExist()
        rule.onNode(hasText("Medications") and hasClickAction()).assertIsDisplayed()
        rule.onNode(hasText("Appointments") and hasClickAction()).assertIsDisplayed()
        rule.onNode(hasText("History") and hasClickAction()).performClick()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasText("Support") and hasClickAction()).performClick()
        rule.onNodeWithText("Back to Settings").performClick()
        rule.onNodeWithText("Done").performClick()
        rule.onNode(hasText("History") and hasClickAction()).assertIsSelected()
    }

    @Test fun opensGuideAndReturnsToApp() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasText("Support") and hasClickAction()).performClick()
        rule.onNode(hasText("User Guide") and hasClickAction()).performClick()
        rule.onNodeWithText("Managing Medications").assertIsDisplayed()
        rule.onNode(hasText("Back") and hasClickAction()).performClick()
        rule.onNode(hasText("User Guide") and hasClickAction()).assertIsDisplayed()
        rule.onNodeWithText("Back to Settings").performClick()
        rule.onNodeWithText("Done").performClick()
        rule.onNode(hasText("Medications") and hasClickAction()).assertIsDisplayed()
        rule.onNodeWithText("My Medications").assertIsDisplayed()
    }
}
