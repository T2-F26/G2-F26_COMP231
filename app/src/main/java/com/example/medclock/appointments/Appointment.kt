package com.example.medclock.appointments

// One shared model for the existing on-device records, UI and reminder receiver.
data class Appointment(
    val id: String,
    val title: String,
    val date: String,
    val time: String,
    val doctor: String = "",
    val location: String = "",
    val notes: String = ""
)


sealed interface AppointmentResult {
    data class Success(val appointment: Appointment, val reminder: AppointmentReminderResult) : AppointmentResult
    data class Invalid(val errors: Map<String, String>) : AppointmentResult
    data object NotFound : AppointmentResult
    data object SaveFailed : AppointmentResult
}
