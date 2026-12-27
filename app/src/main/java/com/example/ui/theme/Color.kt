package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val ZorexBackground = Color(0xFFF5F3FF)
val ZorexSurface = Color(0xFFFFFFFF)
val ZorexLavenderBanner = Color(0xFFEFEBFD)
val ZorexLavenderBorder = Color(0xFFE3DCFA)

val RoyalViolet = Color(0xFF6D38F3)
val RoyalVioletLight = Color(0xFF7C4DFF)
val RoyalVioletDark = Color(0xFF5B21B6)

val CoralOrange = Color(0xFFFF7847)
val CoralOrangeLight = Color(0xFFFF8A5B)
val CoralOrangeDark = Color(0xFFF96332)
val CoralSoftBg = Color(0xFFFFF0EA)

val EmeraldGreen = Color(0xFF10B981)
val EmeraldSoftBg = Color(0xFFE6FAF3)

val AmberWarning = Color(0xFFF59E0B)
val AmberSoftBg = Color(0xFFFEF3C7)

val TextPrimary = Color(0xFF1B1535)
val TextSecondary = Color(0xFF6B6584)
val TextMuted = Color(0xFF9B96B0)
val DividerLight = Color(0xFFECE8F8)

val RoyalVioletGradient = Brush.linearGradient(
    colors = listOf(RoyalVioletLight, RoyalVioletDark)
)

val CoralOrangeGradient = Brush.linearGradient(
    colors = listOf(CoralOrangeLight, CoralOrangeDark)
)
