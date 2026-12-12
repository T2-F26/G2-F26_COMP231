package com.example.medclock.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun medStyle(size: Int, height: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.Default, fontSize = size.sp, lineHeight = height.sp,
    fontWeight = weight, letterSpacing = 0.sp
)

val Typography = Typography(
    headlineLarge = medStyle(32, 40, FontWeight.Bold),
    headlineMedium = medStyle(28, 36, FontWeight.Bold),
    headlineSmall = medStyle(24, 32, FontWeight.SemiBold),
    titleLarge = medStyle(22, 28, FontWeight.SemiBold),
    titleMedium = medStyle(20, 28, FontWeight.SemiBold),
    titleSmall = medStyle(16, 22, FontWeight.SemiBold),
    bodyLarge = medStyle(18, 27), bodyMedium = medStyle(18, 26),
    bodySmall = medStyle(16, 23), labelLarge = medStyle(18, 25, FontWeight.SemiBold),
    labelMedium = medStyle(16, 23, FontWeight.Medium), labelSmall = medStyle(16, 23, FontWeight.Medium)
)
