package com.example.medclock.supply

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupplyReminderUpdaterTest {

    private class FakeNotifier(var showSucceeds: Boolean = true) : SupplyReminderNotifier {
        val shown = mutableMapOf<String, Int>()
        val events = mutableListOf<String>()

        override fun show(medicationId: String, medicationName: String, estimatedDays: Int): Boolean {
            events += "show:$medicationId:$estimatedDays"
            if (showSucceeds) shown[medicationId] = estimatedDays
            return showSucceeds
        }

        override fun cancel(medicationId: String) {
            events += "cancel:$medicationId"
            shown.remove(medicationId)
        }
    }

    private fun ready(daysLeft: Int) = SupplyCheckResult.Ready(
        supply = daysLeft.toDouble(),
        dosePerIntake = 1.0,
        intakesPerDay = 1,
        dailyConsumption = 1.0,
        daysLeft = daysLeft
    )

    @Test
    fun lowSupplyShowsReminder() {
        val notifier = FakeNotifier()

        val action = SupplyReminderUpdater(notifier).onSupplyChanged("med-1", "Paracetamol", ready(5))

        assertEquals(SupplyReminderAction.Shown, action)
        assertEquals(mapOf("med-1" to 5), notifier.shown)
    }

    @Test
    fun thresholdDayIsStillLow() {
        val notifier = FakeNotifier()

        val action = SupplyReminderUpdater(notifier).onSupplyChanged("med-1", "Paracetamol", ready(7))

        assertEquals(SupplyReminderAction.Shown, action)
    }

    @Test
    fun usingSupplyUpdatesTheSameReminder() {
        val notifier = FakeNotifier()
        val updater = SupplyReminderUpdater(notifier)

        updater.onSupplyChanged("med-1", "Paracetamol", ready(6))
        updater.onSupplyChanged("med-1", "Paracetamol", ready(4))

        assertEquals(mapOf("med-1" to 4), notifier.shown)
    }

    @Test
    fun refillAboveThresholdCancelsReminder() {
        val notifier = FakeNotifier()
        val updater = SupplyReminderUpdater(notifier)
        updater.onSupplyChanged("med-1", "Paracetamol", ready(3))

        val action = updater.onSupplyChanged("med-1", "Paracetamol", ready(30))

        assertEquals(SupplyReminderAction.Cancelled, action)
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun missingDataCancelsStaleReminder() {
        val notifier = FakeNotifier()
        val updater = SupplyReminderUpdater(notifier)
        updater.onSupplyChanged("med-1", "Paracetamol", ready(2))

        assertEquals(
            SupplyReminderAction.Cancelled,
            updater.onSupplyChanged("med-1", "Paracetamol", SupplyCheckResult.MissingSupply)
        )
        assertEquals(
            SupplyReminderAction.Cancelled,
            updater.onSupplyChanged("med-1", "Paracetamol", SupplyCheckResult.MissingDailyConsumption)
        )
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun onlyTheChangedMedicationIsAffected() {
        val notifier = FakeNotifier()
        val updater = SupplyReminderUpdater(notifier)
        updater.onSupplyChanged("med-1", "Paracetamol", ready(2))
        updater.onSupplyChanged("med-2", "Ibuprofen", ready(1))

        updater.onSupplyChanged("med-1", "Paracetamol", ready(20))

        assertEquals(mapOf("med-2" to 1), notifier.shown)
    }

    @Test
    fun customThresholdIsUsed() {
        val notifier = FakeNotifier()
        val updater = SupplyReminderUpdater(notifier, thresholdDays = 3)

        assertEquals(SupplyReminderAction.Cancelled, updater.onSupplyChanged("med-1", "A", ready(5)))
        assertEquals(SupplyReminderAction.Shown, updater.onSupplyChanged("med-1", "A", ready(3)))
    }

    @Test
    fun notifierFailureIsReported() {
        val notifier = FakeNotifier(showSucceeds = false)

        val action = SupplyReminderUpdater(notifier).onSupplyChanged("med-1", "Paracetamol", ready(1))

        assertEquals(SupplyReminderAction.Failed, action)
    }

    @Test
    fun blankMedicationIdDoesNothing() {
        val notifier = FakeNotifier()

        val action = SupplyReminderUpdater(notifier).onSupplyChanged(" ", "Paracetamol", ready(1))

        assertEquals(SupplyReminderAction.Failed, action)
        assertTrue(notifier.events.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeThresholdIsRejected() {
        SupplyReminderUpdater(FakeNotifier(), thresholdDays = -1)
    }
}
