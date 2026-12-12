package com.example.medclock.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medclock.ui.theme.MedClockTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationFormUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectingFormSetsSupplyPromptWithoutASecondUnitSelector() {
        compose.setContent { MedClockTheme { MedicationSetupScreen(onSave = { true }, onCancel = {}) } }
        compose.onNodeWithTag("setupSupplyQuantity").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("setupMedicationForm-open").performScrollTo().performClick()
        compose.onNodeWithTag("setupMedicationForm-option-tablets").performClick()
        compose.onNodeWithText("How many tablets do you have?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("setupSupplyQuantity").assertIsEnabled()
        compose.onNodeWithTag("setupSupplyUnit").assertDoesNotExist()
    }

    @Test fun editScreenDisplaysSavedFormWithoutChangingStockUnit() {
        compose.setContent { MedClockTheme {
            EditMedicationDetailsScreen("Sample", "500", "mg", { _, _, _ -> }, {}, currentSupplyUnit = "tablets")
        } }
        compose.onNodeWithTag("savedMedicationForm").performScrollTo().assertTextContains("Tablet")
        compose.onNodeWithTag("saveEditMedication").assertIsNotEnabled()
    }
    @Test fun liquidFormOnlyOffersConcentrationUnits() {
        compose.setContent { MedClockTheme { MedicationSetupScreen({ true }, {}) } }
        compose.onNodeWithTag("setupMedicationForm-open").performScrollTo().performClick()
        compose.onNodeWithTag("setupMedicationForm-option-mL").performClick()
        compose.onNodeWithTag("dosageUnitInput-open").performScrollTo().performClick()
        compose.onNodeWithTag("dosageUnitInput-option-mcg/mL").assertExists()
        compose.onNodeWithTag("dosageUnitInput-option-tablets").assertDoesNotExist()
        compose.onNodeWithTag("dosageUnitInput-option-capsules").assertDoesNotExist()
        compose.onNodeWithTag("dosageUnitInput-option-mcg/mL").performClick()
        compose.onNodeWithTag("dosageUnitInput").assertTextContains("mcg/mL")
    }
}
