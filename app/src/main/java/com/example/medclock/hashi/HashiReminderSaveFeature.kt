
package com.example.medclock.hashi

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class HashiReminderDose(
    val time: String,
    val quantity: Double,
    val unit: String
)

private data class HashiDoseInput(
    val time: String = "",
    val quantity: String = "",
    val unit: String = "tablets"
)

/**
 * Independent reminder storage for issue #124.
 * Does not modify existing MedClock medication records.
 */
class HashiReminderPlanStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            "hashi_reminder_plans",
            Context.MODE_PRIVATE
        )

    private fun key(medicationId: String): String {
        return "plan_$medicationId"
    }

    private fun normalizeUnit(unit: String): String? {
        return when (unit.trim().lowercase()) {
            "tablet", "tablets" -> "tablets"
            "capsule", "capsules" -> "capsules"
            "ml" -> "mL"
            else -> null
        }
    }

    fun validate(
        medicationId: String,
        medicationUnit: String,
        doses: List<HashiReminderDose>
    ): String? {

        if (medicationId.isBlank()) {
            return "Select a valid medication."
        }

        val expectedUnit = normalizeUnit(medicationUnit)
            ?: return "Invalid medication unit."

        if (doses.isEmpty()) {
            return "Add at least one daily dose."
        }

        val timePattern =
            Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")

        if (doses.any { !timePattern.matches(it.time) }) {
            return "Enter times in HH:mm format."
        }

        if (doses.map { it.time }.distinct().size
            != doses.size
        ) {
            return "Dose times must be different."
        }

        if (doses.any {
                !it.quantity.isFinite() ||
                        it.quantity <= 0.0
            }
        ) {
            return "Dose quantities must be positive."
        }

        if (doses.any {
                normalizeUnit(it.unit) != expectedUnit
            }
        ) {
            return "Dose unit must match medication unit."
        }

        if (!doses.sumOf { it.quantity }.isFinite()) {
            return "Invalid total daily quantity."
        }

        return null
    }

    fun savePlan(
        medicationId: String,
        medicationUnit: String,
        doses: List<HashiReminderDose>
    ): Boolean {

        if (validate(
                medicationId,
                medicationUnit,
                doses
            ) != null
        ) {
            return false
        }

        val array = JSONArray()

        doses.forEach { dose ->
            array.put(
                JSONObject().apply {
                    put("time", dose.time)
                    put("quantity", dose.quantity)
                    put("unit", normalizeUnit(dose.unit))
                }
            )
        }

        return preferences.edit()
            .putString(key(medicationId), array.toString())
            .commit()
    }

    fun loadPlan(
        medicationId: String
    ): List<HashiReminderDose> {

        if (medicationId.isBlank()) {
            return emptyList()
        }

        val json = preferences.getString(
            key(medicationId),
            null
        ) ?: return emptyList()

        return runCatching {
            val array = JSONArray(json)

            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)

                HashiReminderDose(
                    time = item.getString("time"),
                    quantity = item.getDouble("quantity"),
                    unit = item.getString("unit")
                )
            }
        }.getOrDefault(emptyList())
    }
}

@Composable
fun HashiReminderSaveScreen(
    medicationId: String,
    medicationName: String,
    medicationUnit: String,
    onSaved: (List<HashiReminderDose>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {

    val context = LocalContext.current

    val store = remember(context) {
        HashiReminderPlanStore(context)
    }

    val inputs = remember(medicationId) {
        mutableStateListOf<HashiDoseInput>().apply {

            val saved = store.loadPlan(medicationId)

            if (saved.isEmpty()) {
                add(
                    HashiDoseInput(
                        unit = medicationUnit
                    )
                )
            } else {
                addAll(
                    saved.map { dose ->
                        HashiDoseInput(
                            time = dose.time,
                            quantity = dose.quantity.toString(),
                            unit = dose.unit
                        )
                    }
                )
            }
        }
    }

    var error by remember(medicationId) {
        mutableStateOf<String?>(null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        Text(
            "Medication Reminder Setup",
            style = MaterialTheme.typography.headlineSmall
        )

        Text("Medication: $medicationName")

        Text(
            "Enter a daily reminder time and " +
                    "dose quantity."
        )

        inputs.forEachIndexed { index, input ->

            HorizontalDivider()

            Text("Dose ${index + 1}")

            OutlinedTextField(
                value = input.time,
                onValueChange = {
                    inputs[index] =
                        input.copy(time = it)
                },
                label = { Text("Time (HH:mm)") },
                placeholder = { Text("08:00") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = input.quantity,
                onValueChange = {
                    inputs[index] =
                        input.copy(quantity = it)
                },
                label = { Text("Dose Quantity") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = input.unit,
                onValueChange = {
                    inputs[index] =
                        input.copy(unit = it)
                },
                label = { Text("Dose Unit") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (inputs.size > 1) {
                TextButton(
                    onClick = {
                        inputs.removeAt(index)
                        error = null
                    }
                ) {
                    Text("Remove Dose")
                }
            }
        }

        OutlinedButton(
            onClick = {
                inputs.add(
                    HashiDoseInput(unit = medicationUnit)
                )
            }
        ) {
            Text("Add Another Dose")
        }

        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {

                val doses = inputs.mapNotNull { input ->

                    val quantity =
                        input.quantity.trim().toDoubleOrNull()

                    if (quantity == null) {
                        null
                    } else {
                        HashiReminderDose(
                            time = input.time.trim(),
                            quantity = quantity,
                            unit = input.unit.trim()
                        )
                    }
                }

                when {

                    doses.size != inputs.size -> {
                        error = "Enter a valid quantity for every dose."
                    }

                    else -> {
                        val validationError = store.validate(
                            medicationId,
                            medicationUnit,
                            doses
                        )

                        if (validationError != null) {
                            error = validationError
                        } else if (
                            store.savePlan(
                                medicationId,
                                medicationUnit,
                                doses
                            )
                        ) {
                            error = null
                            onSaved(doses)
                        } else {
                            error = "Could not save reminders."
                        }
                    }
                }
            }
        ) {
            Text("Save Medication Reminders")
        }

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cancel")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HashiReminderSavePreview() {
    MaterialTheme {
        HashiReminderSaveScreen(
            medicationId = "preview-medication",
            medicationName = "Example Medication",
            medicationUnit = "tablets",
            onSaved = {},
            onCancel = {}
        )
    }
}
