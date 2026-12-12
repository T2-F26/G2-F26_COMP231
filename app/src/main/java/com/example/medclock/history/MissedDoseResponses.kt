package com.example.medclock.history

/** Only a genuine unanswered record can be corrected; explicit answers never change. */
fun canCorrectMissedDose(record: DoseRecord): Boolean =
    record.status == DoseStatus.MISSED.label && record.responseTime == null &&
        record.id.isNotBlank() && record.medicationId.isNotBlank() && record.scheduledTime >= 0L

/** Show at most the most recent recorded dose for each active medication.
 * Older misses remain in History; a later answered dose must not expose an older miss.
 */
fun latestUnansweredDoses(records: List<DoseRecord>, activeMedicationIds: Set<String>): Map<String, DoseRecord> =
    records.asSequence().filter { it.medicationId in activeMedicationIds }
        .groupBy { it.medicationId }
        .mapNotNull { (id, doses) ->
            doses.maxByOrNull { it.scheduledTime }?.takeIf(::canCorrectMissedDose)?.let { id to it }
        }.toMap()
