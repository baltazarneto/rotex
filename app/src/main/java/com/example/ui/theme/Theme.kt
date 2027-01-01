package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = SignalCrimson,
    onPrimary = Color.White,
    primaryContainer = SignalCrimsonSoft,
    onPrimaryContainer = Color(0xFFFFD8DC),
    secondary = RetentionAmber,
    onSecondary = Color(0xFF1F1604),
    secondaryContainer = RetentionAmberSoft,
    onSecondaryContainer = Color(0xFFFFE5B0),
    tertiary = PulseMint,
    onTertiary = Color(0xFF042416),
    tertiaryContainer = PulseMintSoft,
    onTertiaryContainer = Color(0xFFC2F7DF),
    background = StudioObsidian,
    onBackground = InkPrimary,
    surface = StudioSurface,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = ErrorCoral,
    onError = Color(0xFF2B060B),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9DD)
)

private val RoteiroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RoteiroLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = RoteiroTypography,
        shapes = RoteiroShapes,
        content = content
    )
}
