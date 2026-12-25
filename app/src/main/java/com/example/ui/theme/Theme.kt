package com.example.ui.theme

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
data class StudioExtraColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val codeBg: Color,
    val gutterBg: Color,
    val hairline: Color
)

val LocalStudioColors = staticCompositionLocalOf {
    StudioExtraColors(
        success = NeonEmerald,
        successContainer = NeonEmeraldContainer,
        onSuccessContainer = NeonEmeraldOnContainer,
        warning = AmberWarn,
        warningContainer = AmberWarnContainer,
        codeBg = Color(0xFF070A12),
        gutterBg = Color(0xFF0C1220),
        hairline = SlateOutlineSubtle
    )
}

private val AppDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyanDark,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyanOnContainer,
    secondary = NeonEmerald,
    onSecondary = Color(0xFF032319),
    secondaryContainer = NeonEmeraldContainer,
    onSecondaryContainer = NeonEmeraldOnContainer,
    tertiary = SparkViolet,
    onTertiary = Color(0xFF1F1147),
    tertiaryContainer = SparkVioletContainer,
    onTertiaryContainer = SparkVioletOnContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CarbonSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF060911),
    surfaceContainerLow = Color(0xFF0D1320),
    surfaceContainer = CarbonSurface,
    surfaceContainerHigh = SlateSurfaceVariant,
    surfaceContainerHighest = SlateSurfaceHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = CoralError,
    onError = Color(0xFF3A0614),
    errorContainer = CoralErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val AppLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = CobaltOnContainer,
    secondary = EmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldLightContainer,
    onSecondaryContainer = EmeraldLightOnContainer,
    tertiary = VioletLight,
    onTertiary = Color.White,
    tertiaryContainer = VioletLightContainer,
    onTertiaryContainer = VioletLightOnContainer,
    background = PaperBg,
    onBackground = TextPrimaryLight,
    surface = PaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceVariant,
    surfaceContainerHighest = PaperSurfaceHigh,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorLightContainer,
    onErrorContainer = Color(0xFF4C0519)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun AppBuildTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AppDarkColorScheme else AppLightColorScheme
    val extras = if (darkTheme) {
        StudioExtraColors(
            success = NeonEmerald,
            successContainer = NeonEmeraldContainer,
            onSuccessContainer = NeonEmeraldOnContainer,
            warning = AmberWarn,
            warningContainer = AmberWarnContainer,
            codeBg = Color(0xFF070A12),
            gutterBg = Color(0xFF0C1220),
            hairline = SlateOutlineSubtle
        )
    } else {
        StudioExtraColors(
            success = EmeraldLight,
            successContainer = EmeraldLightContainer,
            onSuccessContainer = EmeraldLightOnContainer,
            warning = Color(0xFFB45309),
            warningContainer = Color(0xFFFEF3C7),
            codeBg = Color(0xFFF8FAFC),
            gutterBg = Color(0xFFEEF2F7),
            hairline = PaperOutlineSubtle
        )
    }

    CompositionLocalProvider(LocalStudioColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
