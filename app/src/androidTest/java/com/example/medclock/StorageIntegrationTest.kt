package com.example.medclock

import android.content.Context
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.diagnostics.LocalAppointmentScheduleStore
import com.example.medclock.diagnostics.LocalMedicationSupplyScheduleSource
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class StorageIntegrationTest {
    private lateinit var preferences: SharedPreferences

    @Before
    fun createTestStorage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        preferences = context.getSharedPreferences("storage-integration-${UUID.randomUUID()}", Context.MODE_PRIVATE)
    }

    @After
    fun clearTestStorage() {
        preferences.edit().clear().commit()
    }

    @Test
    fun readsSavedSupplyAndSchedule() {
        assertTrue(preferences.edit().putString("medications",
            """[{"id":"m1","name":"Sample","supplyQuantity":12,"supplyUnit":"tablets","dosage":"1","doseTimes":["08:00"]}]""").commit())
        val saved = LocalMedicationSupplyScheduleSource(preferences).load("m1")
        assertNotNull(saved)
        assertEquals(12.0, saved!!.supplyQuantity, 0.0)
        assertEquals(listOf("08:00"), saved.doseTimes)
        assertNull(LocalMedicationSupplyScheduleSource(preferences).load("missing"))
    }

    @Test
    fun savesSelectedAppointmentWithoutChangingOtherFields() {
        assertTrue(preferences.edit().putString("appointments",
            """[{"id":"a1","date":"2026-12-06","time":"09:00","notes":"Keep"},{"id":"a2","date":"2026-12-07","time":"10:00"}]""").commit())
        assertTrue(LocalAppointmentScheduleStore(preferences).save("a1", "2026-12-08", "11:30"))
        val saved = JSONArray(preferences.getString("appointments", "[]"))
        assertEquals("2026-12-08", saved.getJSONObject(0).getString("date"))
        assertEquals("11:30", saved.getJSONObject(0).getString("time"))
        assertEquals("Keep", saved.getJSONObject(0).getString("notes"))
        assertEquals("10:00", saved.getJSONObject(1).getString("time"))
    }

    @Test
    fun invalidChangesLeaveSavedJsonUnchanged() {
        val original = """[{"id":"a1","date":"2026-12-06","time":"09:00"}]"""
        assertTrue(preferences.edit().putString("appointments", original).commit())
        val store = LocalAppointmentScheduleStore(preferences)
        assertFalse(store.save("a1", "2026-02-30", "11:30"))
        assertFalse(store.save("missing", "2026-12-08", "11:30"))
        assertEquals(original, preferences.getString("appointments", "[]"))
    }
}
