package com.example.medclock.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class DoseQuantityLabelTest {
    @Test fun labelsMatchSupportedStockUnits() {
        mapOf(
            "tablets" to "Number of tablets", "capsules" to "Number of capsules",
            "drops" to "Number of drops", "mL" to "Amount (mL)",
            "mg" to "Amount (mg)", "mcg" to "Amount (mcg)",
            "g" to "Amount (g)", "IU" to "Amount (IU)",
            "" to "Select medication form first"
        ).forEach { (unit, label) -> assertEquals(label, doseQuantityLabel(unit)) }
    }
}
