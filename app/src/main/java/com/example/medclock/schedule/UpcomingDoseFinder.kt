package com.example.medclock.schedule

import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Representation of a medication's saved daily schedule.
 *
 * @property medicationId Unique medication identifier.
 * @property medicationName Medication display name.
 * @property doseTimes List of scheduled daily dose times.
 * @property remindersEnabled Whether notifications are enabled.
 * @property weekdays Active ISO weekdays set.
 */
data class SavedDoseSchedule(
    val medicationId: String,
    val medicationName: String,
    val doseTimes: List<LocalTime>,
    val remindersEnabled: Boolean = true,
    val weekdays: Set<Int> = EVERY_WEEKDAY
)

/** Contract for loading medication schedule definitions. */
interface MedicationScheduleSource {
    /** Loads all saved dose schedules. */
    fun loadSchedules(): List<SavedDoseSchedule>
}

/**
 * Data model for an upcoming medication dose item.
 *
 * @property medicationId Target medication identifier.
 * @property medicationName Display name of medication.
 * @property scheduledAt Chronological scheduled dose datetime.
 */
data class UpcomingDose(
    val medicationId: String,
    val medicationName: String,
    val scheduledAt: LocalDateTime
)

/**
 * Evaluates medication schedules and returns upcoming doses in chronological order.
 *
 * @property source Data source implementing [MedicationScheduleSource].
 */
class UpcomingDoseFinder(
    private val source: MedicationScheduleSource
) {
    /**
     * Finds and returns all upcoming medication doses relative to [currentTime].
     *
     * @param currentTime Reference system timestamp.
     * @return Chronologically sorted list of [UpcomingDose] items.
     */
    fun findUpcomingDoses(
        currentTime: LocalDateTime = LocalDateTime.now()
    ): List<UpcomingDose> {
        val schedules = source.loadSchedules()
        val upcomingDoses = mutableListOf<UpcomingDose>()

        for (medication in schedules) {
            if (!medication.remindersEnabled) {
                continue
            }

            for (doseTime in medication.doseTimes.distinct()) {
                val nextDose = nextScheduledTime(currentTime, doseTime, medication.weekdays, inclusive = true) ?: continue

                upcomingDoses.add(
                    UpcomingDose(
                        medicationId = medication.medicationId,
                        medicationName = medication.medicationName,
                        scheduledAt = nextDose
                    )
                )
            }
        }

        return upcomingDoses.sortedBy { it.scheduledAt }
    }
}
