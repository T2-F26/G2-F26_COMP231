package com.example.medclock.schedule

import com.example.medclock.schedule.*
import com.example.medclock.supply.*
import com.example.medclock.data.*
import java.time.*
import org.junit.Test
import org.junit.Assert.assertTrue

class MedicationWeekdayTest {
    @Test fun weekdayCompatibility() {
    val zone = ZoneId.of("UTC")
    val monday = ZonedDateTime.parse("2026-12-07T07:00:00Z")
    val days = setOf(1,3,5)
    val time = LocalTime.of(8,0)
    val now = monday.toInstant().toEpochMilli()
    val m = SavedMedication("m","Sample","200 mg", 6.0, stockUpdatedAtMillis = now,
        doseTimes = listOf("08:00"), doseQuantities = mapOf("08:00" to 1.0), weekdays = days)
    var n=0
    fun verify(ok:Boolean) { assertTrue("check ${n+1} failed", ok); n++ }
    verify(nextScheduledAlarm(monday,time,days)?.toLocalDate() == monday.toLocalDate())
    verify(nextScheduledAlarm(monday.plusHours(2),time,days)?.toLocalDate() == monday.plusDays(2).toLocalDate())
    verify(nextScheduledAlarm(monday.plusDays(4).plusHours(2),time,days)?.toLocalDate() == monday.plusDays(7).toLocalDate())
    verify(nextScheduledTime(monday.toLocalDateTime(),time,emptySet()) == null)
    verify(selectedDateCount(monday.toLocalDate(),monday.plusDays(14).toLocalDate(),days)==6L)
    verify(projectMedicationSupply(m,monday.plusDays(1).plusHours(2).toInstant().toEpochMilli(),zone)==5.0)
    verify(projectMedicationSupply(m,monday.plusDays(2).plusHours(2).toInstant().toEpochMilli(),zone)==4.0)
    verify(medicationRefillEstimate(m,6.0,now,zone).remainingDays==14)
    verify(medicationRefillEstimate(m,3.0,now,zone).remainingDays==7)
    verify(medicationRefillEstimate(m,2.0,now,zone).remainingDays==4)
    verify(medicationRefillEstimate(m,0.0,now,zone).remainingDays==0)
    verify(medicationRefillEstimate(m.copy(weekdays=EVERY_WEEKDAY),6.0,now,zone).remainingDays==6)
    verify(nextSupplyCheck(m,monday.plusHours(2).toInstant().toEpochMilli(),zone)==monday.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
    verify(projectMedicationSupply(m.copy(projectionStock=4.0,projectionUpdatedAtMillis=monday.plusDays(1).toInstant().toEpochMilli()),monday.plusDays(2).plusHours(2).toInstant().toEpochMilli(),zone)==3.0)
    verify(SavedMedication("x","Sample","1 mg").weekdays==EVERY_WEEKDAY)
    verify("weekdays" in validateMedicationSetup(MedicationSetup("Sample","200","mg","tablets",weekdays=emptySet())))
    verify(projectRemainingSupply(0.3,now,listOf("08:00"),mapOf("08:00" to 0.1),monday.plusHours(2).toInstant().toEpochMilli(),zone,days)==0.2)
    verify(medicationRefillEstimate(m.copy(weekdays=setOf(1)),1.0,now,zone).remainingDays==7)
    }
}

