package com.example.medclock.schedule

import java.time.ZonedDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Test
import org.junit.Assert.assertTrue

class MedicationReminderOrderTest {
    val now = ZonedDateTime.of(2026, 12, 11, 10, 0, 0, 0, ZoneId.of("America/Toronto"))
    val daily = MedicationReminderSchedule("a", listOf("08:00", "20:00"))
    val friday = MedicationReminderSchedule("b", listOf("12:00"), setOf(5))
    val monday = MedicationReminderSchedule("c", listOf("09:00"), setOf(1))
    val disabled = MedicationReminderSchedule("d", listOf("10:01"), enabled = false)
    val unscheduled = MedicationReminderSchedule("e", emptyList())
    val invalid = MedicationReminderSchedule("f", listOf("bad"))
    @Test fun earliestFutureAlert() { assertTrue(nextMedicationReminder(daily, now) == now.withHour(20)) }
    @Test fun sortUpcomingAndKeepOtherRecords() { assertTrue(orderMedicationReminders(listOf(disabled, monday, daily, friday, unscheduled), now).map { it.medicationId } == listOf("b", "a", "c", "d", "e")) }
    @Test fun skipUnselectedWeekdays() { assertTrue(nextMedicationReminder(monday, now) == now.plusDays(3).withHour(9)) }
    @Test fun wrapToNextWeek() { assertTrue(nextMedicationReminder(friday, now.withHour(13)) == now.plusWeeks(1).withHour(12)) }
    @Test fun disabledHasNoNextAlert() { assertTrue(nextMedicationReminder(disabled, now) == null) }
    @Test fun missingAndInvalidTimes() { assertTrue(nextMedicationReminder(unscheduled, now) == null && nextMedicationReminder(invalid, now) == null) }
    @Test fun oneRecordPerMedication() { assertTrue(orderMedicationReminders(listOf(daily), now).size == 1) }
    @Test fun pastOrExactTimeMovesForward() { assertTrue(nextMedicationReminder(MedicationReminderSchedule("g", listOf("10:00")), now) == now.plusDays(1)) }
    @Test fun displayRelativeDate() { assertTrue(formatMedicationReminder(now.plusDays(1), now, Locale.US) == "Tomorrow, 10:00 AM") }
    @Test fun daylightSavingGapMatchesScheduler() { assertTrue(nextMedicationReminder(MedicationReminderSchedule("h", listOf("02:30")), ZonedDateTime.of(2026, 3, 7, 12, 0, 0, 0, now.zone))?.toLocalTime() == java.time.LocalTime.of(3,30)) }
}
