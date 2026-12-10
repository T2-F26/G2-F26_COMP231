package com.example.medclock.reminders

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medclock.data.MedClockDemoMedicationStore
import com.example.medclock.data.MedicationReminderStatusStore
import com.example.medclock.history.DoseOccurrence
import com.example.medclock.history.DoseResponseController
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class TakenNotificationActionTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun takenButtonSavesOneDatedResponseAndDismissesTheNotification() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val medications = MedClockDemoMedicationStore(context)
        val medication = medications.addMedication("Taken action test ${UUID.randomUUID()}", "1 tablet")
        val doseAt = ZonedDateTime.now().minusMinutes(1).withSecond(0).withNano(0)
        val clock = doseAt.format(DateTimeFormatter.ofPattern("HH:mm"))
        val occurrence = DoseOccurrence(medication.id, medication.name, doseAt.toInstant().toEpochMilli())
        val notifications = requireNotNull(context.getSystemService(NotificationManager::class.java))
        val controller = DoseResponseController(context)
        try {
            assertTrue(medications.updateSchedule(medication.id, listOf(clock)))
            val alarm = Intent(context, MedicationReminderReceiver::class.java)
                .setAction("com.example.medclock.DOSE_REMINDER")
                .putExtra("medication_id", medication.id)
                .putExtra("dose_time", clock)
                .putExtra("reminder_time", clock)
                .putExtra("scheduled_dose_millis", occurrence.scheduledTime)
            instrumentation.runOnMainSync { MedicationReminderReceiver().onReceive(context, alarm) }
            await { notifications.activeNotifications.any { it.tag == occurrence.id } }
            val notification = notifications.activeNotifications.single { it.tag == occurrence.id }.notification
            val taken = notification.actions.single { it.title.toString() == "Taken" }
            sendAndWait(taken.actionIntent)
            await { controller.records().any { it.id == occurrence.id } }
            sendAndWait(taken.actionIntent)
            val record = controller.records().single { it.id == occurrence.id }
            assertEquals("Taken", record.status)
            assertEquals(occurrence.scheduledTime, record.scheduledTime)
            assertNotNull(record.responseTime)
            await { notifications.activeNotifications.none { it.tag == occurrence.id } }
        } finally {
            notifications.cancel(occurrence.id, 1)
            medications.getMedications().firstOrNull { it.id == medication.id }?.let {
                MedicationReminderScheduler(context).cancelMedication(it)
            }
            medications.deleteMedication(medication.id)
            MedicationReminderStatusStore(context).deleteReminderStatus(medication.id)
            // Remove only this unique fixture; preserve every unrelated saved record.
            val prefs = context.getSharedPreferences("medclock_dose_history", Context.MODE_PRIVATE)
            synchronized(prefs) {
                val editor = prefs.edit().remove("pending:${occurrence.id}")
                    .remove("lastDelivery:${medication.id}:$clock")
                runCatching { JSONArray(prefs.getString("doseHistory", "[]") ?: "[]") }.getOrNull()?.let { old ->
                    val retained = JSONArray()
                    for (i in 0 until old.length()) {
                        val row = old.optJSONObject(i)
                        if (row?.optString("medicationId") != medication.id) retained.put(old.get(i))
                    }
                    editor.putString("doseHistory", retained.toString())
                }
                editor.commit()
            }
        }
    }

    private fun await(condition: () -> Boolean) {
        val limit = SystemClock.uptimeMillis() + 5000L
        while (!condition() && SystemClock.uptimeMillis() < limit) SystemClock.sleep(50)
        assertTrue("Expected notification/action result was not observed", condition())
    }

    private fun sendAndWait(action: PendingIntent) {
        val finished = CountDownLatch(1)
        action.send(context, 0, null, PendingIntent.OnFinished { _, _, _, _, _ -> finished.countDown() }, null)
        assertTrue("Notification action did not complete", finished.await(5, TimeUnit.SECONDS))
    }
}
