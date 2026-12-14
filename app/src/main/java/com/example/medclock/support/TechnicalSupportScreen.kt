package com.example.medclock.support

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedClockTheme
import com.example.medclock.ui.theme.MedSymbol

/** Test tags for technical support components. */
object TechnicalSupportTags {
    /** Test tag for technical support entry card. */
    const val ENTRY_CARD = "technical_support_entry"

    /** Test tag for technical support screen container. */
    const val SCREEN = "technical_support_screen"

    /** Test tag for technical support back button. */
    const val BACK_BUTTON = "technical_support_back"
}

/**
 * Screen composable displaying Technical Support contact and troubleshooting details.
 *
 * @param onBack Navigation callback.
 * @param modifier Layout modifier.
 * @param details Composables rendering technical support details.
 */
@Composable
fun TechnicalSupportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    details: @Composable () -> Unit = { DefaultTechnicalSupportDetails() }
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .testTag(TechnicalSupportTags.SCREEN),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.heightIn(min = 48.dp).testTag(TechnicalSupportTags.BACK_BUTTON)
        ) {
            Text("Back to Support")
        }
        Text("Technical Support", style = MaterialTheme.typography.headlineMedium)
        details()
    }
}

/**
 * Card entry button opening the Technical Support screen.
 *
 * @param onClick Callback when tapped.
 * @param modifier Layout modifier.
 */
@Composable
fun TechnicalSupportEntryCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SupportEntryCard(
        title = "Technical Support",
        subtitle = "Get help with the app",
        onClick = onClick,
        modifier = modifier.testTag(TechnicalSupportTags.ENTRY_CARD)
    )
}

/** Shared support menu entry card layout. */
@Composable
internal fun SupportEntryCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MedClockIcon(MedSymbol.Chevron)
        }
    }
}

/**
 * Host component switching between main support content and technical support details view.
 *
 * @param supportHome Main support home content slot.
 * @param modifier Layout modifier.
 * @param details Technical support details content slot.
 */
@Composable
fun TechnicalSupportHost(
    supportHome: @Composable (openTechnicalSupport: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    details: @Composable () -> Unit = { DefaultTechnicalSupportDetails() }
) {
    var showTechnicalSupport by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showTechnicalSupport) { showTechnicalSupport = false }

    if (showTechnicalSupport) {
        TechnicalSupportScreen(
            onBack = { showTechnicalSupport = false },
            modifier = modifier,
            details = details
        )
    } else {
        Box(modifier = modifier) {
            supportHome { showTechnicalSupport = true }
        }
    }
}

@Composable
private fun DefaultTechnicalSupportDetails() {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("How to get help", style = MaterialTheme.typography.titleMedium)
            Text("1. Write down what you were doing when the problem happened.")
            Text("2. Note the medication or appointment involved, if any.")
            Text("3. Send these details to the MedClock support team.")
        }
    }
}

@Preview(showBackground = true, name = "Technical Support screen")
@Composable
private fun TechnicalSupportScreenPreview() {
    MedClockTheme {
        Surface {
            TechnicalSupportScreen(onBack = {})
        }
    }
}

@Preview(showBackground = true, name = "Support with Technical Support entry")
@Composable
private fun TechnicalSupportHostPreview() {
    MedClockTheme {
        Surface {
            TechnicalSupportHost(
                supportHome = { openTechnicalSupport ->
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Support", style = MaterialTheme.typography.headlineMedium)
                        TechnicalSupportEntryCard(onClick = openTechnicalSupport)
                    }
                }
            )
        }
    }
}
