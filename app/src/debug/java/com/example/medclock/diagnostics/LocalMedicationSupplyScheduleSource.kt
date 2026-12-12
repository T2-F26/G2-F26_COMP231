package com.example.medclock.diagnostics

import android.content.SharedPreferences
import android.content.Context

class LocalMedicationSupplyScheduleSource(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("medclock_demo_medications", Context.MODE_PRIVATE)
    )

    fun load(medicationId: String): MedicationSupplySchedule? {
        return MedicationSupplySchedule.read(preferences.getString("medications", "[]"), medicationId)
    }
}
