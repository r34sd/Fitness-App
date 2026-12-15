package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ViceMagenta,
    onPrimary = Color.White,
    primaryContainer = ViceMagentaContainer,
    onPrimaryContainer = ViceOnMagentaContainer,
    secondary = ViceCyan,
    onSecondary = ViceOnCyan,
    secondaryContainer = ViceCyanContainer,
    onSecondaryContainer = ViceOnCyanContainer,
    tertiary = ViceSunsetGold,
    onTertiary = ViceOnSunsetGold,
    tertiaryContainer = ViceSunsetContainer,
    onTertiaryContainer = ViceOnSunsetContainer,
    background = ViceNightCanvas,
    onBackground = ViceNightOnSurface,
    surface = ViceNightSurface,
    onSurface = ViceNightOnSurface,
    surfaceVariant = ViceNightSurfaceVariant,
    onSurfaceVariant = ViceNightOnSurfaceVariant,
    surfaceContainerLowest = ViceNightCanvas,
    surfaceContainerLow = ViceNightSurface,
    surfaceContainer = ViceNightSurfaceVariant,
    surfaceContainerHigh = ViceNightSurfaceHighest,
    surfaceContainerHighest = ViceNightSurfaceHighest,
    outline = ViceNightOutline,
    outlineVariant = ViceNightOutlineVariant,
    error = ErrorRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = ViceDayPink,
    onPrimary = Color.White,
    primaryContainer = ViceDayPinkContainer,
    onPrimaryContainer = ViceDayOnPinkContainer,
    secondary = ViceDayTeal,
    onSecondary = Color.White,
    secondaryContainer = ViceDayTealContainer,
    onSecondaryContainer = ViceDayOnTealContainer,
    tertiary = ViceDayOrange,
    onTertiary = Color.White,
    tertiaryContainer = ViceDayOrangeContainer,
    onTertiaryContainer = ViceDayOnOrangeContainer,
    background = ViceDayCanvas,
    onBackground = ViceDayOnSurface,
    surface = ViceDaySurface,
    onSurface = ViceDayOnSurface,
    surfaceVariant = ViceDaySurfaceVariant,
    onSurfaceVariant = ViceDayOnSurfaceVariant,
    surfaceContainerLowest = ViceDaySurface,
    surfaceContainerLow = ViceDaySurface,
    surfaceContainer = ViceDaySurfaceVariant,
    surfaceContainerHigh = ViceDaySurfaceHighest,
    surfaceContainerHighest = ViceDaySurfaceHighest,
    outline = ViceDayOutline,
    outlineVariant = ViceDayOutlineVariant,
    error = ErrorRedLight,
    onError = Color.White
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Immutable
data class PulseFitMetricColors(
    val steps: Color,
    val calories: Color,
    val activeMinutes: Color,
    val hydration: Color,
    val streakAmber: Color,
    val trackBackground: Color
)

private val DarkMetricColors = PulseFitMetricColors(
    steps = ViceCyan,
    calories = ViceMagenta,
    activeMinutes = ViceSunsetGold,
    hydration = Color(0xFF38BDF8),
    streakAmber = ViceSunsetGold,
    trackBackground = Color(0xFF2B1E44)
)

private val LightMetricColors = PulseFitMetricColors(
    steps = ViceDayTeal,
    calories = ViceDayPink,
    activeMinutes = ViceDayOrange,
    hydration = Color(0xFF0284C7),
    streakAmber = ViceDayOrange,
    trackBackground = Color(0xFFE7DCEB)
)

val LocalMetricColors = staticCompositionLocalOf { DarkMetricColors }

@Composable
fun PulseFitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val metricColors = if (darkTheme) DarkMetricColors else LightMetricColors

    CompositionLocalProvider(LocalMetricColors provides metricColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
