package com.example.medclock.history

import android.content.SharedPreferences
import org.json.JSONArray

/** Result outcomes when recording a dose response entry in history. */
enum class RecordOutcome {
    INSERTED,
    ALREADY_RECORDED,
    FAILED;

    fun succeeded(): Boolean = this != FAILED
}

/**
 * Repository for dose history persistence backed by [SharedPreferences] in JSON format.
 *
 * @param preferences Shared preferences instance containing history JSON array.
 */
class DoseHistoryRepository(private val preferences: SharedPreferences) {
    private val store = LocalDoseHistoryStore(preferences)

    /** Retrieves all saved dose records in descending order of scheduled dose time. */
    fun getAll(): List<DoseRecord> = synchronized(preferences) {
        runCatching {
            val array = JSONArray(store.loadJson())
            (0 until array.length()).mapNotNull { index ->
                val row = array.optJSONObject(index) ?: return@mapNotNull null
                val id = row.optString("doseId")
                val medicationId = row.optString("medicationId")
                val name = row.optString("medicationName")
                val scheduled = row.optLong("scheduledTime", -1L)
                val status = DoseStatus.fromLabel(row.optString("status")) ?: return@mapNotNull null
                if (id.isBlank() || name.isBlank() || scheduled < 0L) return@mapNotNull null
                // A Missed record must never display an invented response time.
                val response = if (status == DoseStatus.MISSED || row.isNull("responseTime")) null
                else row.optLong("responseTime", -1L).takeIf { it >= 0L }
                DoseRecord(
                    id, medicationId, name, scheduled, status.label, response,
                    row.optBoolean("wasMissed", false)
                )
            }.sortedByDescending { it.scheduledTime }
        }.getOrDefault(emptyList())
    }

    /** Retrieves a single dose record by its dose ID. */
    fun get(doseId: String): DoseRecord? = getAll().firstOrNull { it.id == doseId }

    /** Returns `true` if no dose history records exist. */
    fun isEmpty(): Boolean = getAll().isEmpty()

    /** Finds a dose record matching a specific dose occurrence. */
    fun find(occurrence: DoseOccurrence): DoseRecord? = getAll().firstOrNull {
        it.id == occurrence.id || (it.medicationId == occurrence.medicationId &&
                it.scheduledTime == occurrence.scheduledTime)
    }

    /** Records user response (Taken / Not Taken) for a dose occurrence. */
    fun recordResponse(occurrence: DoseOccurrence, taken: Boolean, responseTime: Long): RecordOutcome =
        synchronized(preferences) {
            if (responseTime < 0L) return@synchronized RecordOutcome.FAILED
            recordOnce(occurrence) {
                if (taken) store.recordTaken(
                    occurrence.id, occurrence.medicationId,
                    occurrence.medicationName, occurrence.scheduledTime, responseTime
                )
                else store.recordNotTaken(
                    occurrence.id, occurrence.medicationId,
                    occurrence.medicationName, occurrence.scheduledTime, responseTime
                )
            }
        }

    /** Records a Missed status entry when a dose notification deadline expires unanswered. */
    fun recordMissed(
        occurrence: DoseOccurrence, deliveredAt: Long,
        trackingEnabled: Boolean, checkedAt: Long
    ): RecordOutcome = synchronized(preferences) {
        if (!DoseDeadline.isDue(deliveredAt, checkedAt, trackingEnabled)) return@synchronized RecordOutcome.FAILED
        recordOnce(occurrence) {
            store.recordMissed(
                occurrence.id, occurrence.medicationId, occurrence.medicationName,
                occurrence.scheduledTime, deliveredAt, trackingEnabled, checkedAt
            )
        }
    }

    /** Records explicit post-deadline correction for an unanswered dose record. */
    fun recordMissedResponse(doseId: String, taken: Boolean, responseTime: Long): Boolean =
        synchronized(preferences) {
            val prior = get(doseId) ?: return@synchronized false
            if (!canCorrectMissedDose(prior) || responseTime < 0L) return@synchronized false
            if (taken) store.recordTaken(
                prior.id, prior.medicationId, prior.name,
                prior.scheduledTime, responseTime
            )
            else store.recordNotTaken(
                prior.id, prior.medicationId, prior.name,
                prior.scheduledTime, responseTime
            )
        }

    // Ordinary notification responses and timeouts cannot overwrite an existing result.
    // Explicit late corrections use recordMissedResponse instead.
    private fun recordOnce(occurrence: DoseOccurrence, write: () -> Boolean): RecordOutcome {
        if (occurrence.medicationId.isBlank() || occurrence.medicationName.isBlank() ||
            occurrence.scheduledTime < 0L
        ) return RecordOutcome.FAILED
        val prior = find(occurrence)
        if (prior != null) {
            return if (prior.medicationId == occurrence.medicationId &&
                prior.scheduledTime == occurrence.scheduledTime
            ) RecordOutcome.ALREADY_RECORDED
            else RecordOutcome.FAILED
        }
        return if (write()) RecordOutcome.INSERTED else RecordOutcome.FAILED
    }
}
