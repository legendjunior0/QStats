package com.framescope.monitor.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The surface tokens.
 *
 * Panels use a near-opaque graphite fill, a quiet vertical sheen and a low-contrast hairline.
 * The treatment gives the interface a soft glass finish without bright gradients or heavy shadows.
 */
@Immutable
data class SurfaceColors(
    /** The fill of a panel that sits on the background. */
    val fill: Color,
    /** The fill of a panel that sits inside another panel. */
    val fillNested: Color,
    /** A well: a recessed field that holds content, e.g. a terminal block. */
    val well: Color,
    /** The hairline that separates a surface from what is behind it. */
    val hairline: Color,
    /** A hairline that has to read a little stronger, e.g. the top edge of the navigation bar. */
    val hairlineStrong: Color,
    /** The app background, top edge. */
    val backdropTop: Color,
    /** The app background, bottom edge. */
    val backdropBottom: Color
)

internal fun surfaceColors(scheme: ColorScheme) = SurfaceColors(
    fill = scheme.surface,
    fillNested = scheme.surfaceContainerHigh,
    well = scheme.surfaceContainerLowest,
    hairline = scheme.outlineVariant,
    hairlineStrong = scheme.outline,
    backdropTop = scheme.background,
    backdropBottom = scheme.surfaceContainerLow
)

val LocalSurfaceColors = compositionLocalOf {
    SurfaceColors(
        fill = Color(0xFF121518),
        fillNested = Color(0xFF20262B),
        well = Color(0xFF0B0D0F),
        hairline = Color(0xFF30373D),
        hairlineStrong = Color(0xFF56616A),
        backdropTop = Color(0xFF0B0D10),
        backdropBottom = Color(0xFF111518)
    )
}

/**
 * Paints a flat surface with a hairline around it.
 *
 * A restrained vertical sheen and a single hairline create depth without the heavy shadows
 * that clutter dense monitoring screens.
 */
@Composable
fun Modifier.hairlineSurface(
    shape: Shape,
    fill: Color = LocalSurfaceColors.current.fill,
    hairline: Color = LocalSurfaceColors.current.hairline
): Modifier = this
    .background(
        brush = Brush.verticalGradient(
            colors = listOf(fill.copy(alpha = 0.98f), fill.copy(alpha = 0.94f))
        ),
        shape = shape
    )
    .border(width = 1.dp, color = hairline.copy(alpha = 0.78f), shape = shape)
