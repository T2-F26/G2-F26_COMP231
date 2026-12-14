package com.example.medclock.appointments

/**
 * Shared data model representing an appointment record stored on-device,
 * rendered in UI screens, and delivered by appointment reminder receivers.
 *
 * @property id Unique identifier for the appointment record.
 * @property title Primary title or summary of the appointment visit.
 * @property date Scheduled date string formatted as ISO `YYYY-MM-DD`.
 * @property time Scheduled time string formatted as 24-hour `HH:mm`.
 * @property doctor Healthcare provider name (required for new or edited records).
 * @property location Clinic or medical center location (required for new or edited records).
 * @property notes Optional additional notes or visit instructions.
 */
data class Appointment(
    val id: String,
    val title: String,
    val date: String,
    val time: String,
    val doctor: String = "",
    val location: String = "",
    val notes: String = ""
)

/**
 * Represents the outcome of an appointment mutation operation such as
 * rescheduling, updating contact details, or validating input data.
 */
sealed interface AppointmentResult {

    /**
     * Operation succeeded.
     *
     * @property appointment Updated [Appointment] record.
     * @property reminder Result of refreshing or scheduling the appointment alarm.
     */
    data class Success(
        val appointment: Appointment,
        val reminder: AppointmentReminderResult
    ) : AppointmentResult

    /**
     * Input validation failed.
     *
     * @property errors Map of field identifiers to localized error message descriptions.
     */
    data class Invalid(val errors: Map<String, String>) : AppointmentResult

    /** The target appointment record could not be found in persistence. */
    data object NotFound : AppointmentResult

    /** Failed to persist appointment record changes to shared preferences. */
    data object SaveFailed : AppointmentResult
}
