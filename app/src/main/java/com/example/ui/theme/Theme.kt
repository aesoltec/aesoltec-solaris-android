package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SolarAmber,
    onPrimary = Color.White,
    primaryContainer = SolarAmberContainerLight,
    onPrimaryContainer = SolarAmberOnContainerLight,
    secondary = SolarNavy,
    onSecondary = Color.White,
    secondaryContainer = SolarNavyContainerLight,
    onSecondaryContainer = SolarNavyOnContainerLight,
    tertiary = SolarEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SolarEmeraldContainerLight,
    onTertiaryContainer = SolarEmeraldOnContainerLight,
    background = SunlitBackground,
    onBackground = InkDark,
    surface = SunlitSurface,
    onSurface = InkDark,
    surfaceVariant = SunlitSurfaceVariant,
    onSurfaceVariant = InkMutedLight,
    outline = SunlitOutline,
    outlineVariant = SunlitOutlineVariant,
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorRedContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = SolarAmberBright,
    onPrimary = Color(0xFF281200),
    primaryContainer = SolarAmberContainerDark,
    onPrimaryContainer = SolarAmberOnContainerDark,
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = SolarNavyContainerDark,
    onSecondaryContainer = SolarNavyOnContainerDark,
    tertiary = SolarEmeraldBright,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = SolarEmeraldContainerDark,
    onTertiaryContainer = SolarEmeraldOnContainerDark,
    background = SlateBackground,
    onBackground = InkLight,
    surface = SlateSurface,
    onSurface = InkLight,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = InkMutedDark,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = ErrorRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = ErrorRedContainerDark,
    onErrorContainer = Color(0xFFFEE2E2)
)

val HelioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HelioPlanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = HelioTypography,
        shapes = HelioShapes,
        content = content
    )
}
