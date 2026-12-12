package com.example.medclock.diagnostics

import android.content.SharedPreferences

class LocalAppointmentScheduleStore(private val preferences: SharedPreferences) {
    fun save(appointmentId: String, date: String, time: String): Boolean {
        return synchronized(preferences) {
            val updated = AppointmentScheduleUpdate.updatedJson(
                preferences.getString("appointments", "[]"), appointmentId, date, time
            ) ?: return@synchronized false
            preferences.edit().putString("appointments", updated).commit()
        }
    }
}
