package com.example.medclock.support

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSymbol
import com.example.medclock.ui.theme.medClockScreenTransition

/**
 * Stateful Support feature screen rendering User Guide catalog and Technical Support entries.
 *
 * @param modifier Layout modifier.
 * @param onBack Callback returning to Settings menu.
 */
@Composable
fun SupportScreen(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    TechnicalSupportHost(
        supportHome = { openTechnicalSupport ->
            SupportContent(
                openGuide = { OfflineGuidePlayerActivity.open(context, it) },
                modifier = Modifier.fillMaxSize(),
                openTechnicalSupport = openTechnicalSupport,
                onBackToSettings = onBack
            )
        },
        modifier = modifier,
        details = { ConfiguredTechnicalSupportDetails(Modifier.fillMaxWidth()) }
    )
}

/**
 * Render content for Support main menu and bundled User Guide list.
 *
 * @param openGuide Callback opening selected video guide player.
 * @param modifier Layout modifier.
 * @param openTechnicalSupport Callback opening technical support detail screen.
 * @param onBackToSettings Navigation callback back to Settings menu.
 */
@Composable
internal fun SupportContent(
    openGuide: (GuideVideo) -> Boolean,
    modifier: Modifier = Modifier,
    openTechnicalSupport: (() -> Unit)? = null,
    onBackToSettings: (() -> Unit)? = null
) {
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    val back = { showGuide = false; feedback = null }
    BackHandler(enabled = showGuide, onBack = back)

    val scroll = remember(showGuide) { androidx.compose.foundation.ScrollState(0) }
    Column(
        modifier = modifier.fillMaxSize().medClockScreenTransition(if (showGuide) "guide" else "support")
            .verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!showGuide) {
            onBackToSettings?.let { goBack ->
                TextButton(onClick = goBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    MedClockIcon(MedSymbol.Back)
                    Spacer(Modifier.width(8.dp))
                    Text("Back to Settings")
                }
            }
            Text("Support", style = MaterialTheme.typography.headlineSmall)
            SupportEntryCard(
                "User Guide", "Access instructions and app guidance",
                onClick = { showGuide = true; feedback = null }
            )
            openTechnicalSupport?.let { TechnicalSupportEntryCard(onClick = it) }
        } else {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) {
                MedClockIcon(MedSymbol.Back)
                Spacer(Modifier.width(8.dp))
                Text("Back")
            }
            Text("User Guide", style = MaterialTheme.typography.headlineSmall)
            feedback?.let { message ->
                Text(
                    message, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("guideFeedback").semantics {
                        liveRegion = LiveRegionMode.Polite
                    }
                )
            }
            OfflineGuideCatalog.videos.forEach { guide ->
                SupportEntryCard(
                    title = guide.title,
                    subtitle = "${guide.durationLabel} · ${guide.description}",
                    modifier = Modifier.testTag("guide_${guide.id}"),
                    onClick = {
                        feedback = if (runCatching { openGuide(guide) }.getOrDefault(false)) null
                        else "Could not open ${guide.title}. Please try again."
                    }
                )
            }
            Text(
                "All videos are available offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
