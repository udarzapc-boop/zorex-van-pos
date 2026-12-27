package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZorexLightColorScheme = lightColorScheme(
    primary = RoyalViolet,
    onPrimary = Color.White,
    primaryContainer = ZorexLavenderBanner,
    onPrimaryContainer = RoyalVioletDark,
    secondary = CoralOrange,
    onSecondary = Color.White,
    secondaryContainer = CoralSoftBg,
    onSecondaryContainer = CoralOrangeDark,
    tertiary = EmeraldGreen,
    onTertiary = Color.White,
    background = ZorexBackground,
    onBackground = TextPrimary,
    surface = ZorexSurface,
    onSurface = TextPrimary,
    surfaceVariant = ZorexLavenderBanner,
    onSurfaceVariant = TextSecondary,
    outline = ZorexLavenderBorder,
    error = CoralOrangeDark,
    onError = Color.White
)

val ZorexShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZorexVanPosTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ZorexLightColorScheme,
        typography = ZorexTypography,
        shapes = ZorexShapes,
        content = content
    )
}
