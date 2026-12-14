package com.example.medclock.appointments

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * Required-field validator for appointment creation and editing forms.
 * Notes field is optional and not validated.
 */
object AppointmentValidator {

    /**
     * Validates required appointment form input fields.
     *
     * @param doctor Doctor or provider name.
     * @param location Clinic or location description.
     * @param date Date string (`YYYY-MM-DD`).
     * @param time Time string (`HH:mm`).
     * @return Map of field identifier to localized error message. An empty map indicates all fields are valid.
     */
    fun validate(doctor: String, location: String, date: String, time: String): Map<String, String> {
        val errors = linkedMapOf<String, String>()

        if (doctor.isBlank()) errors["doctor"] = "Doctor's name is required."
        if (location.isBlank()) errors["location"] = "Location is required."

        if (date.isBlank()) errors["date"] = "Date is required."
        else try {
            LocalDate.parse(date.trim())
        } catch (e: DateTimeParseException) {
            errors["date"] = "Enter a valid date (yyyy-MM-dd)."
        }

        if (time.isBlank()) errors["time"] = "Time is required."
        else try {
            LocalTime.parse(time.trim())
        } catch (e: DateTimeParseException) {
            errors["time"] = "Enter a valid time (HH:mm)."
        }

        return errors
    }
}
