package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.model.AppThemeMode

private val MidnightDarkScheme = darkColorScheme(
    primary = CyanNeon,
    onPrimary = Color(0xFF04131A),
    primaryContainer = Color(0xFF0A3242),
    onPrimaryContainer = CyanSoft,
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E1652),
    onSecondaryContainer = VioletGlow,
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF032116),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    outline = ObsidianBorder,
    error = CrimsonError,
    onError = Color.White,
)

private val DeepPurpleScheme = darkColorScheme(
    primary = VioletGlow,
    onPrimary = Color(0xFF190733),
    primaryContainer = Color(0xFF39186E),
    onPrimaryContainer = Color(0xFFEAD6FF),
    secondary = CyanNeon,
    onSecondary = Color(0xFF04131A),
    secondaryContainer = Color(0xFF0C3647),
    onSecondaryContainer = CyanSoft,
    tertiary = EmeraldSuccess,
    background = DeepPurpleBg,
    onBackground = TextPrimaryDark,
    surface = DeepPurpleSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DeepPurpleSurfaceHigh,
    onSurfaceVariant = Color(0xFFB7A8D9),
    outline = DeepPurpleBorder,
    error = CrimsonError,
    onError = Color.White,
)

private val CleanLightScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF059669),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightBorder,
    error = CrimsonError,
    onError = Color.White,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CodeSpaceTheme(
    themeMode: AppThemeMode = AppThemeMode.MIDNIGHT_DARK,
    content: @Composable () -> Unit,
) {
    val scheme = when (themeMode) {
        AppThemeMode.MIDNIGHT_DARK -> MidnightDarkScheme
        AppThemeMode.DEEP_PURPLE -> DeepPurpleScheme
        AppThemeMode.CLEAN_LIGHT -> CleanLightScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
