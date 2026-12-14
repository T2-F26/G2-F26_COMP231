package com.example.medclock.history

import android.content.SharedPreferences

/**
 * Local storage manager for JSON dose history records stored in [SharedPreferences].
 *
 * @property preferences Shared preferences store instance.
 * @property historyKey Preference key storing the JSON array string.
 */
class LocalDoseHistoryStore(
    private val preferences: SharedPreferences,
    private val historyKey: String = "doseHistory"
) {
    /** Loads the raw JSON string containing saved history records. */
    fun loadJson(): String = synchronized(preferences) {
        preferences.getString(historyKey, "[]") ?: "[]"
    }

    /** Appends or updates a Taken status entry for a dose occurrence. */
    fun recordTaken(
        doseId: String, medicationId: String, medicationName: String,
        scheduledTime: Long, responseTime: Long = System.currentTimeMillis()
    ): Boolean = update {
        DoseHistoryUpdate.recordTaken(it, doseId, medicationId, medicationName, scheduledTime, responseTime)
    }

    /** Appends or updates a Not Taken status entry for a dose occurrence. */
    fun recordNotTaken(
        doseId: String, medicationId: String, medicationName: String,
        scheduledTime: Long, responseTime: Long = System.currentTimeMillis()
    ): Boolean = update {
        DoseHistoryUpdate.recordNotTaken(it, doseId, medicationId, medicationName, scheduledTime, responseTime)
    }

    /** Appends a Missed status entry for an expired dose occurrence notification. */
    fun recordMissed(
        doseId: String, medicationId: String, medicationName: String,
        scheduledTime: Long, deliveredAt: Long, trackingEnabled: Boolean,
        checkedAt: Long = System.currentTimeMillis()
    ): Boolean = update {
        DoseHistoryUpdate.recordMissed(
            it, doseId, medicationId, medicationName,
            scheduledTime, deliveredAt, checkedAt, trackingEnabled
        )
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
