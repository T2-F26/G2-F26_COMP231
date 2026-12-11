package com.example.medclock.history

import java.time.LocalDateTime

enum class DoseStatus { TAKEN, NOT_TAKEN, MISSED }

/**
 * One saved response to one scheduled dose
 *
 * [doseId] uniquely identifies a scheduled dose (medication + scheduled time), so a
 * second tap on the same reminder maps to the same id and cannot create a duplicate.
 * A MISSED record never has a response time - the app does not claim whether the
 * dose was actually taken.
 */
data class DoseRecord(
    val doseId: String,
    val medicationId: String,
    val medicationName: String,
    val scheduledAt: LocalDateTime,
    val respondedAt: LocalDateTime?,
    val status: DoseStatus
) {
    init {
        require((status == DoseStatus.MISSED) == (respondedAt == null)) {
            "MISSED records must have no response time; TAKEN/NOT_TAKEN must have one."
        }
    }

    companion object {
        fun idFor(medicationId: String, scheduledAt: LocalDateTime): String =
            "$medicationId@$scheduledAt"

        fun taken(medicationId: String, name: String, scheduledAt: LocalDateTime, respondedAt: LocalDateTime) =
            DoseRecord(idFor(medicationId, scheduledAt), medicationId, name, scheduledAt, respondedAt, DoseStatus.TAKEN)

        fun notTaken(medicationId: String, name: String, scheduledAt: LocalDateTime, respondedAt: LocalDateTime) =
            DoseRecord(idFor(medicationId, scheduledAt), medicationId, name, scheduledAt, respondedAt, DoseStatus.NOT_TAKEN)

        fun missed(medicationId: String, name: String, scheduledAt: LocalDateTime) =
            DoseRecord(idFor(medicationId, scheduledAt), medicationId, name, scheduledAt, null, DoseStatus.MISSED)
    }
}
