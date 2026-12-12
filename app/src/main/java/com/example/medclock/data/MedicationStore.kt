package com.example.medclock.data

import android.content.Context
import android.util.Log
import com.example.medclock.supply.LowSupplyCoordinator
import com.example.medclock.supply.SupplyCalculator
import com.example.medclock.schedule.ScheduleValidator
import com.example.medclock.schedule.EVERY_WEEKDAY
import com.example.medclock.schedule.validWeekdays
import com.example.medclock.supply.projectMedicationSupply
import com.example.medclock.supply.SupplyInputValidator
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.util.UUID

// The medication strength and the quantity taken per dose are separate values.
data class DailyMedicationDose(
    val time: String,
    val quantity: Double,
    val unit: String
)

data class SavedMedication(
    val id: String,
    val name: String,
    val dosage: String,
    val supplyQuantity: Double? = null,
    val supplyUnit: String = "tablets",
    val stockUpdatedAtMillis: Long? = null,
    val doseTimes: List<String> = emptyList(),
    val doseQuantities: Map<String, Double> = emptyMap(),
    val reminderOverrides: Map<String, String> = emptyMap(),
    val weekdays: Set<Int> = EVERY_WEEKDAY,
    val projectionStock: Double? = null,
    val projectionUpdatedAtMillis: Long? = null
) {
    val dailyDoseTotal: Double?
        get() {
            if (doseTimes.isEmpty() || doseTimes.distinct().size != doseTimes.size ||
                doseTimes.any { it !in doseQuantities }) return null
            return SupplyCalculator.dailyConsumption(doseTimes.map { doseQuantities.getValue(it) })
        }

    fun reminderTimeFor(doseTime: String): String = reminderOverrides[doseTime] ?: doseTime
}

// Combines the original medication input checks with the shared dosage units.
object MedicationInputValidator {
    fun validate(name: String, amount: String, unit: String): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        if (name.isBlank()) errors["name"] = "Medication name is required."
        else if (name.trim().length > 100) errors["name"] = "Medication name is too long."
        val number = amount.trim().toDoubleOrNull()
        if (number == null || !number.isFinite() || number <= 0) {
            errors["dosage"] = "Enter a positive strength or amount."
        }
        if (normalizeStrengthUnit(unit) == null) errors["dosageUnit"] = "Choose a valid unit."
        return errors
    }

    fun formatDosage(amount: String, unit: String): String {
        val number = java.math.BigDecimal.valueOf(amount.trim().toDouble())
            .stripTrailingZeros().toPlainString()
        return "$number ${requireNotNull(normalizeStrengthUnit(unit))}"
    }
}

class MedicationStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        "medclock_demo_medications", Context.MODE_PRIVATE
    )
    private val storageKey = "medications"

    fun getMedications(): List<SavedMedication> {
        val array = JSONArray(preferences.getString(storageKey, "[]") ?: "[]")
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val times = item.optJSONArray("doseTimes")?.let { values ->
                (0 until values.length()).map { values.getString(it) }
            } ?: emptyList()
            val amounts = item.optJSONObject("doseQuantities")
            val overrides = item.optJSONObject("reminderOverrides")
            val days = item.optJSONArray("weekdays")?.let { values ->
                (0 until values.length()).map { values.optInt(it, 0) }.toSet()
            } ?: EVERY_WEEKDAY
            SavedMedication(
                id = item.getString("id"),
                name = item.getString("name"),
                dosage = item.getString("dosage"),
                supplyQuantity = if (item.isNull("supplyQuantity")) null else item.getDouble("supplyQuantity"),
                supplyUnit = normalizeDosageUnit(item.optString("supplyUnit", "tablets")) ?: "tablets",
                stockUpdatedAtMillis = if (item.isNull("stockUpdatedAtMillis")) null else item.getLong("stockUpdatedAtMillis"),
                doseTimes = times,
                doseQuantities = times.mapNotNull { time ->
                    val amount = amounts?.optDouble(time, Double.NaN) ?: Double.NaN
                    if (amount.isFinite() && amount > 0) time to amount else null
                }.toMap(),
                reminderOverrides = times.mapNotNull { time ->
                    val override = overrides?.optString(time, "").orEmpty()
                    if (isValidTime(override)) time to override else null
                }.toMap(),
                weekdays = days,
                projectionStock = item.optDouble("projectionStock", Double.NaN).takeIf { it.isFinite() && it >= 0 },
                projectionUpdatedAtMillis = item.optLong("projectionUpdatedAtMillis", -1L).takeIf { it >= 0 }
            )
        }
    }

    // Compatibility entry point for existing tests and callers without the complete setup form.
    fun addMedication(name: String, dosage: String, supplyUnit: String = "tablets"): SavedMedication {
        require(name.isNotBlank() && dosage.isNotBlank())
        val unit = requireNotNull(normalizeDosageUnit(supplyUnit))
        val medication = SavedMedication(UUID.randomUUID().toString(), name.trim(), dosage.trim(), supplyUnit = unit)
        check(saveAll(getMedications() + medication))
        return medication
    }

    fun addValidatedMedication(name: String, dosageAmount: String, dosageUnit: String, supplyUnit: String): SavedMedication? {
        if (MedicationInputValidator.validate(name, dosageAmount, dosageUnit).isNotEmpty()) return null
        val unit = normalizeDosageUnit(supplyUnit) ?: return null
        if (strengthFormError(unit, dosageUnit) != null) return null
        val medication = SavedMedication(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            dosage = MedicationInputValidator.formatDosage(dosageAmount, dosageUnit),
            supplyUnit = unit
        )
        return if (saveAll(getMedications() + medication)) medication else null
    }

    /** Save the complete customer setup as one medication record. */
    fun addConfiguredMedication(setup: MedicationSetup): SavedMedication? {
        if (validateMedicationSetup(setup).isNotEmpty()) return null
        val unit = normalizeDosageUnit(setup.supplyUnit) ?: return null
        val stock = setup.supplyQuantity.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        val medication = SavedMedication(
            id = UUID.randomUUID().toString(),
            name = setup.name.trim(),
            dosage = MedicationInputValidator.formatDosage(setup.dosage, setup.dosageUnit),
            supplyQuantity = stock,
            supplyUnit = unit,
            stockUpdatedAtMillis = if (stock == null) null else System.currentTimeMillis(),
            doseTimes = setup.doses.map { it.time.trim() }.sorted(),
            doseQuantities = setup.doses.associate { it.time.trim() to it.quantity.trim().toDouble() },
            reminderOverrides = setup.doses.mapNotNull { dose ->
                val time = dose.time.trim()
                val alert = dose.reminderTime.trim().ifBlank { time }
                if (alert == time) null else time to alert
            }.toMap(),
            weekdays = setup.weekdays.toSet()
        )
        val status = MedicationReminderStatusStore(appContext)
        // Persist the requested reminder setting before publishing the medication record.
        if (!status.saveReminderEnabled(medication.id, setup.remindersEnabled)) return null
        if (!saveAll(getMedications() + medication)) {
            status.deleteReminderStatus(medication.id)
            return null
        }
        return medication
    }

    fun updateMedicationDetails(medicationId: String, newName: String, newDosage: String): Boolean {
        val name = newName.trim()
        val dosage = newDosage.trim()
        if (name.isBlank() || dosage.isBlank() || name.length > 100 || dosage.length > 100) return false
        return updateRecord(medicationId) { it.copy(name = name, dosage = dosage) }
    }

    fun updateValidatedMedicationDetails(medicationId: String, name: String, dosageAmount: String, dosageUnit: String): Boolean {
        if (MedicationInputValidator.validate(name, dosageAmount, dosageUnit).isNotEmpty()) return false
        val medication = getMedications().firstOrNull { it.id == medicationId } ?: return false
        if (strengthFormError(medication.supplyUnit, dosageUnit) != null) return false
        return updateRecord(medicationId) {
            it.copy(name = name.trim(), dosage = MedicationInputValidator.formatDosage(dosageAmount, dosageUnit))
        }
    }

    fun updateSupply(medicationId: String, quantityInput: String, unit: String): Boolean {
        val medication = getMedications().firstOrNull { it.id == medicationId } ?: return false
        if (SupplyInputValidator.validate(quantityInput, unit, medication.supplyUnit).isNotEmpty()) return false
        val quantity = quantityInput.trim().toDoubleOrNull() ?: return false
        return updateRecord(medicationId) {
            it.copy(supplyQuantity = quantity, stockUpdatedAtMillis = System.currentTimeMillis(),
                projectionStock = null, projectionUpdatedAtMillis = null)
        }
    }

    // Compatibility with the old time-only editor; never invent missing quantities.
    fun updateSchedule(medicationId: String, newTimes: List<String>): Boolean {
        val times = newTimes.map { it.trim() }
        if (times.isEmpty() || times.distinct().size != times.size || times.any { !isValidTime(it) }) return false
        val previous = getMedications().firstOrNull { it.id == medicationId } ?: return false
        val effectiveTimes = times.map { previous.reminderTimeFor(it) }
        if (effectiveTimes.distinct().size != effectiveTimes.size) return false
        return updateRecord(medicationId) {
            it.copy(
                doseTimes = times.sorted(),
                doseQuantities = it.doseQuantities.filterKeys { time -> time in times },
                reminderOverrides = it.reminderOverrides.filterKeys { time -> time in times }
            ).let { updated -> rebaseScheduleProjection(it, updated) }
        }
    }

    // Store a complete schedule with explicitly entered quantities in the saved supply unit.
    fun updateDailySchedule(medicationId: String, doses: List<DailyMedicationDose>, weekdays: Set<Int>? = null): Boolean {
        val medication = getMedications().firstOrNull { it.id == medicationId } ?: return false
        val days = weekdays ?: medication.weekdays
        if (!validWeekdays(days)) return false
        val times = doses.map { it.time.trim() }
        if (times.isEmpty() || times.distinct().size != times.size || times.any { !isValidTime(it) }) return false
        if (doses.any { dose ->
                !dose.quantity.isFinite() || dose.quantity <= 0 ||
                        normalizeDosageUnit(dose.unit) != medication.supplyUnit ||
                        !ScheduleValidator.validate(listOf(dose.time.trim()), dose.quantity, medication.supplyUnit, medication.supplyUnit).isValid
            }) return false
        if (!doses.sumOf { it.quantity }.isFinite()) return false
        val effectiveTimes = times.map { medication.reminderTimeFor(it) }
        if (effectiveTimes.distinct().size != effectiveTimes.size) return false
        return updateRecord(medicationId) {
            it.copy(
                doseTimes = times.sorted(),
                doseQuantities = doses.associate { dose -> dose.time.trim() to dose.quantity },
                reminderOverrides = it.reminderOverrides.filterKeys { time -> time in times },
                weekdays = days.toSet()
            ).let { updated -> rebaseScheduleProjection(it, updated) }
        }
    }

    // Upgrade existing installations to notifications at the saved dose times.
    // Do not change medication schedules, stock, or the separate on/off preferences.
    fun resetCustomReminderTimes(): Boolean {
        val medications = getMedications()
        if (medications.none { it.reminderOverrides.isNotEmpty() }) return true
        return saveAll(medications.map { medication ->
            if (medication.reminderOverrides.isEmpty()) medication
            else medication.copy(reminderOverrides = emptyMap())
        })
    }

    // Save alert times independently of the prescribed daily dose times.
    fun updateReminderTimes(medicationId: String, timesByDose: Map<String, String>): Boolean {
        val medication = getMedications().firstOrNull { it.id == medicationId } ?: return false
        if (medication.doseTimes.isEmpty() || timesByDose.keys != medication.doseTimes.toSet()) return false
        val times = timesByDose.mapValues { it.value.trim() }
        if (times.values.any { !isValidTime(it) } || times.values.toSet().size != times.size) return false
        return updateRecord(medicationId) {
            it.copy(reminderOverrides = times.filter { (dose, reminder) -> dose != reminder })
        }
    }

    fun deleteMedication(medicationId: String): Boolean {
        val medications = getMedications()
        if (medications.none { it.id == medicationId }) return false
        return saveAll(medications.filterNot { it.id == medicationId })
    }

    private fun updateRecord(id: String, transform: (SavedMedication) -> SavedMedication): Boolean {
        val medications = getMedications()
        if (medications.none { it.id == id }) return false
        return saveAll(medications.map { if (it.id == id) transform(it) else it })
    }

    // Keep the actual recorded stock and its timestamp intact. Carry forward only a projection
    // when a previously complete schedule changes, so new weekdays never apply retroactively.
    private fun rebaseScheduleProjection(old: SavedMedication, updated: SavedMedication): SavedMedication {
        if (old.weekdays == updated.weekdays && old.doseTimes == updated.doseTimes && old.doseQuantities == updated.doseQuantities) return updated
        val now = System.currentTimeMillis()
        val projected = projectMedicationSupply(old, now) ?: return updated
        return updated.copy(projectionStock = projected, projectionUpdatedAtMillis = now)
    }

    private fun saveAll(medications: List<SavedMedication>): Boolean {
        val array = JSONArray()
        medications.forEach { medication ->
            array.put(JSONObject().apply {
                put("id", medication.id)
                put("name", medication.name)
                put("dosage", medication.dosage)
                put("supplyQuantity", medication.supplyQuantity ?: JSONObject.NULL)
                put("supplyUnit", medication.supplyUnit)
                put("stockUpdatedAtMillis", medication.stockUpdatedAtMillis ?: JSONObject.NULL)
                put("weekdays", JSONArray().apply { medication.weekdays.sorted().forEach { put(it) } })
                put("projectionStock", medication.projectionStock ?: JSONObject.NULL)
                put("projectionUpdatedAtMillis", medication.projectionUpdatedAtMillis ?: JSONObject.NULL)
                put("doseTimes", JSONArray().apply { medication.doseTimes.forEach { put(it) } })
                put("doseQuantities", JSONObject().apply { medication.doseQuantities.forEach { (time, amount) -> put(time, amount) } })
                put("reminderOverrides", JSONObject().apply { medication.reminderOverrides.forEach { (dose, reminder) -> put(dose, reminder) } })
            })
        }
        val saved = preferences.edit().putString(storageKey, array.toString()).commit()
        // Reuse the exact committed records for notification updates after any successful edit or deletion.
        // A notification failure must not turn a successful medication save into a failed save.
        if (saved) {
            runCatching { LowSupplyCoordinator(appContext).refresh(medications) }
                .onFailure { Log.w("MedClock", "Could not update low-supply reminders after saving medication", it) }
        }
        return saved
    }

    private fun isValidTime(value: String): Boolean =
        Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(value) &&
                runCatching { LocalTime.parse(value) }.isSuccess
}
