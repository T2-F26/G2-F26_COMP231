package com.example.medclock.data

import org.junit.Assert.*
import org.junit.Test

class MedicationSetupTest {
    private val valid = MedicationSetup("Sample", "200", "mg", "tablets", "30",
        listOf(MedicationSetupDose("08:00", "1"), MedicationSetupDose("20:00", "2", "19:55")))

    @Test fun suggestedUnitsDoNotInferFormFromStrength() {
        assertNull(suggestedSupplyUnit("mg")); assertNull(suggestedSupplyUnit("IU"))
        assertEquals("drops", suggestedSupplyUnit("drop")); assertEquals("mL", suggestedSupplyUnit("ml"))
    }
    @Test fun completeSetupAndOptionalFieldsAreAccepted() {
        assertTrue(validateMedicationSetup(valid).isEmpty())
        assertTrue(validateMedicationSetup(valid.copy(supplyQuantity = "", doses = emptyList())).isEmpty())
        assertTrue(validateMedicationSetup(valid.copy(supplyQuantity = "0")).isEmpty())
    }
    @Test fun rejectsMissingUnitsAndInvalidSupply() {
        assertTrue("supplyUnit" in validateMedicationSetup(valid.copy(supplyUnit = "")))
        listOf("-1", "NaN", "Infinity", "abc").forEach { assertTrue("supplyQuantity" in validateMedicationSetup(valid.copy(supplyQuantity = it))) }
    }
    @Test fun rejectsIncompleteInvalidAndDuplicateDoses() {
        listOf("", "0", "-1", "NaN", "Infinity").forEach { assertTrue("dose0" in validateMedicationSetup(valid.copy(doses = listOf(MedicationSetupDose("08:00", it))))) }
        assertTrue("dose0" in validateMedicationSetup(valid.copy(doses = listOf(MedicationSetupDose("25:00", "1")))))
        assertTrue("schedule" in validateMedicationSetup(valid.copy(doses = listOf(MedicationSetupDose("08:00", "1"), MedicationSetupDose("08:00", "2")))))
    }
    @Test fun rejectsInvalidOrDuplicateCustomAlertTimes() {
        assertTrue("dose0" in validateMedicationSetup(valid.copy(doses = listOf(MedicationSetupDose("08:00", "1", "99:00")))))
        assertTrue("reminders" in validateMedicationSetup(valid.copy(doses = listOf(MedicationSetupDose("08:00", "1"), MedicationSetupDose("09:00", "2", "08:00")))))
    }
}
