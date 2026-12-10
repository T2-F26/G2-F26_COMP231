package com.example.medclock.history

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.iteration2.LocalDoseHistoryStore
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HistoryTakeoverUiTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceName = "history_takeover_ui_${UUID.randomUUID()}"
    private val prefs get() = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)

    @After fun cleanup() {
        DoseResponseController(context, preferenceName).setTrackingEnabled(false)
        context.deleteSharedPreferences(preferenceName)
    }

    @Test fun selectedRecordAndReturnNavigationDoNotWriteHistory() {
        val store = LocalDoseHistoryStore(prefs)
        assertTrue(store.recordTaken("first", "med-a", "First medication", 1000L, 1100L))
        assertTrue(store.recordNotTaken("second", "med-b", "Second medication", 2000L, 2200L))
        val original = store.loadJson()
        compose.setContent { MedClockTheme { HistoryScreen(preferenceName = preferenceName) } }
        compose.onNodeWithTag("doseHistoryRecord:second").performScrollTo().performClick()
        compose.onNodeWithTag("doseHistoryDetails").assertIsDisplayed()
        compose.onNodeWithText("Second medication").assertIsDisplayed()
        compose.onNodeWithText("Not Taken").assertIsDisplayed()
        compose.onNodeWithText("First medication").assertDoesNotExist()
        compose.onNodeWithTag("doseHistoryBack").performClick()
        compose.onNodeWithTag("doseHistoryRecord:first").performScrollTo().performClick()
        compose.onNodeWithText("First medication").assertIsDisplayed()
        compose.onNodeWithText("Taken").assertIsDisplayed()
        compose.runOnIdle { assertEquals(original, store.loadJson()) }
    }

    @Test fun trackingTogglePersistsAndDisablingKeepsSavedHistory() {
        assertTrue(LocalDoseHistoryStore(prefs).recordTaken("saved", "med", "Saved medication", 1000L, 1100L))
        compose.setContent { MedClockTheme { HistoryScreen(preferenceName = preferenceName) } }
        compose.onNodeWithTag("doseTrackingToggle").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag("doseTrackingToggle").assertIsOn().performClick()
        compose.onNodeWithTag("doseTrackingToggle").assertIsOff()
        compose.runOnIdle {
            val reopened = DoseResponseController(context, preferenceName)
            assertFalse(reopened.trackingEnabled())
            assertEquals("saved", reopened.records().single().id)
        }
    }
}
