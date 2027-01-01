package com.lumenchat.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.lumenchat.app.data.model.ThemeMode

data class GlassPalette(
    val isDark: Boolean,
    val backdropBase: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassFillSubtle: Color,
    val glassHighlightTop: Color,
    val glassBorderStart: Color,
    val glassBorderEnd: Color,
    val userBubbleTop: Color,
    val userBubbleBottom: Color,
    val userBubbleBorder: Color,
    val userBubbleText: Color,
    val assistantBubbleFill: Color,
    val assistantBubbleBorder: Color,
    val drawerFill: Color,
    val sheetFill: Color
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    backdropBase = Color(0xFFF1F4FB),
    orbPrimary = Color(0xFFA9CCFF),
    orbSecondary = Color(0xFFB5ECE2),
    orbTertiary = Color(0xFFD9C4FF),
    glassFill = Color(0x8CFFFFFF),
    glassFillStrong = Color(0xA6FFFFFF),
    glassFillSubtle = Color(0x66FFFFFF),
    glassHighlightTop = Color(0x59FFFFFF),
    glassBorderStart = Color(0xF2FFFFFF),
    glassBorderEnd = Color(0x59FFFFFF),
    userBubbleTop = Color(0xEB0A84FF),
    userBubbleBottom = Color(0xEB0066E5),
    userBubbleBorder = Color(0x70FFFFFF),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubbleFill = Color(0xB3FFFFFF),
    assistantBubbleBorder = Color(0xCCFFFFFF),
    drawerFill = Color(0xB8F4F7FC),
    sheetFill = Color(0xFFF3F6FC)
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    backdropBase = Color(0xFF05070D),
    orbPrimary = Color(0xFF1B4C9E),
    orbSecondary = Color(0xFF0C5A5C),
    orbTertiary = Color(0xFF4A2591),
    glassFill = Color(0x14FFFFFF),
    glassFillStrong = Color(0x85182036),
    glassFillSubtle = Color(0x14FFFFFF),
    glassHighlightTop = Color(0x12FFFFFF),
    glassBorderStart = Color(0x4DFFFFFF),
    glassBorderEnd = Color(0x14FFFFFF),
    userBubbleTop = Color(0xE01A8CFF),
    userBubbleBottom = Color(0xE00062D1),
    userBubbleBorder = Color(0x4D99CEFF),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubbleFill = Color(0x1AFFFFFF),
    assistantBubbleBorder = Color(0x2EFFFFFF),
    drawerFill = Color(0x990C1120),
    sheetFill = Color(0xFF12182A)
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }

private val LightColors = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF002D63),
    secondary = Color(0xFF4B5E78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE6F4),
    onSecondaryContainer = Color(0xFF162538),
    background = Color(0xFFEEF3FA),
    onBackground = Color(0xFF0E1420),
    surface = Color(0xFFF4F7FC),
    onSurface = Color(0xFF0E1420),
    onSurfaceVariant = Color(0xFF526074),
    surfaceContainerLow = Color(0xFFE9EFF8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE2E9F4),
    outlineVariant = Color(0xFFCBD6E6),
    error = Color(0xFFD93025),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE8E6),
    onErrorContainer = Color(0xFF690005)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF38A0FF),
    onPrimary = Color(0xFF002347),
    primaryContainer = Color(0xFF12365E),
    onPrimaryContainer = Color(0xFFD5E9FF),
    secondary = Color(0xFF9EB3CE),
    onSecondary = Color(0xFF18273B),
    secondaryContainer = Color(0xFF202D40),
    onSecondaryContainer = Color(0xFFD4E2F5),
    background = Color(0xFF070B14),
    onBackground = Color(0xFFF0F4FA),
    surface = Color(0xFF0E1422),
    onSurface = Color(0xFFF0F4FA),
    onSurfaceVariant = Color(0xFF9AA8BC),
    surfaceContainerLow = Color(0xFF111827),
    surfaceContainer = Color(0xFF161F30),
    surfaceContainerHigh = Color(0xFF1E293D),
    outlineVariant = Color(0xFF2B374D),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF47181B),
    onErrorContainer = Color(0xFFFFDAD6)
)

// No extra letter spacing (cleaner, iPhone-like text), and each paragraph picks its own
// direction, so Arabic and Kurdish read right to left
private fun TextStyle.clean() = copy(letterSpacing = 0.sp, textDirection = TextDirection.Content)

private val AppTypography = Typography().run {
    copy(
        headlineMedium = headlineMedium.clean(),
        headlineSmall = headlineSmall.clean(),
        titleLarge = titleLarge.clean(),
        titleMedium = titleMedium.clean(),
        titleSmall = titleSmall.clean(),
        bodyLarge = bodyLarge.clean(),
        bodyMedium = bodyMedium.clean(),
        bodySmall = bodySmall.clean(),
        labelLarge = labelLarge.clean(),
        labelMedium = labelMedium.clean(),
        labelSmall = labelSmall.clean()
    )
}

@Composable
fun LumenChatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColors else LightColors
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography
        ) {
            // Text with no explicit color would otherwise be black, also in dark mode
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onSurface,
                content = content
            )
        }
    }
}
