package com.example.medclock.appointments

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.medclock.data.migratedPreferences
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSymbol
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Default lead time in minutes when no custom lead time has been set (30 minutes). */
private const val DEFAULT_LEAD_MINUTES = 30

/**
 * Persistence manager for appointment reminder lead timing preferences.
 *
 * @param context Application context used for shared preferences access.
 */
class AppointmentTimingStore(context: Context) {

    private val preferences = migratedPreferences(context, "appointment_reminder_timing")

    private fun key(appointmentId: String): String = "lead_minutes_$appointmentId"

    /**
     * Saves the reminder lead time in minutes for an appointment.
     *
     * @param appointmentId Unique identifier of the appointment.
     * @param minutesBefore Lead time in minutes before the visit.
     * @return `true` if saved successfully; `false` otherwise.
     */
    fun saveLeadTime(appointmentId: String, minutesBefore: Int): Boolean {
        if (appointmentId.isBlank() || minutesBefore !in 0..MAX_APPOINTMENT_LEAD_MINUTES) {
            return false
        }

        return preferences.edit()
            .putInt(key(appointmentId), minutesBefore)
            .commit()
    }

    /**
     * Removes timing preferences for a deleted appointment.
     *
     * @param appointmentId Identifier of the deleted appointment.
     * @return `true` if removed; `false` if ID was blank.
     */
    fun removeLeadTime(appointmentId: String): Boolean =
        appointmentId.isNotBlank() && preferences.edit().remove(key(appointmentId)).commit()

    /**
     * Retrieves the saved reminder lead time for an appointment.
     *
     * @param appointmentId Target appointment identifier.
     * @return Lead time in minutes, defaulting to 30 minutes if not set or invalid.
     */
    fun getLeadTime(appointmentId: String): Int {
        if (appointmentId.isBlank()) {
            return DEFAULT_LEAD_MINUTES
        }

        val saved = preferences.getInt(key(appointmentId), DEFAULT_LEAD_MINUTES)
        return if (saved in 0..MAX_APPOINTMENT_LEAD_MINUTES) saved else DEFAULT_LEAD_MINUTES
    }

    /**
     * Calculates the exact [LocalDateTime] when a reminder should fire.
     *
     * @param appointment Target appointment instance.
     * @param minutesBefore Selected lead time in minutes.
     * @return [LocalDateTime] of the reminder, or `null` if inputs are invalid.
     */
    fun calculateReminderTime(appointment: Appointment, minutesBefore: Int): LocalDateTime? {
        if (minutesBefore !in 0..MAX_APPOINTMENT_LEAD_MINUTES) {
            return null
        }

        return runCatching {
            val date = LocalDate.parse(appointment.date)
            val time = LocalTime.parse(appointment.time)

            LocalDateTime.of(date, time)
                .minusMinutes(minutesBefore.toLong())
        }.getOrNull()
    }
}

/**
 * Dropdown selector for appointment reminder lead time and unit.
 *
 * @param amount Current lead amount text.
 * @param unit Selected unit or option string.
 * @param onAmountChange Callback when amount text changes.
 * @param onUnitChange Callback when unit choice changes.
 * @param modifier Layout modifier.
 */
@Composable
internal fun AppointmentReminderLeadField(
    amount: String,
    unit: String,
    onAmountChange: (String) -> Unit,
    onUnitChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Remind me", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (unit != REMINDER_NONE && unit != REMINDER_AT_VISIT) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = onAmountChange,
                    label = { Text("How long") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("appointmentReminderAmount")
                )
            }
            Box(Modifier.weight(if (unit == REMINDER_NONE || unit == REMINDER_AT_VISIT) 1f else 1.65f)) {
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("appointmentReminderUnit")
                ) {
                    Text(
                        if (unit in listOf(REMINDER_NONE, REMINDER_AT_VISIT)) unit else "$unit before",
                        modifier = Modifier.weight(1f)
                    )
                    MedClockIcon(MedSymbol.Chevron)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    reminderLeadUnits.forEach { choice ->
                        DropdownMenuItem(
                            text = { Text(if (choice in listOf(REMINDER_NONE, REMINDER_AT_VISIT)) choice else "$choice before") },
                            onClick = {
                                expanded = false
                                onUnitChange(choice)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Applies the user's appointment reminder choice, saves timing data, and re-arms the reminder alarm.
 * Reverts to prior settings if scheduling fails.
 *
 * @param appointmentId Unique identifier of the appointment.
 * @param minutes Selected reminder minutes.
 * @param timingStore Store instance for persisting lead time.
 * @param scheduler Alarm scheduler instance.
 * @return [AppointmentReminderResult] outcome of the application attempt.
 */
internal fun applyAppointmentReminderChoice(
    appointmentId: String,
    minutes: Int,
    timingStore: AppointmentTimingStore,
    scheduler: AppointmentReminderScheduler
): AppointmentReminderResult {
    if (minutes != NO_APPOINTMENT_REMINDER && minutes !in 0..MAX_APPOINTMENT_LEAD_MINUTES) {
        return AppointmentReminderResult.INVALID_APPOINTMENT_TIME
    }
    val previous = timingStore.getLeadTime(appointmentId)
    val previousEnabled = scheduler.isReminderEnabled(appointmentId)
    val wasScheduled = scheduler.isReminderScheduled(appointmentId)

    val result = runCatching {
        if (minutes == NO_APPOINTMENT_REMINDER) {
            if (scheduler.setReminderEnabled(appointmentId, false)) AppointmentReminderResult.REMINDER_DISABLED
            else AppointmentReminderResult.SCHEDULING_FAILED
        } else if (!timingStore.saveLeadTime(appointmentId, minutes) || !scheduler.setReminderEnabled(appointmentId, true)) {
            AppointmentReminderResult.SCHEDULING_FAILED
        } else {
            scheduler.refreshAppointmentReminder(appointmentId)
        }
    }.getOrDefault(AppointmentReminderResult.SCHEDULING_FAILED)

    if (result == AppointmentReminderResult.SCHEDULED_EXACT ||
        result == AppointmentReminderResult.SCHEDULED_INEXACT ||
        (minutes == NO_APPOINTMENT_REMINDER && result == AppointmentReminderResult.REMINDER_DISABLED)
    ) {
        return result
    }

    runCatching {
        timingStore.saveLeadTime(appointmentId, previous)
        scheduler.setReminderEnabled(appointmentId, previousEnabled)
        if (previousEnabled && wasScheduled) {
            scheduler.scheduleReminder(appointmentId)
        } else {
            scheduler.cancelReminder(appointmentId)
        }
    }
    return result
}

/**
 * Stateful screen composable for modifying appointment reminder lead timing.
 *
 * @param appointmentId Identifier of the appointment to update.
 * @param onSaved Callback invoked when the new reminder timing is saved successfully.
 * @param onCancel Callback when user cancels timing changes.
 * @param modifier Layout modifier.
 */
@Composable
fun AppointmentReminderTimingScreen(
    appointmentId: String,
    onSaved: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val timingStore = remember(context) { AppointmentTimingStore(context) }
    val scheduler = remember(context) { AppointmentReminderScheduler(context) }
    val store = remember(context) { AppointmentStore(context) }
    val appointment = remember(appointmentId, store) { store.getAppointment(appointmentId) }

    if (appointment == null) {
        Column(modifier = modifier.padding(16.dp)) {
            Text("Appointment not found.")
            TextButton(onClick = onCancel) { Text("Back") }
        }
    } else {
        AppointmentReminderTimingContent(
            appointment = appointment,
            initialMinutes = if (scheduler.isReminderEnabled(appointmentId)) timingStore.getLeadTime(appointmentId) else NO_APPOINTMENT_REMINDER,
            onSave = { minutes ->
                val result = applyAppointmentReminderChoice(appointmentId, minutes, timingStore, scheduler)
                val saved = result in listOf(
                    AppointmentReminderResult.SCHEDULED_EXACT,
                    AppointmentReminderResult.SCHEDULED_INEXACT,
                    AppointmentReminderResult.REMINDER_DISABLED
                )
                if (saved) onSaved(minutes)
                saved
            },
            onCancel = onCancel,
            modifier = modifier
        )
    }
}

/**
 * UI layout content for appointment reminder timing configuration.
 *
 * @param appointment The target [Appointment].
 * @param initialMinutes Initially loaded lead minutes setting.
 * @param onSave Callback executing the save operation, returning boolean success state.
 * @param onCancel Callback on user cancel.
 * @param modifier Layout modifier.
 */
@Composable
fun AppointmentReminderTimingContent(
    appointment: Appointment,
    initialMinutes: Int,
    onSave: (Int) -> Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = remember(appointment.id, initialMinutes) { appointmentReminderDraft(initialMinutes) }
    var amount by rememberSaveable(appointment.id, initialMinutes) { mutableStateOf(draft.first) }
    var unit by rememberSaveable(appointment.id, initialMinutes) { mutableStateOf(draft.second) }
    var error by rememberSaveable(appointment.id) { mutableStateOf<String?>(null) }
    val visit = remember(appointment) {
        runCatching {
            LocalDateTime.of(LocalDate.parse(appointment.date), LocalTime.parse(appointment.time))
        }.getOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Change Reminder", style = MaterialTheme.typography.headlineMedium)
        AppointmentReminderLeadField(
            amount = amount,
            unit = unit,
            onAmountChange = { amount = it; error = null },
            onUnitChange = { unit = it; error = null }
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                val minutes = appointmentReminderMinutes(amount, unit)
                error = when {
                    minutes == null -> "Enter a whole number from 1 minute to 7 days."
                    visit == null -> "Invalid appointment date or time."
                    !appointmentReminderIsFuture(visit, minutes, LocalDateTime.now()) -> "Choose a reminder time in the future."
                    !onSave(minutes) -> "Could not save the reminder. Try again."
                    else -> null
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
        ) {
            Text("Save Reminder")
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Cancel")
        }
    }
}
