package com.example.medclock.verification

import org.junit.Test

class ComponentVerificationTest {
    @Test
    fun supplyNotificationsAndAppointmentUpdates() {
        SupplyAppointmentChecks.runAll()
    }

    @Test
    fun doseHistoryResponsesAndTimeouts() {
        DoseHistoryTaskChecks.runAll()
    }
}
