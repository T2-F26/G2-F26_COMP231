package com.example.medclock.support

import com.example.medclock.R

/**
 * Data model for bundled offline video user guides.
 *
 * @property id Unique guide identifier string.
 * @property title Guide title text.
 * @property description Short description of guide content.
 * @property durationLabel Formatted duration label (e.g., "1:45").
 * @property resourceId Raw MP4 video resource ID.
 */
internal data class GuideVideo(
    val id: String,
    val title: String,
    val description: String,
    val durationLabel: String,
    val resourceId: Int
)

/** Catalog of bundled offline MP4 video user guides. */
internal object OfflineGuideCatalog {
    /** List of all supported offline user guide videos. */
    val videos = listOf(
        GuideVideo("medications", "Managing Medications", "Add, edit, schedule and manage your supply.", "1:45", R.raw.managing_medications),
        GuideVideo("appointments", "Managing Appointments", "Create and manage your appointments.", "1:02", R.raw.managing_appointments),
        GuideVideo("history", "Reminders and History", "Record and review medication responses.", "0:55", R.raw.reminders_and_history),
        GuideVideo("settings", "Settings and Support", "Customize your display and find help.", "0:53", R.raw.settings_and_support)
    )

    /**
     * Finds a guide video by its ID string.
     *
     * @param id Guide ID.
     * @return Matching [GuideVideo] or `null`.
     */
    fun find(id: String?): GuideVideo? = videos.firstOrNull { it.id == id }
}
