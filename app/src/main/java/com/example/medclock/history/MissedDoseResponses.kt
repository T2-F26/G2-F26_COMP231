package com.example.medclock.history

/**
 * Determines whether a dose record represents a genuine unanswered missed dose eligible for manual user response.
 * Explicitly answered doses (Taken / Not Taken) cannot be re-answered.
 *
 * @param record Target [DoseRecord].
 * @return `true` if eligible for correction; `false` otherwise.
 */
fun canCorrectMissedDose(record: DoseRecord): Boolean =
    record.status == DoseStatus.MISSED.label && record.responseTime == null &&
            record.id.isNotBlank() && record.medicationId.isNotBlank() && record.scheduledTime >= 0L

/**
 * Filters dose history logs to return a map of medication ID to its most recent unanswered [DoseRecord].
 * Older misses remain stored in history logs, but only the latest unanswered dose is exposed for active response.
 *
 * @param records Complete list of historical dose records.
 * @param activeMedicationIds Set of currently saved medication IDs.
 * @return Map of medication ID to latest unanswered [DoseRecord].
 */
fun latestUnansweredDoses(
    records: List<DoseRecord>,
    activeMedicationIds: Set<String>
): Map<String, DoseRecord> =
    records.asSequence().filter { it.medicationId in activeMedicationIds }
        .groupBy { it.medicationId }
        .mapNotNull { (id, doses) ->
            doses.maxByOrNull { it.scheduledTime }?.takeIf(::canCorrectMissedDose)?.let { id to it }
        }.toMap()
