package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FeltStackDarkColorScheme = darkColorScheme(
    primary = ClubGold,
    onPrimary = ClubGoldOnPrimary,
    primaryContainer = ClubFeltHighlight,
    onPrimaryContainer = ClubGoldBright,
    secondary = ClubEmerald,
    onSecondary = ClubBackgroundDeep,
    secondaryContainer = ClubEmeraldDark,
    onSecondaryContainer = ClubIvory,
    tertiary = ClubAmber,
    onTertiary = ClubBackgroundDeep,
    tertiaryContainer = ClubAmberDark,
    onTertiaryContainer = ClubIvory,
    error = ClubCrimson,
    onError = ClubIvory,
    errorContainer = ClubCrimsonDark,
    onErrorContainer = ClubIvory,
    background = ClubBackgroundDeep,
    onBackground = ClubIvory,
    surface = ClubSurface,
    onSurface = ClubIvory,
    surfaceVariant = ClubSurfaceVariant,
    onSurfaceVariant = ClubIvoryMuted,
    surfaceContainerLow = ClubFeltDark,
    surfaceContainer = ClubSurface,
    surfaceContainerHigh = ClubSurfaceVariant,
    surfaceContainerHighest = ClubSurfaceElevated,
    outline = ClubOutline,
    outlineVariant = ClubOutlineSubtle
)

val FeltStackShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FeltStackTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FeltStackDarkColorScheme,
        typography = Typography,
        shapes = FeltStackShapes,
        content = content
    )
}
