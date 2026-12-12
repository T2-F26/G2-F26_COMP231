package com.example.medclock.support

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
    // Keep the list at its top when navigating between the two pages.
    val scroll = remember(showGuide) { androidx.compose.foundation.ScrollState(0) }
    Column(
        modifier.fillMaxSize().medClockScreenTransition(if (showGuide) "guide" else "support")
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
            SupportEntryCard("User Guide", "Access instructions and app guidance",
                onClick = { showGuide = true; feedback = null })
            openTechnicalSupport?.let { TechnicalSupportEntryCard(onClick = it) }
        } else {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) {
                MedClockIcon(MedSymbol.Back)
                Spacer(Modifier.width(8.dp))
                Text("Back")
            }
            Text("User Guide", style = MaterialTheme.typography.headlineSmall)
            feedback?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("guideFeedback").semantics {
                        liveRegion = LiveRegionMode.Polite
                    })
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
            Text("All videos are available offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
