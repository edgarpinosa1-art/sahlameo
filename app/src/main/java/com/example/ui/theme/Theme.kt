package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = AiCyan,
    onPrimary = AiCyanOn,
    primaryContainer = AiCyanContainer,
    onPrimaryContainer = AiCyanOnContainer,
    secondary = AmberPlayhead,
    onSecondary = AmberOn,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = PrismIndigo,
    onTertiary = PrismIndigoOn,
    tertiaryContainer = PrismIndigoContainer,
    onTertiaryContainer = PrismIndigoOnContainer,
    error = CoralCut,
    onError = CoralCutOn,
    errorContainer = CoralCutContainer,
    onErrorContainer = CoralCutOnContainer,
    background = StudioObsidian,
    onBackground = IvoryText,
    surface = StudioSlateDark,
    onSurface = IvoryText,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLow = StudioSlateDark,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.6f),
)

private val StudioLightColorScheme = lightColorScheme(
    primary = AiTealLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3F7EC),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = AmberDeepLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0AA),
    onSecondaryContainer = Color(0xFF291700),
    tertiary = Color(0xFF4758C9),
    onTertiary = Color.White,
    background = StudioPaper,
    onBackground = InkText,
    surface = StudioPaperSurface,
    onSurface = InkText,
    surfaceVariant = StudioPaperVariant,
    onSurfaceVariant = MutedInkText,
    outline = Color(0xFFCBD3E3),
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun LumenCutTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content,
    )
}
