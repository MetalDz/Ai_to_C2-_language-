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

@Immutable
data class FluentExtendedColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val recording: Color,
    val recordingContainer: Color,
    val onRecordingContainer: Color,
)

private val LightExtendedColors = FluentExtendedColors(
    success = SageMint,
    successContainer = SageMintContainer,
    onSuccessContainer = SageMintOnContainer,
    warning = AmberWarm,
    warningContainer = AmberWarmContainer,
    onWarningContainer = AmberWarmOnContainer,
    recording = WarmCoral,
    recordingContainer = WarmCoralContainer,
    onRecordingContainer = WarmCoralOnContainer,
)

private val DarkExtendedColors = FluentExtendedColors(
    success = SageDark,
    successContainer = SageContainerDark,
    onSuccessContainer = SageOnContainerDark,
    warning = Color(0xFFFFC166),
    warningContainer = Color(0xFF4F3409),
    onWarningContainer = Color(0xFFFFE1B3),
    recording = CoralDark,
    recordingContainer = CoralContainerDark,
    onRecordingContainer = CoralOnContainerDark,
)

val LocalFluentColors = staticCompositionLocalOf { LightExtendedColors }

private val FluentLightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = DeepTealOnContainer,
    secondary = WarmCoral,
    onSecondary = Color.White,
    secondaryContainer = WarmCoralContainer,
    onSecondaryContainer = WarmCoralOnContainer,
    tertiary = SageMint,
    onTertiary = Color.White,
    tertiaryContainer = SageMintContainer,
    onTertiaryContainer = SageMintOnContainer,
    background = StudioIvory,
    onBackground = StudioInk,
    surface = StudioIvory,
    onSurface = StudioInk,
    surfaceVariant = StudioCream,
    onSurfaceVariant = StudioMutedInk,
    surfaceContainerLowest = StudioCardLight,
    surfaceContainerLow = Color(0xFFF7F4F0),
    surfaceContainer = StudioCream,
    surfaceContainerHigh = Color(0xFFEDE8E1),
    surfaceContainerHighest = Color(0xFFE5DFD6),
    outline = StudioOutlineLight,
    outlineVariant = Color(0xFFEAE5DD),
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onError = Color.White,
    onErrorContainer = Color(0xFF410002),
)

private val FluentDarkColorScheme = darkColorScheme(
    primary = CyanTealDark,
    onPrimary = Color(0xFF032D35),
    primaryContainer = CyanTealContainerDark,
    onPrimaryContainer = CyanTealOnContainerDark,
    secondary = CoralDark,
    onSecondary = Color(0xFF47120A),
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = CoralOnContainerDark,
    tertiary = SageDark,
    onTertiary = Color(0xFF063426),
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = SageOnContainerDark,
    background = ObsidianCanvas,
    onBackground = ObsidianInk,
    surface = ObsidianCanvas,
    onSurface = ObsidianInk,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianMutedInk,
    surfaceContainerLowest = Color(0xFF0B0F17),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = Color(0xFF192231),
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF253044),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF212B3D),
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    onError = Color(0xFF690005),
    onErrorContainer = Color(0xFFFFDAD6),
)

val FluentShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Immutable
data class FluentStageColors(
    val background: Color,
    val backgroundDeep: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val accentCyan: Color,
    val accentAmber: Color,
    val accentAmberSoft: Color,
    val accentMint: Color,
    val accentCoral: Color,
    val accentCoralSoft: Color,
    val accentEmerald: Color,
    val mutedSlate: Color,
    val onAccentDark: Color,
    val heroScrimStart: Color,
    val heroScrimMid: Color,
    val heroScrimEnd: Color,
)

private val DefaultStageColors = FluentStageColors(
    background = Color(0xFF103846),
    backgroundDeep = Color(0xFF0B1C26),
    surface = Color(0xFF1A4352),
    onSurface = Color(0xFFFAF8F5),
    onSurfaceMuted = Color(0xFFC9DCE2),
    accentCyan = Color(0xFF5ED1D9),
    accentAmber = Color(0xFFFFC166),
    accentAmberSoft = Color(0xFFFFE4B5),
    accentMint = Color(0xFF9BF0CF),
    accentCoral = WarmCoral,
    accentCoralSoft = Color(0xFFFFB4A6),
    accentEmerald = Color(0xFF1D9E7A),
    mutedSlate = ObsidianMutedInk,
    onAccentDark = Color(0xFF091B22),
    heroScrimStart = Color(0xEB0B2630),
    heroScrimMid = Color(0xBF0F3A47),
    heroScrimEnd = Color(0x400F5C6E),
)

val LocalFluentStageColors = staticCompositionLocalOf { DefaultStageColors }

@Composable
fun FluentAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FluentDarkColorScheme else FluentLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalFluentColors provides extendedColors,
        LocalFluentStageColors provides DefaultStageColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FluentTypography,
            shapes = FluentShapes,
            content = content,
        )
    }
}

object FluentTheme {
    val colors: FluentExtendedColors
        @Composable get() = LocalFluentColors.current

    val stage: FluentStageColors
        @Composable get() = LocalFluentStageColors.current
}
