package com.example.medclock.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = MedTeal, onPrimary = Color.White,
    primaryContainer = MedTealLight, onPrimaryContainer = Color(0xFF003C34),
    secondary = MedSlate, onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE9EC), onSecondaryContainer = MedInk,
    tertiary = Color(0xFF365C89), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5E7FF), onTertiaryContainer = Color(0xFF163451),
    background = MedBackground, onBackground = MedInk,
    surface = MedWhite, onSurface = MedInk,
    surfaceVariant = Color(0xFFE3EEED), onSurfaceVariant = MedSlate,
    outline = Color(0xFF647D7B), outlineVariant = MedOutline,
    surfaceContainer = Color(0xFFEAF2F1), surfaceContainerLow = Color(0xFFF8FBFB),
    surfaceContainerHigh = Color(0xFFE1ECEB),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF89D9C7), onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005046), onPrimaryContainer = Color(0xFFBCEFE2),
    secondary = Color(0xFFB7CBD3), onSecondary = Color(0xFF233B45),
    secondaryContainer = Color(0xFF344E58), onSecondaryContainer = Color(0xFFDCE9EC),
    tertiary = Color(0xFFABC9F4), onTertiary = Color(0xFF143251),
    tertiaryContainer = Color(0xFF274668), onTertiaryContainer = Color(0xFFD5E7FF),
    background = MedDarkBackground, onBackground = Color(0xFFE1EFF0),
    surface = MedDarkSurface, onSurface = Color(0xFFE1EFF0),
    surfaceVariant = Color(0xFF354C4D), onSurfaceVariant = Color(0xFFB9CECD),
    outline = Color(0xFF92AAA8), outlineVariant = Color(0xFF465D5D),
    surfaceContainer = Color(0xFF203A40), surfaceContainerLow = MedNavy,
    surfaceContainerHigh = Color(0xFF29444A),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6)
)

private val MedClockShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MedClockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(colorScheme = colors, typography = Typography, shapes = MedClockShapes, content = content)
}
