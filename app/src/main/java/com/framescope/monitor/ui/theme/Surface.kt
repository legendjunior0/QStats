package com.framescope.monitor.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Surface roles derived from the active Material You colour scheme. */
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

internal fun surfaceColors(scheme: ColorScheme): SurfaceColors = SurfaceColors(
    fill = scheme.surfaceContainer,
    fillNested = scheme.surfaceContainerHigh,
    well = scheme.surfaceContainerLow,
    hairline = scheme.outlineVariant,
    hairlineStrong = scheme.outline,
    backdropTop = scheme.background,
    backdropBottom = scheme.background,
    highlight = scheme.surfaceContainerHighest,
    shadow = Color.Transparent
)

val LocalSurfaceColors = compositionLocalOf {
    SurfaceColors(
        fill = Color(0xFF1C1B1F),
        fillNested = Color(0xFF29282D),
        well = Color(0xFF141318),
        hairline = Color(0xFF49454F),
        hairlineStrong = Color(0xFF79747E),
        backdropTop = Color(0xFF141318),
        backdropBottom = Color(0xFF141318),
        highlight = Color(0xFF333238),
        shadow = Color.Transparent
    )
}

/** Material surface with a single outline; no faux raised or inset shadow. */
@Composable
fun Modifier.hairlineSurface(
    shape: Shape,
    fill: Color = LocalSurfaceColors.current.fill,
    hairline: Color = LocalSurfaceColors.current.hairline
): Modifier = this
    .background(color = fill, shape = shape)
    .border(width = 1.dp, color = hairline, shape = shape)

/** Recessed wells use a lower Material 3 surface container and its outline. */
@Composable
fun Modifier.insetSurface(
    shape: Shape,
    fill: Color = LocalSurfaceColors.current.well,
    hairline: Color = LocalSurfaceColors.current.hairline
): Modifier = this
    .background(color = fill, shape = shape)
    .border(width = 1.dp, color = hairline, shape = shape)
