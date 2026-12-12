package com.example.medclock.screens

import com.example.medclock.data.medicationFormForUnit

/** Use the saved stock unit, not the medication strength or a guessed dose. */
internal fun doseQuantityLabel(stockUnit: String): String = when (medicationFormForUnit(stockUnit)?.unit) {
    "tablets" -> "Number of tablets"
    "capsules" -> "Number of capsules"
    "drops" -> "Number of drops"
    "mL" -> "Amount (mL)"
    "g" -> "Amount (g)"
    "mg" -> "Amount (mg)"
    "mcg" -> "Amount (mcg)"
    "IU" -> "Amount (IU)"
    else -> if (stockUnit.isBlank()) "Select medication form first" else "Amount ($stockUnit)"
}
