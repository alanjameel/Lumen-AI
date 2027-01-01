package com.lumenchat.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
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
    backdropBase = Color(0xFFEEF3FA),
    orbPrimary = Color(0xFFC5DEFF),
    orbSecondary = Color(0xFFD5F0EC),
    orbTertiary = Color(0xFFE5DBFA),
    glassFill = Color(0xB8FFFFFF),
    glassFillStrong = Color(0xD9FFFFFF),
    glassFillSubtle = Color(0x88FFFFFF),
    glassHighlightTop = Color(0x99FFFFFF),
    glassBorderStart = Color(0xE6FFFFFF),
    glassBorderEnd = Color(0x55B8C8DF),
    userBubbleTop = Color(0xEB0A84FF),
    userBubbleBottom = Color(0xEB0066E5),
    userBubbleBorder = Color(0x70FFFFFF),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubbleFill = Color(0xC2FFFFFF),
    assistantBubbleBorder = Color(0xCCFFFFFF),
    drawerFill = Color(0xE0F4F7FC),
    sheetFill = Color(0xEDF5F8FD)
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    backdropBase = Color(0xFF070B14),
    orbPrimary = Color(0xFF14315C),
    orbSecondary = Color(0xFF0D3338),
    orbTertiary = Color(0xFF211B44),
    glassFill = Color(0xA6151C2B),
    glassFillStrong = Color(0xCC161E2E),
    glassFillSubtle = Color(0x78151D2C),
    glassHighlightTop = Color(0x24FFFFFF),
    glassBorderStart = Color(0x38FFFFFF),
    glassBorderEnd = Color(0x12FFFFFF),
    userBubbleTop = Color(0xE01A8CFF),
    userBubbleBottom = Color(0xE00062D1),
    userBubbleBorder = Color(0x4D99CEFF),
    userBubbleText = Color(0xFFFFFFFF),
    assistantBubbleFill = Color(0xAD151C2C),
    assistantBubbleBorder = Color(0x2EFFFFFF),
    drawerFill = Color(0xE60F1522),
    sheetFill = Color(0xF0111827)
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
            content = content
        )
    }
}
