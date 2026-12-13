package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FunDramaDarkColorScheme = darkColorScheme(
    primary = CrimsonRed,
    onPrimary = TextPrimary,
    primaryContainer = CrimsonDark,
    onPrimaryContainer = TextPrimary,
    secondary = ImperialGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = ChampagneGold,
    tertiary = ChampagneGold,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = SurfaceObsidian,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceCardBorder,
    error = CoralError,
    onError = TextPrimary
)

val FunDramaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FunDramaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FunDramaDarkColorScheme,
        typography = FunDramaTypography,
        shapes = FunDramaShapes,
        content = content
    )
}
