package com.example.medclock.iteration2

import org.junit.Test

class Iteration2TaskTest {
    @Test
    fun supplyNotificationsAndAppointmentUpdates() {
        Iteration2TaskChecks.runAll()
    }

    @Test
    fun doseHistoryResponsesAndTimeouts() {
        DoseHistoryTaskChecks.runAll()
    }
}
