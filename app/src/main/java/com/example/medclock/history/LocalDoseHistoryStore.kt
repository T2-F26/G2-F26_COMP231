package com.example.medclock.history

import android.content.SharedPreferences

// Local persistence for the shared dose history records.
class LocalDoseHistoryStore(
    private val preferences: SharedPreferences,
    private val historyKey: String = "doseHistory"
) {
    fun loadJson(): String = synchronized(preferences) {
        preferences.getString(historyKey, "[]") ?: "[]"
    }

    fun recordTaken(doseId: String, medicationId: String, medicationName: String,
        scheduledTime: Long, responseTime: Long = System.currentTimeMillis()): Boolean = update {
        DoseHistoryUpdate.recordTaken(it, doseId, medicationId, medicationName, scheduledTime, responseTime)
    }

    fun recordNotTaken(doseId: String, medicationId: String, medicationName: String,
        scheduledTime: Long, responseTime: Long = System.currentTimeMillis()): Boolean = update {
        DoseHistoryUpdate.recordNotTaken(it, doseId, medicationId, medicationName, scheduledTime, responseTime)
    }

    fun recordMissed(doseId: String, medicationId: String, medicationName: String,
        scheduledTime: Long, deliveredAt: Long, trackingEnabled: Boolean,
        checkedAt: Long = System.currentTimeMillis()): Boolean = update {
        DoseHistoryUpdate.recordMissed(it, doseId, medicationId, medicationName,
            scheduledTime, deliveredAt, checkedAt, trackingEnabled)
    }

    private fun update(change: (String) -> String?): Boolean = synchronized(preferences) {
        val stored = preferences.all[historyKey]
        if (stored != null && stored !is String) return@synchronized false
        val original = stored as? String ?: "[]"
        val changed = change(original) ?: return@synchronized false
        if (changed == original) return@synchronized true
        preferences.edit().putString(historyKey, changed).commit()
    }
}
