package com.example.medclock.support

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideFeedbackTest {
    @get:Rule val rule = createComposeRule()
    private val sampleUrl = "https://example.com/guide"

    private fun show(result: GuideLink.Result, url: String = sampleUrl) {
        rule.setContent { MedClockTheme { SupportContent(url, { result }) } }
        rule.onNode(hasText("User Guide") and hasClickAction()).performClick()
        rule.onNodeWithText("Watch video").performClick()
    }

    @Test fun displaysConfiguredLinkAndLaunches() {
        show(GuideLink.Result.OPENED)
        rule.onNodeWithText(sampleUrl).assertIsDisplayed()
        rule.onNodeWithTag("guideFeedback").assertDoesNotExist()
    }

    @Test fun failedLaunchShowsMessageAndCanReturn() {
        show(GuideLink.Result.CANNOT_OPEN)
        rule.onNodeWithText("Could not open the guide video. Try again.").assertIsDisplayed()
        rule.onNodeWithText("Back").performClick()
        rule.onNode(hasText("User Guide") and hasClickAction()).assertIsDisplayed()
    }

    @Test fun offlineShowsMessage() {
        show(GuideLink.Result.OFFLINE)
        rule.onNodeWithText("No internet connection. Try again when online.").assertIsDisplayed()
    }

    @Test fun missingLinkShowsUnavailable() {
        show(GuideLink.Result.NOT_CONFIGURED, "")
        rule.onNodeWithText("Guide video is unavailable.").assertIsDisplayed()
    }
}
