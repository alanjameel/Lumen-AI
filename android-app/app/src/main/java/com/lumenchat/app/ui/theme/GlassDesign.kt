package com.lumenchat.app.ui.theme

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Ambient luminous backdrop behind frosted glass surfaces (iOS-style soft atmospheric mesh).
 * Uses real GPU blur on Android 12+ (API 31+) and smooth radial falloff on API 26-30.
 */
@Composable
fun AmbientGlassBackdrop(modifier: Modifier = Modifier) {
    val glass = LocalGlassPalette.current
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(52.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backdropBase)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val w = size.width
            val h = size.height

            // Top-left luminous sky / midnight sapphire glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbPrimary, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.10f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.14f, h * 0.10f)
            )

            // Mid-right glacier mint / deep aurora teal glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbSecondary, Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.42f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.92f, h * 0.42f)
            )

            // Bottom-left soft periwinkle / twilight indigo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbTertiary, Color.Transparent),
                    center = Offset(w * 0.22f, h * 0.88f),
                    radius = w * 0.82f
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.22f, h * 0.88f)
            )
        }
    }
}

/** Content that glass surfaces blur. Null where there is nothing behind a surface to blur. */
val LocalGlassBlurSource = compositionLocalOf<HazeState?> { null }

/** Blurs whatever is behind this surface, like frosted glass, then tints it. */
@Composable
fun Modifier.frostedGlass(
    source: HazeState?,
    shape: Shape,
    fill: Color,
    blurRadius: Dp = 24.dp
): Modifier {
    val glass = LocalGlassPalette.current
    val surface = if (source != null) {
        Modifier.hazeEffect(
            state = source,
            style = HazeStyle(
                backgroundColor = glass.backdropBase,
                tints = listOf(HazeTint(fill)),
                blurRadius = blurRadius,
                noiseFactor = 0f
            )
        )
    } else {
        Modifier.background(fill)
    }
    return this.clip(shape).then(surface)
}

/**
 * iPhone-style glass surface: blurred background, soft tint and a thin light rim.
 */
@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    fillColor: Color? = null,
    borderWidth: Dp = 0.8.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassPalette.current

    Box(
        modifier = modifier
            .frostedGlass(
                source = LocalGlassBlurSource.current,
                shape = shape,
                fill = fillColor ?: glass.glassFill
            )
            .background(
                Brush.verticalGradient(
                    colors = listOf(glass.glassHighlightTop, Color.Transparent)
                )
            )
            .border(
                width = borderWidth,
                brush = Brush.verticalGradient(
                    colors = listOf(glass.glassBorderStart, glass.glassBorderEnd)
                ),
                shape = shape
            ),
        contentAlignment = contentAlignment,
        content = content
    )
}

/** Round glass button used in the top bar and next to the message box. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassContainer(
        shape = CircleShape,
        fillColor = LocalGlassPalette.current.glassFillStrong,
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
