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
 * Semantic colours.
 *
 * These are deliberately kept out of [androidx.compose.material3.ColorScheme]: a green frame
 * rate means "healthy", not "brand", and the brand colour stays free for interactive elements.
 * Every value has a light and a dark variant that was picked against its own surface, so the
 * palette stays legible in both themes and with Material You enabled.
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
    /** Background of meters, tracks and disabled fills. */
    val track: Color,
    /** Hairlines inside charts. */
    val grid: Color,
    /** Emphasised hairlines, e.g. a threshold marker. */
    val gridStrong: Color
)

private val DarkStatus = StatusColors(
    good = Color(0xFF4ADE9B),
    onGood = Color(0xFF003824),
    goodContainer = Color(0xFF0E3D2E),
    onGoodContainer = Color(0xFFA7F3CE),
    warn = Color(0xFFFFC44D),
    onWarn = Color(0xFF3A2600),
    warnContainer = Color(0xFF4A3300),
    onWarnContainer = Color(0xFFFFDF9E),
    critical = Color(0xFFFF7A7A),
    onCritical = Color(0xFF4A0007),
    criticalContainer = Color(0xFF5C0F14),
    onCriticalContainer = Color(0xFFFFD9D9),
    idle = Color(0xFF8FA0B8),
    track = Color(0xFF123A58),
    grid = Color(0xFF174361),
    gridStrong = Color(0xFF2B6388)
)

private val LightStatus = StatusColors(
    good = Color(0xFF0B8A5B),
    onGood = Color(0xFFFFFFFF),
    goodContainer = Color(0xFFC9F3DF),
    onGoodContainer = Color(0xFF04311F),
    warn = Color(0xFF8A5B00),
    onWarn = Color(0xFFFFFFFF),
    warnContainer = Color(0xFFFFE6B0),
    onWarnContainer = Color(0xFF3A2600),
    critical = Color(0xFFC0392F),
    onCritical = Color(0xFFFFFFFF),
    criticalContainer = Color(0xFFFFDAD6),
    onCriticalContainer = Color(0xFF410002),
    idle = Color(0xFF6B7789),
    track = Color(0xFFD8EAF4),
    grid = Color(0xFFDDEEF6),
    gridStrong = Color(0xFFBDD8E7)
)

/**
 * Whether repeating, decorative motion is allowed.
 *
 * It is switched off when the system asks for animations to be removed, which keeps the
 * breathing indicators from going on forever for people who turned them off on purpose.
 */
val LocalMotionEnabled = compositionLocalOf { true }

/**
 * Access the semantic palette from any composable: `MaterialTheme.status.good`.
 */
val LocalStatusColors = staticCompositionLocalOf { DarkStatus }

val MaterialTheme.status: StatusColors
    @Composable
    @ReadOnlyComposable
    get() = LocalStatusColors.current

/**
 * Brand palette sampled from the QStats launcher artwork.
 * Deep marine surfaces keep the interface calm; ice blue is reserved for the primary
 * interaction layer and clear blue supplies a quieter secondary accent.
 */
object QStatsPalette {
    val DeepMarine = Color(0xFF012E56)
    val Ocean = Color(0xFF1B69A0)
    val ClearBlue = Color(0xFF5CA8D8)
    val IceBlue = Color(0xFF9BD5F1)
    val Frost = Color(0xFFD4F7FB)
    val Midnight = Color(0xFF041B31)
}

private val DarkScheme = darkColorScheme(
    primary = QStatsPalette.IceBlue,
    onPrimary = Color(0xFF05263F),
    primaryContainer = Color(0xFF164868),
    onPrimaryContainer = QStatsPalette.Frost,
    secondary = QStatsPalette.ClearBlue,
    onSecondary = Color(0xFF06253C),
    secondaryContainer = Color(0xFF103B5C),
    onSecondaryContainer = Color(0xFFC0E9FA),
    tertiary = QStatsPalette.Ocean,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF0C4167),
    onTertiaryContainer = Color(0xFFD5F1FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = QStatsPalette.Midnight,
    onBackground = QStatsPalette.Frost,
    surface = Color(0xFF08233D),
    onSurface = QStatsPalette.Frost,
    surfaceVariant = Color(0xFF103653),
    onSurfaceVariant = Color(0xFFA9DDF2),
    surfaceContainerLowest = Color(0xFF031425),
    surfaceContainerLow = Color(0xFF08223B),
    surfaceContainer = Color(0xFF0B2D4B),
    surfaceContainerHigh = Color(0xFF103B5C),
    surfaceContainerHighest = Color(0xFF164868),
    surfaceTint = QStatsPalette.IceBlue,
    inverseSurface = QStatsPalette.Frost,
    inverseOnSurface = QStatsPalette.Midnight,
    outline = Color(0xFF39789E),
    outlineVariant = Color(0xFF1D4D70),
    scrim = Color(0xFF000000)
)

private val LightScheme = lightColorScheme(
    primary = QStatsPalette.Ocean,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC8EBFA),
    onPrimaryContainer = Color(0xFF07263D),
    secondary = Color(0xFF397FAE),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDF3FC),
    onSecondaryContainer = Color(0xFF0B3655),
    tertiary = Color(0xFF0B527F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6F2FF),
    onTertiaryContainer = Color(0xFF08263D),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF0FAFF),
    onBackground = Color(0xFF08263D),
    surface = Color(0xFFFAFDFF),
    onSurface = Color(0xFF08263D),
    surfaceVariant = Color(0xFFE1F2FA),
    onSurfaceVariant = Color(0xFF365B72),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5FBFF),
    surfaceContainer = Color(0xFFEDF7FC),
    surfaceContainerHigh = Color(0xFFE3F1F8),
    surfaceContainerHighest = Color(0xFFD8EBF5),
    surfaceTint = QStatsPalette.Ocean,
    inverseSurface = Color(0xFF17384E),
    inverseOnSurface = Color(0xFFEAF8FE),
    outline = Color(0xFFA6C8DB),
    outlineVariant = Color(0xFFD4E9F4),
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
            // Semantic colours survive a wallpaper change: the meaning of "healthy" cannot
            // depend on the wallpaper the user picked, so only light/dark is swapped.
            androidx.compose.runtime.CompositionLocalProvider(
                LocalStatusColors provides if (dark) DarkStatus else LightStatus,
                LocalSurfaceColors provides surfaceColors(colors),
                LocalMotionEnabled provides motionEnabled,
                content = content
            )
        }
    )
}
