package com.example.medclock.history

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.history.LocalDoseHistoryStore
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DoseHistoryRepositoryIntegrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceName = "shared_history_${UUID.randomUUID()}"
    private val preferences get() = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
    private val repository get() = DoseHistoryRepository(preferences)
    private val legacy get() = LocalDoseHistoryStore(preferences)
    private val time = 1_800_000_000_000L
    private fun dose(offset: Long = 0L) = DoseOccurrence("med-1", "Sample medication", time + offset)

    @After fun cleanup() { context.deleteSharedPreferences(preferenceName) }

    @Test fun existingJsonRecordsAreReadWithoutMigration() {
        val item = dose()
        assertTrue(legacy.recordTaken("legacy-id", item.medicationId, item.medicationName, time, time + 1000))
        val before = legacy.loadJson()
        val row = repository.getAll().single()
        assertEquals("legacy-id", row.id)
        assertEquals(time + 1000, row.responseTime ?: -1L)
        assertEquals(before, legacy.loadJson())
        assertEquals(RecordOutcome.ALREADY_RECORDED, repository.recordResponse(item, false, time + 2000))
        assertEquals(before, legacy.loadJson())
    }

    @Test fun repositoryAndControllerReadTheSameSavedRecords() {
        val first = dose()
        val second = dose(60_000)
        assertEquals(RecordOutcome.INSERTED, repository.recordResponse(first, true, time + 1000))
        val controller = DoseResponseController(context, preferenceName)
        assertTrue(controller.respond(second, false, second.scheduledTime + 1000))
        assertEquals(listOf(second.id, first.id), repository.getAll().map { it.id })
        assertEquals(listOf("Not Taken", "Taken"), controller.records().map { it.status })
        assertEquals(2, JSONArray(legacy.loadJson()).length())
        assertFalse(preferences.contains("dose_history"))
    }

    @Test fun firstResponseAndTimestampSurviveRepeatedActionsAndTimeout() {
        val item = dose()
        assertEquals(RecordOutcome.INSERTED, repository.recordResponse(item, false, time + 299_999))
        assertEquals(RecordOutcome.ALREADY_RECORDED, repository.recordResponse(item, true, time + 300_001))
        assertEquals(RecordOutcome.ALREADY_RECORDED, repository.recordMissed(item, time, true, time + 300_000))
        val row = repository.getAll().single()
        assertEquals("Not Taken", row.status)
        assertEquals(time + 299_999, row.responseTime ?: -1L)
    }

    @Test fun missedRequiresEnabledTrackingAndDeadlineAndRemainsTerminalInApp() {
        val item = dose()
        assertEquals(RecordOutcome.FAILED, repository.recordMissed(item, time, false, time + 300_000))
        assertEquals(RecordOutcome.FAILED, repository.recordMissed(item, time, true, time + 299_999))
        assertTrue(repository.isEmpty())
        assertEquals(RecordOutcome.INSERTED, repository.recordMissed(item, time, true, time + 300_000))
        assertEquals(RecordOutcome.ALREADY_RECORDED, repository.recordResponse(item, true, time + 300_001))
        val row = repository.getAll().single()
        assertEquals("Missed", row.status)
        assertNull(row.responseTime)
    }

    @Test fun corruptedStorageIsNotOverwritten() {
        assertTrue(preferences.edit().putString("doseHistory", "broken").commit())
        assertEquals(RecordOutcome.FAILED, repository.recordResponse(dose(), true, time + 1000))
        assertEquals("broken", preferences.getString("doseHistory", null))
    }
}
