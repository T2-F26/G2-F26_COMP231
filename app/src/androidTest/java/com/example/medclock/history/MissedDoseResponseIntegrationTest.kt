package com.example.medclock.history

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MissedDoseResponseIntegrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "missed_response_${UUID.randomUUID()}"
    private val prefs get() = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private val repo get() = DoseHistoryRepository(prefs)
    private val time = 1_800_000_000_000L
    private val dose = DoseOccurrence("med-${UUID.randomUUID()}", "Test medication", time)
    @After fun cleanup() { context.deleteSharedPreferences(name) }

    @Test fun explicitLateTakenPreservesOriginalDoseAndMissedFact() {
        assertEquals(RecordOutcome.INSERTED, repo.recordMissed(dose, time, true, time + 300_000))
        assertNull(repo.getAll().single().responseTime)
        val controller = DoseResponseController(context, name)
        assertTrue(controller.recordMissedResponse(dose.id, true, time + 301_000))
        val row = DoseHistoryRepository(prefs).getAll().single()
        assertEquals(dose.id, row.id)
        assertEquals(time, row.scheduledTime)
        assertEquals("Taken", row.status)
        assertEquals(time + 301_000, row.responseTime ?: -1L)
        assertTrue(row.wasMissed)
        assertFalse(controller.recordMissedResponse(dose.id, false, time + 400_000))
        assertEquals(row, repo.getAll().single())
    }
    @Test fun lateNotTakenDoesNotCreateDuplicateOrChangeOtherDose() {
        val other = dose.copy(scheduledTime = time + 600_000)
        repo.recordMissed(dose, time, true, time + 300_000)
        repo.recordResponse(other, true, time + 601_000)
        assertTrue(repo.recordMissedResponse(dose.id, false, time + 301_000))
        assertEquals(2, repo.getAll().size)
        assertEquals("Not Taken", repo.get(dose.id)?.status)
        assertEquals(true, repo.get(dose.id)?.wasMissed)
        assertEquals("Taken", repo.get(other.id)?.status)
    }
    @Test fun missingDoseAndPreviouslyAnsweredDoseAreRejected() {
        assertFalse(repo.recordMissedResponse(dose.id, true, time))
        assertTrue(repo.isEmpty())
        repo.recordResponse(dose, false, time + 1000)
        assertFalse(repo.recordMissedResponse(dose.id, true, time + 301_000))
        assertEquals("Not Taken", repo.getAll().single().status)
    }
    @Test fun normalNotificationResponseStillRespectsMissedDeadline() {
        repo.recordMissed(dose, time, true, time + 300_000)
        val controller = DoseResponseController(context, name)
        assertTrue(controller.respond(dose, true, time + 301_000))
        assertEquals("Missed", repo.getAll().single().status)
        assertNull(repo.getAll().single().responseTime)
    }
}
