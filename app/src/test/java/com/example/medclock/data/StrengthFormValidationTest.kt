package com.example.medclock.data

import org.junit.Assert.*
import org.junit.Test

class StrengthFormValidationTest {
    @Test fun solidFormsAcceptStrengthButRejectCountAndLiquidUnits() {
        assertNull(strengthFormError("tablets", "mg"))
        assertNull(strengthFormError("capsules", "mcg"))
        assertNotNull(strengthFormError("tablets", "capsules"))
        assertNotNull(strengthFormError("tablets", "mL"))
    }
    @Test fun liquidConcentrationsAreSeparateFromSupplyUnits() {
        assertNull(strengthFormError("mL", "mg/5 mL"))
        assertNull(strengthFormError("mL", "mcg/mL"))
        assertNull(strengthFormError("drops", "%"))
        assertNotNull(strengthFormError("mL", "tablets"))
        assertNotNull(strengthFormError("mL", "capsules"))
        assertNull(normalizeDosageUnit("mcg/mL"))
        assertEquals("mcg/mL", normalizeStrengthUnit("MCG/ML"))
    }
    @Test fun setupRejectsContradictionsAndAcceptsValidConcentration() {
        val setup = MedicationSetup("Sample", "100", "mg/5 mL", "mL", "30",
            listOf(MedicationSetupDose("08:00", "1")))
        assertTrue(validateMedicationSetup(setup).isEmpty())
        assertTrue("dosageUnit" in validateMedicationSetup(setup.copy(dosageUnit = "capsules")))
        assertTrue("dosageUnit" in validateMedicationSetup(setup.copy(supplyUnit = "tablets")))
        assertEquals("100 mg/5 mL", MedicationInputValidator.formatDosage("100", "mg/5 mL"))
    }
}
