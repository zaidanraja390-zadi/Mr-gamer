package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BlazeDarkColorScheme = darkColorScheme(
    primary = BlazeOrange,
    onPrimary = ObsidianVoid,
    primaryContainer = Color(0xFF421D00),
    onPrimaryContainer = BlazeAmber,
    secondary = ElectricCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = Color(0xFF003540),
    onSecondaryContainer = ElectricCyan,
    tertiary = VictoryGold,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = TacticalSlate,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedBunker,
    onSurfaceVariant = TextSecondary,
    outline = SteelBorder,
    error = CrimsonDanger,
    onError = TextPrimary,
)

private val BlazeShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun BlazeZoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlazeDarkColorScheme,
        typography = BlazeTypography,
        shapes = BlazeShapes,
        content = content,
    )
}
