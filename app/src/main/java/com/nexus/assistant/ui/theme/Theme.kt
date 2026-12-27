package com.nexus.assistant.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeMode { DARK, LIGHT, SYSTEM }

data class NexusAccentColors(
    val isDark: Boolean,
    val cyan: Color,
    val violet: Color,
    val emerald: Color,
    val emeraldContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val rose: Color,
    val roseContainer: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val glowCyan: Color,
    val glowViolet: Color
)

val LocalNexusAccents = staticCompositionLocalOf {
    NexusAccentColors(
        isDark = true,
        cyan = NexusCyan,
        violet = NexusViolet,
        emerald = NexusEmerald,
        emeraldContainer = NexusEmeraldContainerDark,
        amber = NexusAmber,
        amberContainer = NexusAmberContainerDark,
        rose = NexusRose,
        roseContainer = NexusRoseContainerDark,
        glassSurface = Color(0xCC121C33),
        glassBorder = Color(0x3838BDF8),
        glowCyan = Color(0x2800E5FF),
        glowViolet = Color(0x288B5CF6)
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = NexusCyan,
    onPrimary = NexusOnCyan,
    primaryContainer = NexusCyanContainerDark,
    onPrimaryContainer = NexusCyanSoft,
    secondary = NexusViolet,
    onSecondary = NexusOnViolet,
    secondaryContainer = NexusVioletContainerDark,
    onSecondaryContainer = NexusVioletSoft,
    tertiary = NexusEmerald,
    onTertiary = Color(0xFF002116),
    background = NexusObsidian,
    onBackground = NexusTextPrimaryDark,
    surface = NexusDeepNavy,
    onSurface = NexusTextPrimaryDark,
    surfaceVariant = NexusSurfaceHighDark,
    onSurfaceVariant = NexusTextSecondaryDark,
    surfaceContainerLowest = NexusObsidian,
    surfaceContainerLow = NexusDeepNavy,
    surfaceContainer = NexusSurfaceDark,
    surfaceContainerHigh = NexusSurfaceHighDark,
    surfaceContainerHighest = NexusSurfaceHighestDark,
    outline = NexusOutlineDark,
    outlineVariant = NexusOutlineSubtleDark,
    error = NexusRose,
    onError = Color.White,
    errorContainer = NexusRoseContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val LightColorScheme = lightColorScheme(
    primary = NexusCyanLight,
    onPrimary = Color.White,
    primaryContainer = NexusCyanContainerLight,
    onPrimaryContainer = Color(0xFF00353F),
    secondary = NexusVioletLight,
    onSecondary = Color.White,
    secondaryContainer = NexusVioletContainerLight,
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = NexusLightBg,
    onBackground = NexusTextPrimaryLight,
    surface = NexusLightSurface,
    onSurface = NexusTextPrimaryLight,
    surfaceVariant = NexusLightSurfaceHigh,
    onSurfaceVariant = NexusTextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFF),
    surfaceContainer = NexusLightSurface,
    surfaceContainerHigh = NexusLightSurfaceHigh,
    surfaceContainerHighest = NexusLightSurfaceHighest,
    outline = NexusLightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

val NexusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexusTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val accents = if (useDark) {
        NexusAccentColors(
            isDark = true,
            cyan = NexusCyan,
            violet = NexusViolet,
            emerald = NexusEmerald,
            emeraldContainer = NexusEmeraldContainerDark,
            amber = NexusAmber,
            amberContainer = NexusAmberContainerDark,
            rose = NexusRose,
            roseContainer = NexusRoseContainerDark,
            glassSurface = Color(0xD910192D),
            glassBorder = Color(0x3338BDF8),
            glowCyan = Color(0x2800E5FF),
            glowViolet = Color(0x288B5CF6)
        )
    } else {
        NexusAccentColors(
            isDark = false,
            cyan = NexusCyanLight,
            violet = NexusVioletLight,
            emerald = Color(0xFF059669),
            emeraldContainer = Color(0xFFD1FAE5),
            amber = Color(0xFFD97706),
            amberContainer = Color(0xFFFEF3C7),
            rose = Color(0xFFE11D48),
            roseContainer = Color(0xFFFFE4E6),
            glassSurface = Color(0xF5FFFFFF),
            glassBorder = Color(0x33007C91),
            glowCyan = Color(0x18007C91),
            glowViolet = Color(0x186D28D9)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalNexusAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexusTypography,
            shapes = NexusShapes,
            content = content
        )
    }
}
