package com.lumenchat.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5E4B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3EFE0),
    onPrimaryContainer = Color(0xFF08291F),
    secondary = Color(0xFF4A635A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE9DC),
    onSecondaryContainer = Color(0xFF072018),
    background = Color(0xFFF6F8F6),
    onBackground = Color(0xFF181D1A),
    surface = Color(0xFFF6F8F6),
    onSurface = Color(0xFF181D1A),
    surfaceContainerLow = Color(0xFFEFF3EF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE6ECE7),
    outlineVariant = Color(0xFFDCE3DD),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF690005)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BD9B3),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF124838),
    onPrimaryContainer = Color(0xFFD6F5E6),
    secondary = Color(0xFFB1CCC0),
    onSecondary = Color(0xFF1D352C),
    secondaryContainer = Color(0xFF334B42),
    onSecondaryContainer = Color(0xFFCDE9DC),
    background = Color(0xFF111412),
    onBackground = Color(0xFFE2E6E2),
    surface = Color(0xFF111412),
    onSurface = Color(0xFFE2E6E2),
    surfaceContainerLow = Color(0xFF171B18),
    surfaceContainer = Color(0xFF1C211E),
    surfaceContainerHigh = Color(0xFF232925),
    outlineVariant = Color(0xFF2A312C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF4E1B18),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun LumenChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
