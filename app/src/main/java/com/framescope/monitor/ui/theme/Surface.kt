package com.framescope.monitor.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Shared surface vocabulary for the app.
 *
 * Raised cards use one graphite fill and a restrained top-left highlight. Wells
 * (charts, terminal output and inset controls) sit one step darker. This keeps
 * neumorphic depth visible on AMOLED without turning every card into a grey tile.
 */
@Immutable
data class SurfaceColors(
    val fill: Color,
    val fillNested: Color,
    val well: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val backdropTop: Color,
    val backdropBottom: Color,
    val highlight: Color,
    val shadow: Color
)

internal fun surfaceColors(scheme: ColorScheme): SurfaceColors {
    val dark = scheme.background.luminance() < 0.35f
    return if (dark) {
        SurfaceColors(
            fill = Color(0xFF08090B),
            fillNested = Color(0xFF111317),
            well = Color(0xFF000000),
            hairline = Color(0xFF1E232A),
            hairlineStrong = Color(0xFF2A3039),
            backdropTop = Color(0xFF000000),
            backdropBottom = Color(0xFF030405),
            highlight = Color(0xFF292E36),
            shadow = Color(0xFF000000)
        )
    } else {
        SurfaceColors(
            fill = Color(0xFFEEF0F4),
            fillNested = Color(0xFFE4E7ED),
            well = Color(0xFFD9DDE5),
            hairline = Color(0xFFD0D5DE),
            hairlineStrong = Color(0xFFBFC6D1),
            backdropTop = Color(0xFFEEF0F4),
            backdropBottom = Color(0xFFE2E5EB),
            highlight = Color(0xFFFFFFFF),
            shadow = Color(0xFFB9C0CB)
        )
    }
}

val LocalSurfaceColors = compositionLocalOf {
    SurfaceColors(
        fill = Color(0xFF08090B),
        fillNested = Color(0xFF111317),
        well = Color(0xFF000000),
        hairline = Color(0xFF1E232A),
        hairlineStrong = Color(0xFF2A3039),
        backdropTop = Color(0xFF000000),
        backdropBottom = Color(0xFF030405),
        highlight = Color(0xFF292E36),
        shadow = Color(0xFF000000)
    )
}

/** Raised surface with a fine illuminated edge and restrained shadow. */
@Composable
fun Modifier.hairlineSurface(
    shape: Shape,
    fill: Color = LocalSurfaceColors.current.fill,
    hairline: Color = LocalSurfaceColors.current.hairline
): Modifier {
    val palette = LocalSurfaceColors.current
    return this
        .shadow(
            elevation = 7.dp,
            shape = shape,
            clip = false,
            ambientColor = palette.shadow,
            spotColor = palette.shadow
        )
        .background(color = fill, shape = shape)
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.highlight.copy(alpha = 0.62f),
                    hairline,
                    palette.shadow.copy(alpha = if (palette.shadow == Color.Black) 0.2f else 0.55f)
                )
            ),
            shape = shape
        )
}

/** Recessed well for chart canvases, terminal output and selected controls. */
@Composable
fun Modifier.insetSurface(
    shape: Shape,
    fill: Color = LocalSurfaceColors.current.well,
    hairline: Color = LocalSurfaceColors.current.hairline
): Modifier = this
    .background(color = fill, shape = shape)
    .border(width = 1.dp, color = hairline, shape = shape)
