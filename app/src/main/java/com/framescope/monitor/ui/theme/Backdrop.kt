package com.framescope.monitor.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Restrained graphite backdrop. A faint cool highlight keeps the QStats identity present
 * without turning the screen into a neon gradient. Motion belongs to controls and navigation,
 * not to a permanently moving wallpaper behind dense telemetry.
 */
@Composable
fun AppBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalSurfaceColors.current
    val accent = MaterialTheme.colorScheme.primary

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.backdropTop, colors.backdropBottom),
                    endY = size.height
                )
            )
            val radius = size.minDimension * 0.92f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.045f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.02f),
                    radius = radius
                ),
                radius = radius,
                center = Offset(size.width * 0.88f, size.height * 0.02f)
            )
        }
        content()
    }
}
