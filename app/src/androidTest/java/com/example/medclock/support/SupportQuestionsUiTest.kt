package com.example.medclock.support

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SupportQuestionsUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun openSupport() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNode(hasText("Support") and hasClickAction()).performClick()
        rule.onNodeWithTag(TechnicalSupportTags.ENTRY_CARD).performScrollTo().performClick()
        rule.onNodeWithTag(TechnicalSupportTags.SCREEN).assertIsDisplayed()
    }

    @Test fun informationStartsCollapsedAndEmailStaysVisible() {
        openSupport()
        rule.onNodeWithTag("supportQuestions", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("supportEmailValue", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("supportContactButton", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val toggle = rule.onNodeWithTag("supportInformationToggle", useUnmergedTree = true)
        toggle.performScrollTo().performClick()
        rule.onNodeWithTag("supportQuestion0", useUnmergedTree = true).performScrollTo().performClick()
        rule.onNodeWithTag("supportAnswer0", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        toggle.performScrollTo().performClick()
        rule.onNodeWithTag("supportQuestions", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("supportEmailValue", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        toggle.performScrollTo().performClick()
        rule.onNodeWithTag("supportQuestion0", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("supportAnswer0", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun expandInformation() {
        rule.onNodeWithTag("supportInformationToggle", useUnmergedTree = true).performScrollTo().performClick()
    }

    @Test fun everyQuestionCanBeOpenedAndClosed() {
        openSupport()
        expandInformation()
        repeat(6) { index ->
            val question = rule.onNodeWithTag("supportQuestion$index", useUnmergedTree = true)
            val answer = rule.onNodeWithTag("supportAnswer$index", useUnmergedTree = true)
            answer.assertDoesNotExist()
            question.performScrollTo().performClick()
            answer.performScrollTo().assertIsDisplayed()
            question.performScrollTo().performClick()
            answer.assertDoesNotExist()
        }
        rule.onNodeWithTag("supportEmailValue", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun eachAnswerContainsFourSeparatelyReadableSteps() {
        openSupport()
        expandInformation()
        repeat(6) { index ->
            val question = rule.onNodeWithTag("supportQuestion$index", useUnmergedTree = true)
            question.performScrollTo().performClick()
            repeat(4) { step ->
                rule.onNodeWithTag("supportAnswer${index}Step$step", useUnmergedTree = true)
                    .performScrollTo().assertIsDisplayed()
            }
            question.performScrollTo().performClick()
        }
    }

    @Test fun openingAnotherQuestionClosesThePreviousAnswer() {
        openSupport()
        expandInformation()
        rule.onNodeWithTag("supportQuestion0", useUnmergedTree = true).performScrollTo().performClick()
        rule.onNodeWithTag("supportAnswer0", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("supportQuestion1", useUnmergedTree = true).performScrollTo().performClick()
        rule.onNodeWithTag("supportAnswer0", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("supportAnswer1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }
    @Test fun offlineGuideInstructionsMatchBundledPlayback() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val answer = context.getString(com.example.medclock.R.string.support_answer_6)
        org.junit.Assert.assertTrue(answer.contains("All four User Guide videos can be watched offline."))
        org.junit.Assert.assertTrue(answer.contains("Internet is needed to send a support email."))
    }
}
