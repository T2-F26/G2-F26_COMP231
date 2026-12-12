package com.example.medclock.support

import com.example.medclock.R

internal data class GuideVideo(
    val id: String,
    val title: String,
    val description: String,
    val durationLabel: String,
    val resourceId: Int
)

internal object OfflineGuideCatalog {
    val videos = listOf(
        GuideVideo("medications", "Managing Medications", "Add, edit, schedule and manage your supply.", "1:45", R.raw.managing_medications),
        GuideVideo("appointments", "Managing Appointments", "Create and manage your appointments.", "1:02", R.raw.managing_appointments),
        GuideVideo("history", "Reminders and History", "Record and review medication responses.", "0:55", R.raw.reminders_and_history),
        GuideVideo("settings", "Settings and Support", "Customize your display and find help.", "0:53", R.raw.settings_and_support)
    )

    fun find(id: String?): GuideVideo? = videos.firstOrNull { it.id == id }
}
