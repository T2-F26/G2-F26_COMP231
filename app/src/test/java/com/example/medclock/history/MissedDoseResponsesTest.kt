package com.example.medclock.history

import org.junit.Assert.*
import org.junit.Test

class MissedDoseResponsesTest {
    private fun dose(id: String, time: Long, status: String = "Missed", response: Long? = null) =
        DoseRecord("$id:$time", id, "Medication $id", time, status, response)

    @Test fun latestMissedDoseIsSelectedByItsExactIdentity() {
        val first = dose("a", 100L)
        val second = dose("a", 200L)
        assertEquals(mapOf("a" to second), latestUnansweredDoses(listOf(first, second), setOf("a")))
    }
    @Test fun laterAnswerHidesOlderUnansweredRecord() {
        assertTrue(latestUnansweredDoses(listOf(dose("a", 100L), dose("a", 200L, "Taken", 201L)), setOf("a")).isEmpty())
    }
    @Test fun deletedMedicationIsNotOffered() {
        assertTrue(latestUnansweredDoses(listOf(dose("a", 100L)), emptySet()).isEmpty())
    }
    @Test fun noButtonsForExplicitAnswerOrInvalidRecord() {
        assertFalse(canCorrectMissedDose(dose("a", 100L, "Taken", 120L)))
        assertFalse(canCorrectMissedDose(dose("a", 100L, "Not Taken", 120L)))
        assertFalse(canCorrectMissedDose(dose("a", 100L, "Missed", 120L)))
        assertFalse(canCorrectMissedDose(dose("a", -1L)))
    }
    @Test fun differentMedicationsRemainIndependent() {
        val a = dose("a", 100L); val b = dose("b", 200L)
        assertEquals(mapOf("a" to a, "b" to b), latestUnansweredDoses(listOf(a,b), setOf("a","b")))
    }
}
