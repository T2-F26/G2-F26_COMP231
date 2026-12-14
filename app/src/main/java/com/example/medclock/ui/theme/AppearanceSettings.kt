package com.example.medclock.ui.theme

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val textSizes = listOf(90, 100, 115, 130)
private val displaySizes = listOf(90, 100, 110, 120)

/**
 * Persistence manager for user display scale and font scaling preferences.
 *
 * @param context Application context.
 */
internal class AppearancePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "medclock_appearance", Context.MODE_PRIVATE
    )

    /** Current text font size scale percentage (90%, 100%, 115%, 130%). */
    var textSize by mutableIntStateOf(readSize("text_size", textSizes))
        private set

    /** Current display density scale percentage (90%, 100%, 110%, 120%). */
    var displaySize by mutableIntStateOf(readSize("display_size", displaySizes))
        private set

    private fun readSize(key: String, choices: List<Int>): Int =
        prefs.getInt(key, 100).takeIf { it in choices } ?: 100

    /** Updates text size scale percentage. */
    fun setText(value: Int) {
        if (value !in textSizes) return
        textSize = value
        prefs.edit().putInt("text_size", value).apply()
    }

    /** Updates display density scale percentage. */
    fun setDisplay(value: Int) {
        if (value !in displaySizes) return
        displaySize = value
        prefs.edit().putInt("display_size", value).apply()
    }

    /** Resets text and display scale preferences to 100% default. */
    fun reset() {
        textSize = 100
        displaySize = 100
        prefs.edit().putInt("text_size", 100).putInt("display_size", 100).apply()
    }
}

/**
 * Applies custom density and font scaling overrides to composable content.
 *
 * @param settings [AppearancePreferences] state.
 * @param content Wrapped composable content.
 */
@Composable
internal fun AppearanceScale(
    settings: AppearancePreferences,
    content: @Composable () -> Unit
) {
    val systemDensity = LocalDensity.current
    val display = settings.displaySize
    val text = settings.textSize
    val scaledDensity = remember(systemDensity.density, systemDensity.fontScale, display, text) {
        Density(
            density = systemDensity.density * display / 100f,
            fontScale = systemDensity.fontScale * text / 100f
        )
    }
    CompositionLocalProvider(LocalDensity provides scaledDensity, content = content)
}

/**
 * Dialog configuration component for adjusting text size and display scale preferences.
 *
 * @param settings [AppearancePreferences] state.
 * @param onClose Dismiss callback.
 */
@Composable
internal fun AppearanceSettingsDialog(settings: AppearancePreferences, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 480.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Display & text", style = MaterialTheme.typography.headlineSmall)
                SizeControl("Text size", settings.textSize, textSizes, settings::setText)
                HorizontalDivider()
                SizeControl("Display size", settings.displaySize, displaySizes, settings::setDisplay)
                OutlinedButton(
                    onClick = settings::reset,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) { Text("Reset to default") }
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun SizeControl(label: String, value: Int, choices: List<Int>, onChange: (Int) -> Unit) {
    val index = choices.indexOf(value).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedIconButton(
                onClick = { onChange(choices[index - 1]) },
                enabled = index > 0,
                modifier = Modifier.size(56.dp).semantics { contentDescription = "Decrease $label" }
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics { })
            }
            Text(
                "$value%", modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedIconButton(
                onClick = { onChange(choices[index + 1]) },
                enabled = index < choices.lastIndex,
                modifier = Modifier.size(56.dp).semantics { contentDescription = "Increase $label" }
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }
}
