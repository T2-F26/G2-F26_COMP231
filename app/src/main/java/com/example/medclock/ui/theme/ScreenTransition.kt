package com.example.medclock.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

// Animate the incoming screen only. Outgoing controls are not kept in the
// composition, so navigation and Save/Cancel callbacks retain their behaviour.
@Composable
internal fun Modifier.medClockScreenTransition(screenKey: String): Modifier {
    val progress = remember(screenKey) { Animatable(0f) }
    val travel = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        alpha = 0.65f + 0.35f * progress.value
        translationY = (1f - progress.value) * travel
    }
}
