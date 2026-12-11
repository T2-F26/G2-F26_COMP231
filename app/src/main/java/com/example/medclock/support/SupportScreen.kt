package com.example.medclock.support

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.medclock.R
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSymbol
import com.example.medclock.ui.theme.medClockScreenTransition

@Composable
fun SupportScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val url = stringResource(R.string.medclock_guide_video_url)
    SupportContent(
        guideUrl = url,
        openGuide = { GuideLink.open(url, { hasInternet(context) }, { launchGuide(context, it) }) },
        modifier = modifier
    )
}

// Separating the opening operation lets the UI be tested without launching a browser.
@Composable
internal fun SupportContent(
    guideUrl: String,
    openGuide: () -> GuideLink.Result,
    modifier: Modifier = Modifier
) {
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    val back = { showGuide = false; feedback = null }
    BackHandler(enabled = showGuide, onBack = back)

    Column(
        modifier.fillMaxSize().medClockScreenTransition(if (showGuide) "guide" else "support")
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!showGuide) {
            Text("Support", style = MaterialTheme.typography.headlineSmall)
            OutlinedCard(onClick = { showGuide = true; feedback = null },
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                shape = MaterialTheme.shapes.large) {
                Row(Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(painterResource(R.drawable.ic_support), contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text("User Guide", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f))
                    MedClockIcon(MedSymbol.Chevron)
                }
            }
        } else {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) {
                MedClockIcon(MedSymbol.Back)
                Spacer(Modifier.width(8.dp))
                Text("Back")
            }
            Text("User Guide", style = MaterialTheme.typography.headlineSmall)
            OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val valid = GuideLink.validatedUrl(guideUrl)
                    if (valid != null) {
                        SelectionContainer {
                            Text(valid, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.testTag("guideUrl"))
                        }
                    } else {
                        Text("Guide video not configured.", style = MaterialTheme.typography.bodyLarge)
                    }
                    Button(onClick = {
                        feedback = when (openGuide()) {
                            GuideLink.Result.OPENED -> null
                            GuideLink.Result.NOT_CONFIGURED -> "Guide video is unavailable."
                            GuideLink.Result.OFFLINE -> "No internet connection. Try again when online."
                            GuideLink.Result.CANNOT_OPEN -> "Could not open the guide video. Try again."
                        }
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Watch video")
                    }
                    feedback?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.testTag("guideFeedback").semantics {
                                liveRegion = LiveRegionMode.Polite
                            })
                    }
                }
            }
        }
    }
}

private fun hasInternet(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork ?: return false) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun launchGuide(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
