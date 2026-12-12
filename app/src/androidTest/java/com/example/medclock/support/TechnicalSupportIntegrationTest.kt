package com.example.medclock.support

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.MainActivity
import com.example.medclock.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TechnicalSupportIntegrationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun openSupport() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasText("Support") and hasClickAction()).performClick()
        rule.onNodeWithTag(TechnicalSupportTags.ENTRY_CARD).performScrollTo().performClick()
        rule.onNodeWithTag(TechnicalSupportTags.SCREEN).assertIsDisplayed()
    }

    private fun assertConfiguredDetails() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val info = resources.getString(R.string.configured_support_information).trim()
            .ifBlank { resources.getString(R.string.support_information_unavailable) }
        val email = resources.getString(R.string.configured_support_email).trim()
            .ifBlank { resources.getString(R.string.support_email_unavailable) }
        if (rule.onAllNodesWithTag("supportInformationValue", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()) {
            rule.onNodeWithTag("supportInformationToggle", useUnmergedTree = true)
                .performScrollTo().performClick()
        }
        rule.onNodeWithTag("supportInformationValue", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().assertTextEquals(info)
        rule.onNodeWithTag("supportEmailValue", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().assertTextEquals(email)
    }

    @Test fun opensRealSupportAndRetainsDetailsAfterReopening() {
        openSupport()
        assertConfiguredDetails()
        rule.onNodeWithTag(TechnicalSupportTags.BACK_BUTTON).performScrollTo().performClick()
        rule.onNodeWithTag(TechnicalSupportTags.ENTRY_CARD).performScrollTo().performClick()
        assertConfiguredDetails()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        assertConfiguredDetails()
    }

    @Test fun guideRemainsAccessibleAfterTechnicalSupport() {
        openSupport()
        rule.onNodeWithTag(TechnicalSupportTags.BACK_BUTTON).performScrollTo().performClick()
        rule.onNode(hasText("User Guide") and hasClickAction()).performClick()
        rule.onNodeWithText("Managing Medications").assertIsDisplayed()
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithTag(TechnicalSupportTags.ENTRY_CARD).performScrollTo().assertIsDisplayed()
    }
    @Test fun guideDisplaysAllFourLocalVideos() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasText("Support") and hasClickAction()).performClick()
        rule.onNode(hasText("User Guide") and hasClickAction()).performClick()
        OfflineGuideCatalog.videos.forEach { guide ->
            rule.onNodeWithTag("guide_${guide.id}").performScrollTo().assertIsDisplayed()
        }
        rule.onNodeWithText("All videos are available offline.").performScrollTo().assertIsDisplayed()
    }
}
