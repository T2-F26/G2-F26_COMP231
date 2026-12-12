package com.example.medclock.history

// Epoch milliseconds preserve the
// actual scheduled instant even across time-zone or daylight-saving changes.
enum class DoseStatus(val label: String) {
    TAKEN("Taken"), NOT_TAKEN("Not Taken"), MISSED("Missed");

    companion object {
        fun fromLabel(label: String): DoseStatus? = values().firstOrNull { it.label == label }
    }
}

data class DoseRecord(
    val id: String,
    val medicationId: String,
    val name: String,
    val scheduledTime: Long,
    val status: String,
    val responseTime: Long?,
    val wasMissed: Boolean = false
) {
    companion object {
        fun idFor(medicationId: String, scheduledTime: Long): String = "$medicationId:$scheduledTime"
    }
}

// Keep the original controller/UI type name source-compatible.
typealias DoseHistoryRecord = DoseRecord
