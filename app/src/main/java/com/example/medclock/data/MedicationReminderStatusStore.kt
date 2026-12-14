package com.example.medclock.data

import android.content.Context

/**
 * Persistence manager for individual medication notification ON/OFF preference states.
 *
 * @param context Application context.
 */
class MedicationReminderStatusStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        "medclock_reminder_settings",
        Context.MODE_PRIVATE
    )

    private fun keyFor(medicationId: String): String = "reminder_enabled_$medicationId"

    /**
     * Saves the reminder enabled state for a specified medication ID.
     *
     * @param medicationId Target medication identifier.
     * @param enabled `true` to enable reminders; `false` to disable.
     * @return `true` if saved successfully; `false` if ID is blank.
     */
    fun saveReminderEnabled(medicationId: String, enabled: Boolean): Boolean {
        if (medicationId.isBlank()) {
            return false
        }

        return preferences.edit()
            .putBoolean(keyFor(medicationId), enabled)
            .commit()
    }

    /**
     * Retrieves the saved reminder state for a medication ID.
     *
     * @param medicationId Target medication identifier.
     * @return `true`/`false` if set; `null` if no preference exists.
     */
    fun getReminderEnabled(medicationId: String): Boolean? {
        if (medicationId.isBlank()) {
            return null
        }

        val key = keyFor(medicationId)
        if (!preferences.contains(key)) {
            return null
        }

        return preferences.getBoolean(key, true)
    }

    /**
     * Removes the reminder state entry when a medication is deleted.
     *
     * @param medicationId Target medication identifier.
     * @return `true` if removed; `false` if ID is blank.
     */
    fun deleteReminderStatus(medicationId: String): Boolean {
        if (medicationId.isBlank()) {
            return false
        }

        return preferences.edit()
            .remove(keyFor(medicationId))
            .commit()
    }
}
