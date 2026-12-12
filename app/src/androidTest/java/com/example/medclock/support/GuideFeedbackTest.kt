package com.example.medclock.support

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideFeedbackTest {
    @get:Rule val rule = createComposeRule()

    private fun show(open: (GuideVideo) -> Boolean) {
        rule.setContent { MedClockTheme { SupportContent(openGuide = open) } }
        rule.onNode(hasText("User Guide") and hasClickAction()).performClick()
    }

    @Test fun displaysAndOpensEachConfiguredGuide() {
        val opened = mutableListOf<String>()
        show { opened.add(it.id); true }
        OfflineGuideCatalog.videos.forEach { guide ->
            rule.onNodeWithTag("guide_${guide.id}").performScrollTo().performClick()
        }
        rule.runOnIdle { assertEquals(OfflineGuideCatalog.videos.map { it.id }, opened) }
        rule.onNodeWithTag("guideFeedback").assertDoesNotExist()
    }

    @Test fun failedLaunchShowsMessageAndCanReturn() {
        show { false }
        rule.onNodeWithTag("guide_medications").performScrollTo().performClick()
        rule.onNodeWithTag("guideFeedback").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Back").performScrollTo().performClick()
        rule.onNode(hasText("User Guide") and hasClickAction()).assertIsDisplayed()
    }

    @Test fun thrownLaunchFailureDoesNotCrashSupport() {
        show { throw IllegalStateException("Test launch failure") }
        rule.onNodeWithTag("guide_medications").performClick()
        rule.onNodeWithTag("guideFeedback").assertIsDisplayed()
    }
}
