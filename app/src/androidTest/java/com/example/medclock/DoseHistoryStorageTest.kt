package com.example.medclock

import android.content.Context
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.iteration2.LocalDoseHistoryStore
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class DoseHistoryStorageTest {
    private lateinit var preferences: SharedPreferences
    private lateinit var store: LocalDoseHistoryStore

    @Before
    fun createStorage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        preferences = context.getSharedPreferences("dose-history-check-${UUID.randomUUID()}", Context.MODE_PRIVATE)
        store = LocalDoseHistoryStore(preferences)
    }

    @After
    fun clearStorage() { preferences.edit().clear().commit() }

    @Test
    fun repeatedNotTakenSurvivesAReopenedStore() {
        assertTrue(store.recordNotTaken("dose-1", "m1", "Sample", 1000, 2000))
        assertTrue(store.recordNotTaken("dose-1", "m1", "Sample", 1000, 3000))
        val saved = JSONArray(LocalDoseHistoryStore(preferences).loadJson())
        assertEquals(1, saved.length())
        assertEquals("Not Taken", saved.getJSONObject(0).getString("status"))
        assertEquals(2000L, saved.getJSONObject(0).getLong("responseTime"))
    }

    @Test
    fun concurrentTakenActionsCreateOneRecord() {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(4)
        try {
            val futures = (0 until 20).map { index ->
                pool.submit(Callable {
                    start.await(10, TimeUnit.SECONDS)
                    LocalDoseHistoryStore(preferences).recordTaken("dose-1", "m1", "Sample", 1000, 2000L + index)
                })
            }
            start.countDown()
            futures.forEach { assertTrue(it.get(10, TimeUnit.SECONDS)) }
            assertEquals(1, JSONArray(store.loadJson()).length())
        } finally { pool.shutdownNow() }
    }

    @Test
    fun responseWinsARaceWithAutomaticMissed() {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val timeout = pool.submit(Callable {
                start.await(10, TimeUnit.SECONDS)
                store.recordMissed("dose-1", "m1", "Sample", 1000, 1000, true, 301000)
            })
            val response = pool.submit(Callable {
                start.await(10, TimeUnit.SECONDS)
                store.recordNotTaken("dose-1", "m1", "Sample", 1000, 300999)
            })
            start.countDown()
            assertTrue(timeout.get(10, TimeUnit.SECONDS))
            assertTrue(response.get(10, TimeUnit.SECONDS))
            val saved = JSONArray(store.loadJson())
            assertEquals(1, saved.length())
            assertEquals("Not Taken", saved.getJSONObject(0).getString("status"))
            assertEquals(300999L, saved.getJSONObject(0).getLong("responseTime"))
        } finally { pool.shutdownNow() }
    }

    @Test
    fun missedDeadlineAndDisabledTrackingPreserveHistory() {
        assertFalse(store.recordMissed("dose-1", "m1", "Sample", 1000, 1000, true, 300999))
        assertTrue(store.recordMissed("dose-1", "m1", "Sample", 1000, 1000, true, 301000))
        val original = store.loadJson()
        assertFalse(store.recordMissed("dose-2", "m1", "Sample", 2000, 2000, false, 302000))
        assertEquals(original, store.loadJson())
        assertTrue(JSONArray(original).getJSONObject(0).isNull("responseTime"))
    }

    @Test
    fun corruptHistoryIsNotOverwritten() {
        assertTrue(preferences.edit().putString("doseHistory", "broken").commit())
        assertFalse(store.recordNotTaken("dose-1", "m1", "Sample", 1000, 2000))
        assertEquals("broken", preferences.getString("doseHistory", ""))
    }
}
