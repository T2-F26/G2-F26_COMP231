package com.example.medclock.reminders

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TypedTimePickerTest {
    @get:Rule val rule = createComposeRule()
    private val prefs get() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("medclock_time_picker_preferences", Context.MODE_PRIVATE)
    private var original: Boolean? = null
    @Before fun setUp() {
        original = if (prefs.contains("use_24_hour")) prefs.getBoolean("use_24_hour", false) else null
        prefs.edit().putBoolean("use_24_hour", false).commit()
    }
    @After fun restore() {
        val edit = prefs.edit()
        original?.let { edit.putBoolean("use_24_hour", it) } ?: edit.remove("use_24_hour")
        edit.commit()
    }

    @Test fun typed24HourTimeCanBeSavedAndInvalidTimeCannot() {
        var result: String? = null
        rule.setContent { MedClockTheme { ReminderTimePickerDialog("08:00", { result = it }, {}) } }
        rule.onNodeWithTag("timeFormat24").performClick()
        rule.onNodeWithTag("timePeriodAm").assertDoesNotExist()
        rule.onNodeWithTag("typedTimeHour").performTextReplacement("24")
        rule.onNodeWithTag("confirmReminderTime").assertIsNotEnabled()
        rule.onNodeWithTag("typedTimeHour").performTextReplacement("14")
        rule.onNodeWithTag("typedTimeMinute").assertIsFocused().performTextReplacement("30")
        rule.onNodeWithTag("confirmReminderTime").assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals("14:30", result) }
    }

    @Test fun formatChangesPreserveAfternoonTimeAndSelection() {
        var result: String? = null
        rule.setContent { MedClockTheme { ReminderTimePickerDialog("20:15", { result = it }, {}) } }
        rule.onNodeWithTag("timePeriodPm").assertIsSelected()
        rule.onNodeWithTag("timeFormat24").performClick()
        rule.onNodeWithTag("typedTimeHour").assertTextEquals("20")
        rule.onNodeWithTag("timeFormat12").performClick()
        rule.onNodeWithTag("timePeriodPm").assertIsSelected()
        rule.onNodeWithTag("typedTimeHour").assertTextEquals("08")
        rule.onNodeWithTag("confirmReminderTime").performClick()
        rule.runOnIdle { assertEquals("20:15", result) }
    }

    @Test fun selectedPeriodIsExposedAndFormatIsRememberedAfterSave() {
        val open = mutableStateOf(true)
        var result: String? = null
        rule.setContent { MedClockTheme {
            if (open.value) ReminderTimePickerDialog("08:30", { result = it; open.value = false }, { open.value = false })
        } }
        rule.onNodeWithTag("timePeriodPm").performClick().assertIsSelected()
        rule.onNodeWithTag("timePeriodAm").assertIsNotSelected()
        rule.onNodeWithTag("timeFormat24").performClick()
        rule.onNodeWithTag("confirmReminderTime").performClick()
        rule.runOnIdle { assertEquals("20:30", result); open.value = true }
        rule.onNodeWithTag("timeFormat12").assertExists()
        rule.onNodeWithTag("timePeriodPm").assertDoesNotExist()
    }
}
