package com.example.medclock.data

import org.junit.Assert.*
import org.junit.Test

class MedicationFormTest {
    @Test fun allExistingUnitsHaveOneFormOption() {
        assertEquals(DOSAGE_UNITS.toSet(), MEDICATION_FORMS.map { it.unit }.toSet())
        assertEquals(DOSAGE_UNITS.size, MEDICATION_FORMS.size)
    }
    @Test fun countAndVolumeFormsUseTheirExistingStorageUnits() {
        assertEquals("Tablet", medicationFormLabel("tablet"))
        assertEquals("Capsule", medicationFormLabel("capsules"))
        assertEquals("Liquid (mL)", medicationFormLabel("ml"))
        assertEquals("How many drops do you have?", medicationFormForUnit("drop")?.supplyQuestion)
        assertNull(medicationFormForUnit(""))
    }
    @Test fun changingStockUnitRequiresConfirmationWhenQuantitiesExist() {
        assertTrue(requiresQuantityReset("tablets", "mL", "30", emptyList()))
        assertTrue(requiresQuantityReset("tablets", "capsules", "", listOf("1")))
        assertFalse(requiresQuantityReset("tablet", "tablets", "30", listOf("1")))
        assertFalse(requiresQuantityReset("tablets", "mL", "", listOf("")))
    }
}
