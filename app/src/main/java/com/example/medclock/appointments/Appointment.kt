package com.example.medclock.appointments

import java.time.LocalDateTime

data class Appointment(
    val id: String,
    val doctor: String,
    val location: String,
    val dateTime: LocalDateTime,
    val notes: String = "",
    val reminderEnabled: Boolean = true,
    /** How long before the visit the reminder fires (US-22). Align with the team's US-22 setting. */
    val reminderLeadMinutes: Long = 60
) {
    /** When the reminder should fire. */
    val reminderTime: LocalDateTime get() = dateTime.minusMinutes(reminderLeadMinutes)
}

sealed interface AppointmentResult {
    data class Success(val appointment: Appointment) : AppointmentResult

    /** Validation failed; nothing was saved and the previous record is untouched. */
    data class Invalid(val errors: Map<String, String>) : AppointmentResult

    data object NotFound : AppointmentResult
}
