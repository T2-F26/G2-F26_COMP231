package com.example.medclock.reminders

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedClockTheme
import com.example.medclock.ui.theme.MedSymbol
import java.time.LocalTime

private val DEFAULT_REMINDER_TIME: LocalTime = LocalTime.of(8, 0)
private const val TIME_FORMAT_PREFS = "medclock_time_picker_preferences"
private const val TIME_FORMAT_KEY = "use_24_hour"

private fun preferred24Hour(context: Context): Boolean =
    context.getSharedPreferences(TIME_FORMAT_PREFS, Context.MODE_PRIVATE)
        .getBoolean(TIME_FORMAT_KEY, DateFormat.is24HourFormat(context))

private fun timeInput(value: Int) = TextFieldValue(value.toString().padStart(2, '0'))

/**
 * Direct keyboard entry time picker dialog with 12-hour / 24-hour format switching.
 *
 * @param initialTime 24-hour time string (`HH:mm`).
 * @param onTimeSelected Callback returning the chosen formatted 24-hour time string (`HH:mm`).
 * @param onDismiss Callback executed when dialog is dismissed.
 * @param title Dialog title text.
 */
@Composable
fun ReminderTimePickerDialog(
    initialTime: String,
    onTimeSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Select reminder time"
) {
    val context = LocalContext.current
    val initial = parseClockTime(initialTime) ?: DEFAULT_REMINDER_TIME
    var is24Hour by rememberSaveable { mutableStateOf(preferred24Hour(context)) }
    var hourInput by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(timeInput(displayInputHour(initial.hour, is24Hour)))
    }
    var minuteInput by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(timeInput(initial.minute)) }
    var afternoon by rememberSaveable { mutableStateOf(initial.hour >= 12) }
    val typedTime = parseTypedClockTime(hourInput.text, minuteInput.text, is24Hour, afternoon)
    val validHour = parseTypedClockTime(hourInput.text, "00", is24Hour, afternoon)
    val minuteFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val fontScale = LocalDensity.current.fontScale

    fun changeFormat() {
        val time = validHour ?: return
        focusManager.clearFocus()
        keyboard?.hide()
        val nextFormat = !is24Hour
        hourInput = timeInput(displayInputHour(time.hour, nextFormat))
        afternoon = time.hour >= 12
        is24Hour = nextFormat
    }

    val periodControls: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.selectableGroup()) {
            PeriodOption("AM", !afternoon, "timePeriodAm") { afternoon = false }
            PeriodOption("PM", afternoon, "timePeriodPm") { afternoon = true }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.94f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(
                    onClick = { changeFormat() }, enabled = validHour != null,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(if (is24Hour) "timeFormat12" else "timeFormat24"),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (is24Hour) "12-hour format" else "24-hour format",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val splitPeriod = !is24Hour && (maxWidth < 256.dp || fontScale > 1.45f)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CompactTimeInput(
                                value = hourInput, onValueChange = { next ->
                                    if (next.text.length <= 2 && next.text.all { it in '0'..'9' }) {
                                        val changed = next.text != hourInput.text
                                        hourInput = next
                                        if (changed && next.text.length == 2 &&
                                            parseTypedClockTime(next.text, "00", is24Hour, afternoon) != null
                                        ) {
                                            minuteFocus.requestFocus()
                                        }
                                    }
                                }, description = "Hour", tag = "typedTimeHour", imeAction = ImeAction.Next,
                                onIme = { minuteFocus.requestFocus() }, modifier = Modifier.weight(1f)
                            )
                            Text(":", style = MaterialTheme.typography.titleLarge)
                            CompactTimeInput(
                                value = minuteInput, onValueChange = { next ->
                                    if (next.text.length <= 2 && next.text.all { it in '0'..'9' }) minuteInput = next
                                }, description = "Minute", tag = "typedTimeMinute", imeAction = ImeAction.Done,
                                onIme = { focusManager.clearFocus(); keyboard?.hide() },
                                modifier = Modifier.weight(1f).focusRequester(minuteFocus)
                            )
                            if (!is24Hour && !splitPeriod) periodControls()
                        }
                        if (splitPeriod) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { periodControls() }
                    }
                }
                if (typedTime == null) {
                    Text(
                        if (is24Hour) "Enter hours 0–23 and minutes 0–59." else "Enter hours 1–12 and minutes 0–59.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    typedTime?.let {
                        context.getSharedPreferences(TIME_FORMAT_PREFS, Context.MODE_PRIVATE)
                            .edit().putBoolean(TIME_FORMAT_KEY, is24Hour).apply()
                        onTimeSelected(formatClockTime(it.hour, it.minute))
                    }
                }, enabled = typedTime != null,
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirmReminderTime")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("dismissReminderTime")
            ) { Text("Cancel") }
        }
    )
}

@Composable
private fun CompactTimeInput(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    description: String,
    tag: String,
    imeAction: ImeAction,
    onIme: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    BasicTextField(
        value = value, onValueChange = onValueChange,
        modifier = modifier.heightIn(min = 52.dp)
            .onFocusChanged { state ->
                if (state.isFocused && !focused) {
                    focused = true
                    onValueChange(value.copy(selection = TextRange(0, value.text.length)))
                } else if (!state.isFocused) focused = false
            }
            .semantics { contentDescription = description }.testTag(tag),
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(color = colors.onSurface, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onIme() }, onDone = { onIme() }),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outline, shape)
                    .padding(horizontal = 4.dp, vertical = 10.dp), contentAlignment = Alignment.Center
            ) { inner() }
        }
    )
}

@Composable
private fun PeriodOption(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val selectedColor = Color(0xFF006B60)
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 52.dp)
            .background(if (selected) selectedColor else Color.Transparent, shape)
            .border(1.dp, if (selected) selectedColor else MaterialTheme.colorScheme.outline, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag(tag).padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/**
 * Custom form field button triggering the [ReminderTimePickerDialog].
 *
 * @param currentTime Currently selected 24-hour time string (`HH:mm`).
 * @param onTimeSelected Callback executed when a new time is picked.
 * @param modifier Layout modifier.
 * @param label Field label text.
 * @param testTag Base UI test tag.
 * @param showLabel Whether to render section label above the button.
 */
@Composable
fun ReminderTimeField(
    currentTime: String,
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Reminder time",
    testTag: String = "reminderTimeField",
    showLabel: Boolean = true
) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    var showPicker by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showLabel) Text(text = label, style = MaterialTheme.typography.titleSmall)
        OutlinedButton(
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("$testTag-change")
                .then(if (showLabel) Modifier else Modifier.semantics { contentDescription = label })
        ) {
            MedClockIcon(MedSymbol.Clock)
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (currentTime.isBlank()) "Choose time" else displayClockTime(currentTime, is24Hour),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).testTag("$testTag-value")
            )
        }
    }

    if (showPicker) {
        ReminderTimePickerDialog(
            initialTime = currentTime,
            title = "Select ${label.lowercase()}",
            onTimeSelected = { time ->
                showPicker = false
                onTimeSelected(time)
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReminderTimeFieldPreview() {
    MedClockTheme {
        ReminderTimeField(
            currentTime = "08:30",
            onTimeSelected = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
