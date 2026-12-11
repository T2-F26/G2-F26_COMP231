package com.example.medclock.history

import android.content.Context
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.iteration2.DoseHistoryUpdate
import com.example.medclock.iteration2.LocalDoseHistoryStore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class TakenRecordChecksTest {

    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefName = "taken_record_checks_${UUID.randomUUID()}"
    private lateinit var prefs: SharedPreferences
    private lateinit var store: LocalDoseHistoryStore

    private val medicationId = "taken-check-med"
    private val medicationName = "Test medication"
    private val scheduled = 1_800_000_000_000L
    private val doseId = "$medicationId:$scheduled"

    @Before
    fun setUp() {
        prefs = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = LocalDoseHistoryStore(prefs)
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
        context.deleteSharedPreferences(prefName)
    }

    private fun rows(json: String = store.loadJson()): List<JSONObject> {
        val array = JSONArray(json)
        return (0 until array.length()).map { array.getJSONObject(it) }
    }

    private fun recordTaken(
        responseTime: Long,
        id: String = doseId,
        scheduledTime: Long = scheduled
    ): Boolean = store.recordTaken(id, medicationId, medicationName, scheduledTime, responseTime)

    @Test
    fun takenSavesOneCompleteRecord() {
        assertTrue(recordTaken(scheduled + 60_000))

        val row = rows().single()
        assertEquals(doseId, row.getString("doseId"))
        assertEquals(medicationId, row.getString("medicationId"))
        assertEquals(medicationName, row.getString("medicationName"))
        assertEquals(scheduled, row.getLong("scheduledTime"))
        assertEquals(DoseHistoryUpdate.TAKEN, row.getString("status"))
    }

    @Test
    fun recordedTimeIsTheActionTime() {
        val tappedAt = scheduled + 90_000

        assertTrue(recordTaken(tappedAt))

        val row = rows().single()
        assertEquals(tappedAt, row.getLong("responseTime"))
        assertNotEquals(row.getLong("scheduledTime"), row.getLong("responseTime"))
        assertEquals(scheduled, row.getLong("scheduledTime"))
    }

    @Test
    fun repeatedTakenKeepsTheFirstRecord() {
        val firstTap = scheduled + 30_000
        assertTrue(recordTaken(firstTap))
        val savedAfterFirstTap = store.loadJson()

        assertTrue(recordTaken(scheduled + 45_000))
        assertTrue(recordTaken(scheduled + 120_000))

        assertEquals(savedAfterFirstTap, store.loadJson())
        val row = rows().single()
        assertEquals(DoseHistoryUpdate.TAKEN, row.getString("status"))
        assertEquals(firstTap, row.getLong("responseTime"))
    }

    @Test
    fun takenAfterNotTakenDoesNotOverwrite() {
        val notTakenAt = scheduled + 10_000
        assertTrue(store.recordNotTaken(doseId, medicationId, medicationName, scheduled, notTakenAt))

        assertTrue(recordTaken(scheduled + 20_000))

        val row = rows().single()
        assertEquals(DoseHistoryUpdate.NOT_TAKEN, row.getString("status"))
        assertEquals(notTakenAt, row.getLong("responseTime"))
    }

    @Test
    fun takenAfterMissedCorrectsTheRecord() {
        val checkedAt = scheduled + DoseHistoryUpdate.MISSED_DELAY_MILLIS
        assertTrue(store.recordMissed(doseId, medicationId, medicationName, scheduled, scheduled, true, checkedAt))
        assertEquals(DoseHistoryUpdate.MISSED, rows().single().getString("status"))
        assertTrue(rows().single().isNull("responseTime"))

        val lateTap = checkedAt + 60_000
        assertTrue(recordTaken(lateTap))

        val row = rows().single()
        assertEquals(DoseHistoryUpdate.TAKEN, row.getString("status"))
        assertEquals(lateTap, row.getLong("responseTime"))
    }

    @Test
    fun differentScheduledTimesAreSeparateRecords() {
        val evening = scheduled + 12 * 60 * 60 * 1000L

        assertTrue(recordTaken(scheduled + 1_000))
        assertTrue(recordTaken(evening + 1_000, id = "$medicationId:$evening", scheduledTime = evening))

        val saved = rows()
        assertEquals(2, saved.size)
        assertEquals(setOf(scheduled, evening), saved.map { it.getLong("scheduledTime") }.toSet())
        assertTrue(saved.all { it.getString("status") == DoseHistoryUpdate.TAKEN })
    }

    @Test
    fun sameDoseWithAnotherIdIsNotSavedTwice() {
        assertTrue(recordTaken(scheduled + 1_000))

        assertTrue(recordTaken(scheduled + 2_000, id = "duplicate-$doseId"))

        val row = rows().single()
        assertEquals(doseId, row.getString("doseId"))
        assertEquals(scheduled + 1_000, row.getLong("responseTime"))
    }

    @Test
    fun conflictingDoseIdIsRejected() {
        assertTrue(recordTaken(scheduled + 1_000))
        val saved = store.loadJson()

        assertFalse(recordTaken(scheduled + 2_000, scheduledTime = scheduled + 60_000))

        assertEquals(saved, store.loadJson())
    }

    @Test
    fun invalidTakenActionsAreRejected() {
        assertFalse(store.recordTaken(" ", medicationId, medicationName, scheduled, scheduled))
        assertFalse(store.recordTaken(doseId, "", medicationName, scheduled, scheduled))
        assertFalse(store.recordTaken(doseId, medicationId, " ", scheduled, scheduled))
        assertFalse(store.recordTaken(doseId, medicationId, medicationName, -1L, scheduled))
        assertFalse(store.recordTaken(doseId, medicationId, medicationName, scheduled, -1L))

        assertTrue(rows().isEmpty())
    }

    @Test
    fun takenRecordsAreStillSavedAfterReopening() {
        val tappedAt = scheduled + 5_000
        assertTrue(recordTaken(tappedAt))

        val reopened = LocalDoseHistoryStore(context.getSharedPreferences(prefName, Context.MODE_PRIVATE))

        val row = rows(reopened.loadJson()).single()
        assertEquals(DoseHistoryUpdate.TAKEN, row.getString("status"))
        assertEquals(tappedAt, row.getLong("responseTime"))
    }

    @Test
    fun simultaneousTakenTapsSaveOneRecord() {
        val tapCount = 8
        val start = CountDownLatch(1)
        val done = CountDownLatch(tapCount)
        val results = Collections.synchronizedList(mutableListOf<Boolean>())

        repeat(tapCount) { index ->
            Thread {
                start.await()
                results += recordTaken(scheduled + 1_000L * (index + 1))
                done.countDown()
            }.start()
        }
        start.countDown()
        assertTrue(done.await(10, TimeUnit.SECONDS))

        assertEquals(List(tapCount) { true }, results.toList())
        val row = rows().single()
        assertEquals(DoseHistoryUpdate.TAKEN, row.getString("status"))
    }

    @Test
    fun repeatedTakenFromNotificationSavesOneRecord() {
        val controllerPrefs = "taken_record_checks_controller_${UUID.randomUUID()}"
        val controller = DoseResponseController(context, controllerPrefs)
        val occurrence = DoseOccurrence("taken-check-${UUID.randomUUID()}", medicationName, scheduled)
        val firstTap = scheduled + 15_000
        try {
            assertTrue(controller.respond(occurrence, taken = true, now = firstTap))
            assertTrue(controller.respond(occurrence, taken = true, now = scheduled + 25_000))
            assertTrue(controller.respond(occurrence, taken = false, now = scheduled + 35_000))

            val record = controller.records().single { it.id == occurrence.id }
            assertEquals("Taken", record.status)
            assertEquals(firstTap, record.responseTime)
            assertEquals(scheduled, record.scheduledTime)
            assertEquals(1, controller.records().count { it.medicationId == occurrence.medicationId })
        } finally {
            controller.setTrackingEnabled(false)
            context.deleteSharedPreferences(controllerPrefs)
        }
    }
}
