package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.StudioThemeMode

private val CyberDarkScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = Color.White,
    primaryContainer = NeonVioletSoft,
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = ElectricCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = ElectricCyanSoft,
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = SapphireBlue,
    onTertiary = Color.White,
    tertiaryContainer = SapphireBlueSoft,
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianBase,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianBase,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianElevated,
    surfaceContainerHighest = Color(0xFF1E2945),
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSoft,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorSoft,
    onErrorContainer = Color(0xFFFECDD3),
)

private val MidnightBlueScheme = darkColorScheme(
    primary = SapphireBlue,
    onPrimary = Color.White,
    primaryContainer = SapphireBlueSoft,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = ElectricCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = ElectricCyanSoft,
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = NeonViolet,
    onTertiary = Color.White,
    tertiaryContainer = NeonVioletSoft,
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = Color(0xFF040712),
    onBackground = TextPrimary,
    surface = Color(0xFF080D1C),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF0E172E),
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color(0xFF040712),
    surfaceContainerLow = Color(0xFF080D1C),
    surfaceContainer = Color(0xFF0E172E),
    surfaceContainerHigh = Color(0xFF152242),
    surfaceContainerHighest = Color(0xFF1D2D56),
    outline = Color(0xFF233763),
    outlineVariant = Color(0xFF172546),
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorSoft,
    onErrorContainer = Color(0xFFFECDD3),
)

private val VioletPulseScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = ObsidianVoid,
    primaryContainer = Color(0xFF421C7A),
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = ObsidianVoid,
    secondaryContainer = Color(0xFF103452),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = ElectricCyan,
    onTertiary = ObsidianVoid,
    tertiaryContainer = ElectricCyanSoft,
    onTertiaryContainer = Color(0xFFCFFAFE),
    background = Color(0xFF080612),
    onBackground = TextPrimary,
    surface = Color(0xFF100C1F),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF17122D),
    onSurfaceVariant = Color(0xFFA8A3C4),
    surfaceContainerLowest = Color(0xFF080612),
    surfaceContainerLow = Color(0xFF100C1F),
    surfaceContainer = Color(0xFF17122D),
    surfaceContainerHigh = Color(0xFF211A3D),
    surfaceContainerHighest = Color(0xFF2B2250),
    outline = Color(0xFF372C66),
    outlineVariant = Color(0xFF251D47),
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorSoft,
    onErrorContainer = Color(0xFFFECDD3),
)

val MyraaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MyraaTheme(
    themeMode: StudioThemeMode = StudioThemeMode.CYBER_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        StudioThemeMode.CYBER_DARK -> CyberDarkScheme
        StudioThemeMode.MIDNIGHT_BLUE -> MidnightBlueScheme
        StudioThemeMode.VIOLET_PULSE -> VioletPulseScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MyraaTypography,
        shapes = MyraaShapes,
        content = content
    )
}
