package io.github.volt997.healthcenter.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val HealthColors = darkColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = IndigoDeep,
    onPrimaryContainer = Color.White,
    inversePrimary = IndigoDeep,

    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = TealDeep,
    onSecondaryContainer = Color.White,
    tertiary = Coral,
    onTertiary = Color.White,
    tertiaryContainer = Coral,
    onTertiaryContainer = Color.White,

    background = Ink,
    onBackground = Chalk,
    surface = Ink,
    onSurface = Chalk,
    surfaceVariant = InkRaised,
    onSurfaceVariant = ChalkMuted,
    surfaceTint = Indigo,

    surfaceContainerLowest = Ink,
    surfaceContainerLow = InkRaised,
    surfaceContainer = InkRaised,
    surfaceContainerHigh = InkHigh,
    surfaceContainerHighest = InkHigh,
    surfaceDim = Ink,
    surfaceBright = InkHigh,

    inverseSurface = Chalk,
    inverseOnSurface = Ink,

    outline = Hairline,
    outlineVariant = Hairline,
    scrim = Scrim,

    error = Crimson,
    onError = Color.White,
    errorContainer = Crimson,
    onErrorContainer = Color.White,
)

private val HealthShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HealthCenterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HealthColors,
        typography = Typography,
        shapes = HealthShapes,
        content = content,
    )
}
