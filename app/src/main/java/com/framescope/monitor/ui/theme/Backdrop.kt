package com.framescope.monitor.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme

/**
 * A quiet ocean-depth backdrop. The slow ambient light is decorative only and
 * honours the app's reduced-motion switch; the actual monitoring surface remains still.
 */
@Composable
fun AppBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalSurfaceColors.current
    val motionEnabled = LocalMotionEnabled.current
    val brand = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val glow = if (motionEnabled) {
        val transition = rememberInfiniteTransition(label = "oceanBackdrop")
        val pulse by transition.animateFloat(
            initialValue = 0.76f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(5600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "oceanGlow"
        )
        pulse
    } else {
        0.82f
    }

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.backdropTop, colors.backdropBottom),
                    endY = size.height
                )
            )
            val radius = size.minDimension * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(brand.copy(alpha = 0.16f * glow), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.10f),
                    radius = radius
                ),
                radius = radius,
                center = Offset(size.width * 0.92f, size.height * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondary.copy(alpha = 0.10f * glow), Color.Transparent),
                    center = Offset(size.width * 0.06f, size.height * 0.72f),
                    radius = radius * 0.82f
                ),
                radius = radius * 0.82f,
                center = Offset(size.width * 0.06f, size.height * 0.72f)
            )
        }
        content()
    }
}
