package com.example.medclock.history

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.iteration2.LocalDoseHistoryStore
import com.example.medclock.ui.theme.MedClockTheme
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HistoryDisplayTest {
    @get:Rule val rule = createComposeRule()
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceName = "history_display_test_${UUID.randomUUID()}"
    private val prefs get() = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
    private val scheduled = 1_800_000_000_000L

    @After fun cleanup() { context.deleteSharedPreferences(preferenceName) }

    private fun showHistory() {
        rule.setContent { MedClockTheme { HistoryScreen(Modifier.fillMaxSize(), preferenceName) } }
    }

    // #253: test an isolated empty store, never the user's actual history.
    @Test fun emptyHistoryShowsExactMessage() {
        showHistory()
        rule.onNodeWithText("No medication history available").performScrollTo().assertIsDisplayed()
    }

    // #258: real Missed records have scheduled time but no response time.
    @Test fun missedDetailsDoNotShowResponseTime() {
        seedMissed()
        showHistory()
        assertMissedDetails()
    }

    // Defensive display: even an inconsistent imported record must not show a response time as Missed.
    @Test fun missedDetailsHideInconsistentStoredResponseTime() {
        seedMissed()
        val array = JSONArray(prefs.getString("doseHistory", "[]") ?: "[]")
        array.getJSONObject(0).put("responseTime", scheduled + 1234L)
        assertTrue(prefs.edit().putString("doseHistory", array.toString()).commit())
        showHistory()
        assertMissedDetails()
    }

    // Response times must still be shown when an actual response was saved.
    @Test fun takenDetailsStillShowResponseTime() {
        assertTrue(LocalDoseHistoryStore(prefs).recordTaken(
            "taken-test", "med-test", "Sample medication", scheduled, scheduled + 1000L))
        showHistory()
        openRecord()
        rule.onNodeWithText("Taken").assertIsDisplayed()
        rule.onNodeWithText("Response time").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("No response recorded.").assertDoesNotExist()
    }

    private fun seedMissed() {
        assertTrue(LocalDoseHistoryStore(prefs).recordMissed(
            "missed-test", "med-test", "Sample medication", scheduled,
            scheduled, true, scheduled + DoseDeadline.DELAY_MILLIS))
    }

    private fun openRecord() {
        rule.onNode(hasText("Sample medication") and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithText("Dose details").assertIsDisplayed()
    }

    private fun assertMissedDetails() {
        rule.onNodeWithText("No medication history available").assertDoesNotExist()
        openRecord()
        rule.onNodeWithText("Missed").assertIsDisplayed()
        rule.onNodeWithText("Scheduled dose").assertIsDisplayed()
        rule.onNodeWithText("No response recorded.").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Response time").assertDoesNotExist()
        rule.onNodeWithText("Back").performClick()
        rule.onNode(hasText("Sample medication") and hasClickAction()).assertIsDisplayed()
    }
}
