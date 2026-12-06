package com.framescope.monitor.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.framescope.monitor.core.ThemeMode

/**
 * Semantic colours stay separate from the brand palette: green means healthy, amber means
 * caution and red means critical. None of those signals are reused for decorative chrome.
 */
@Immutable
data class StatusColors(
    val good: Color,
    val onGood: Color,
    val goodContainer: Color,
    val onGoodContainer: Color,
    val warn: Color,
    val onWarn: Color,
    val warnContainer: Color,
    val onWarnContainer: Color,
    val critical: Color,
    val onCritical: Color,
    val criticalContainer: Color,
    val onCriticalContainer: Color,
    val idle: Color,
    val track: Color,
    val grid: Color,
    val gridStrong: Color
)

private val DarkStatus = StatusColors(
    good = Color(0xFF66B98D),
    onGood = Color(0xFF082B1B),
    goodContainer = Color(0xFF193B2B),
    onGoodContainer = Color(0xFFB8E4C9),
    warn = Color(0xFFD8AC63),
    onWarn = Color(0xFF34250C),
    warnContainer = Color(0xFF46351B),
    onWarnContainer = Color(0xFFF2D9A9),
    critical = Color(0xFFD98484),
    onCritical = Color(0xFF3B1114),
    criticalContainer = Color(0xFF4A2528),
    onCriticalContainer = Color(0xFFF0C3C4),
    idle = Color(0xFF89939B),
    track = Color(0xFF282E33),
    grid = Color(0xFF242A2F),
    gridStrong = Color(0xFF414A52)
)

private val LightStatus = StatusColors(
    good = Color(0xFF347B55),
    onGood = Color(0xFFFFFFFF),
    goodContainer = Color(0xFFD8EEE0),
    onGoodContainer = Color(0xFF153B27),
    warn = Color(0xFF896323),
    onWarn = Color(0xFFFFFFFF),
    warnContainer = Color(0xFFF3E6C9),
    onWarnContainer = Color(0xFF493514),
    critical = Color(0xFFB64E50),
    onCritical = Color(0xFFFFFFFF),
    criticalContainer = Color(0xFFF5DDDE),
    onCriticalContainer = Color(0xFF4B1719),
    idle = Color(0xFF737D83),
    track = Color(0xFFE3E7E8),
    grid = Color(0xFFE5E8E9),
    gridStrong = Color(0xFFCDD4D7)
)

/** Repeating and decorative motion must follow the user's reduced-motion preference. */
val LocalMotionEnabled = compositionLocalOf { true }

val LocalStatusColors = staticCompositionLocalOf { DarkStatus }

val MaterialTheme.status: StatusColors
    @Composable
    @ReadOnlyComposable
    get() = LocalStatusColors.current

/**
 * QStats brand colours sampled from the launcher artwork. The UI is intentionally built
 * on graphite neutrals; these cool tones are accents, not the colour of every surface.
 */
object QStatsPalette {
    val DeepMarine = Color(0xFF0B2535)
    val Ocean = Color(0xFF2F667F)
    val ClearBlue = Color(0xFF6D99AC)
    val IceBlue = Color(0xFFA8D5E8)
    val Frost = Color(0xFFE5F2F6)
    val Midnight = Color(0xFF0B0D10)
    val Graphite = Color(0xFF14181C)
    val Slate = Color(0xFF252B30)
}

private val DarkScheme = darkColorScheme(
    primary = QStatsPalette.IceBlue,
    onPrimary = Color(0xFF102A35),
    primaryContainer = Color(0xFF2C4652),
    onPrimaryContainer = Color(0xFFE5F2F6),
    secondary = Color(0xFF91A2AB),
    onSecondary = Color(0xFF1D292F),
    secondaryContainer = Color(0xFF303A40),
    onSecondaryContainer = Color(0xFFDCE4E8),
    tertiary = QStatsPalette.ClearBlue,
    onTertiary = Color(0xFF102832),
    tertiaryContainer = Color(0xFF263D48),
    onTertiaryContainer = Color(0xFFD3E7EE),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = QStatsPalette.Midnight,
    onBackground = Color(0xFFEEF0F1),
    surface = Color(0xFF121518),
    onSurface = Color(0xFFEEF0F1),
    surfaceVariant = Color(0xFF22272C),
    onSurfaceVariant = Color(0xFFA5ADB4),
    surfaceContainerLowest = Color(0xFF0B0D0F),
    surfaceContainerLow = Color(0xFF14181C),
    surfaceContainer = Color(0xFF191E22),
    surfaceContainerHigh = Color(0xFF20262B),
    surfaceContainerHighest = Color(0xFF282F35),
    surfaceTint = QStatsPalette.IceBlue,
    inverseSurface = Color(0xFFE6EAEC),
    inverseOnSurface = Color(0xFF191D20),
    outline = Color(0xFF56616A),
    outlineVariant = Color(0xFF30373D),
    scrim = Color(0xFF000000)
)

private val LightScheme = lightColorScheme(
    primary = QStatsPalette.Ocean,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EAF0),
    onPrimaryContainer = Color(0xFF193440),
    secondary = Color(0xFF637985),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E8EB),
    onSecondaryContainer = Color(0xFF293940),
    tertiary = Color(0xFF456B7A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE9ED),
    onTertiaryContainer = Color(0xFF203842),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF1F3F2),
    onBackground = Color(0xFF1B2124),
    surface = Color(0xFFFAFBFA),
    onSurface = Color(0xFF1B2124),
    surfaceVariant = Color(0xFFE5E8E8),
    onSurfaceVariant = Color(0xFF505B61),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F6F5),
    surfaceContainer = Color(0xFFEDF0EF),
    surfaceContainerHigh = Color(0xFFE6EAE9),
    surfaceContainerHighest = Color(0xFFDCE2E1),
    surfaceTint = QStatsPalette.Ocean,
    inverseSurface = Color(0xFF2D3539),
    inverseOnSurface = Color(0xFFEEF2F1),
    outline = Color(0xFF9DA9AE),
    outlineVariant = Color(0xFFD4DADB),
    scrim = Color(0xFF000000)
)

@Composable
fun FrameScopeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    motionEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(
        colorScheme = colors,
        typography = FrameScopeTypography,
        shapes = FrameScopeShapes,
        content = {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalStatusColors provides if (dark) DarkStatus else LightStatus,
                LocalSurfaceColors provides surfaceColors(colors),
                LocalMotionEnabled provides motionEnabled,
                content = content
            )
        }
    )
}
