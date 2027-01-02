package com.pdfmaster.docs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pdfmaster.docs.R

/** Spacing scale of the design system: multiples of four. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val touch = 48.dp
    /** Widest comfortable column for forms and lists on tablets. */
    val column = 640.dp
    /** Widest useful content on very large screens. */
    val wide = 1200.dp
    /** From this width on, screens use two panes and a navigation rail. */
    val expanded = 600.dp
}

/**
 * One accent of a tool family: [ink] for text on [soft], the container behind it, with a contrast of at least 4.5:1.
 * White icons stand on the gradient from [light] to [deep] with at least 3:1.
 */
@Immutable
data class Accent(val ink: Color, val soft: Color, val light: Color, val deep: Color)

/** Colours that Material's scheme has no role for. */
@Immutable
data class ExtraColors(
    val create: Accent,
    val edit: Accent,
    val manage: Accent,
    val secure: Accent,
    val enhance: Accent,
    val advanced: Accent,
    /** Shade over the backdrop where document pages lie. */
    val canvas: Color,
    /** Brand gradient of the quick actions. White text on both ends has a contrast of at least 5:1. */
    val heroStart: Color,
    val heroEnd: Color,
    val star: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val glass: GlassColors,
    /** Ends of the gradient on main buttons and selected options. */
    val actionStart: Color,
    val actionEnd: Color,
    val dark: Boolean,
)

internal val LightExtra = ExtraColors(
    create = Accent(Color(0xFF1857C4), Color(0xFFE3EDFF), Color(0xFF3F83F8), Color(0xFF1746C2)), edit = Accent(Color(0xFFB04A08), Color(0xFFFFEDDD), Color(0xFFE8711A), Color(0xFFB8430A)),
    manage = Accent(Color(0xFF0A6F78), Color(0xFFDCF3F4), Color(0xFF0E97A4), Color(0xFF09606D)), secure = Accent(Color(0xFF2A6E3C), Color(0xFFE1F4E5), Color(0xFF1D9A57), Color(0xFF0C6437)),
    enhance = Accent(Color(0xFF6638C9), Color(0xFFEFE8FF), Color(0xFF8A63F0), Color(0xFF5529C4)), advanced = Accent(Color(0xFFAB2E6B), Color(0xFFFDE7F1), Color(0xFFDF4A8F), Color(0xFFA01D60)),
    canvas = Color(0xA6CDD7E6), heroStart = Color(0xFF1F5FE0), heroEnd = Color(0xFF0B2B6B), star = Color(0xFFC77700),
    success = Color(0xFF067647), successContainer = Color(0xFFDDF6E8), warning = Color(0xFF93500A),
    warningContainer = Color(0xFFFEF0C7), onWarningContainer = Color(0xFF6B3A05),
    glass = LightGlass, actionStart = Color(0xFF2A6AEA), actionEnd = Color(0xFF1244A8), dark = false,
)
internal val DarkExtra = ExtraColors(
    create = Accent(Color(0xFF93BEFF), Color(0xFF1A3157), Color(0xFF3F83F8), Color(0xFF1746C2)), edit = Accent(Color(0xFFFFB878), Color(0xFF46301C), Color(0xFFE8711A), Color(0xFFB8430A)),
    manage = Accent(Color(0xFF74D4DC), Color(0xFF143C44), Color(0xFF0E97A4), Color(0xFF09606D)), secure = Accent(Color(0xFF8ADB9C), Color(0xFF1B3D2A), Color(0xFF1D9A57), Color(0xFF0C6437)),
    enhance = Accent(Color(0xFFC3ACFF), Color(0xFF322A57), Color(0xFF8A63F0), Color(0xFF5529C4)), advanced = Accent(Color(0xFFFFA3CB), Color(0xFF4A2439), Color(0xFFDF4A8F), Color(0xFFA01D60)),
    canvas = Color(0x8C050A14), heroStart = Color(0xFF1C4FB8), heroEnd = Color(0xFF10264F), star = Color(0xFFFFC24D),
    success = Color(0xFF5FD9A0), successContainer = Color(0xFF12402C), warning = Color(0xFFFFC978),
    warningContainer = Color(0xFF4A3410), onWarningContainer = Color(0xFFFFDFA3),
    glass = DarkGlass, actionStart = Color(0xFFB4D2FF), actionEnd = Color(0xFF7FB1FA), dark = true,
)

internal val LightScheme = lightColorScheme(
    primary = Color(0xFF1349B0), onPrimary = Color.White, primaryContainer = Color(0xFFDDE8FF), onPrimaryContainer = Color(0xFF0A2C6E),
    secondary = Color(0xFF0A6DB0), onSecondary = Color.White, secondaryContainer = Color(0xFFDDEFFD), onSecondaryContainer = Color(0xFF07395C),
    tertiary = Color(0xFFB04A08), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFE8D6), onTertiaryContainer = Color(0xFF5C2400),
    background = Color(0xFFF6F8FC), onBackground = Color(0xFF0F1A2E), surface = Color(0xFFF6F8FC), onSurface = Color(0xFF0F1A2E),
    surfaceVariant = Color(0xFFE6ECF5), onSurfaceVariant = Color(0xFF4C5B74),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEF2F9), surfaceContainerHighest = Color(0xFFE6ECF5),
    outline = Color(0xFF74829B), outlineVariant = Color(0xFFDBE2EE),
    inverseSurface = Color(0xFF14213A), inverseOnSurface = Color(0xFFF1F5FC), inversePrimary = Color(0xFF93BEFF),
    error = Color(0xFFB42318), onError = Color.White, errorContainer = Color(0xFFFEE4E2), onErrorContainer = Color(0xFF7A150D),
)
internal val DarkScheme = darkColorScheme(
    primary = Color(0xFF93BEFF), onPrimary = Color(0xFF06245A), primaryContainer = Color(0xFF1E427F), onPrimaryContainer = Color(0xFFDDE8FF),
    secondary = Color(0xFF7CC8FF), onSecondary = Color(0xFF03304D), secondaryContainer = Color(0xFF15405F), onSecondaryContainer = Color(0xFFDDEFFD),
    tertiary = Color(0xFFFFB878), onTertiary = Color(0xFF4A2000), tertiaryContainer = Color(0xFF5E3212), onTertiaryContainer = Color(0xFFFFE8D6),
    background = Color(0xFF0C1424), onBackground = Color(0xFFE8EEF8), surface = Color(0xFF0C1424), onSurface = Color(0xFFE8EEF8),
    surfaceVariant = Color(0xFF263450), onSurfaceVariant = Color(0xFFB0BDD3),
    surfaceContainerLowest = Color(0xFF09101D), surfaceContainerLow = Color(0xFF142036), surfaceContainer = Color(0xFF16233B),
    surfaceContainerHigh = Color(0xFF1E2D49), surfaceContainerHighest = Color(0xFF263755),
    outline = Color(0xFF8795AF), outlineVariant = Color(0xFF2A3A58),
    inverseSurface = Color(0xFFE8EEF8), inverseOnSurface = Color(0xFF14213A), inversePrimary = Color(0xFF1349B0),
    error = Color(0xFFFFB4A9), onError = Color(0xFF5F0E07), errorContainer = Color(0xFF6E1D15), onErrorContainer = Color(0xFFFFDAD5),
)

@OptIn(ExperimentalTextApi::class)
private fun manrope(w: Int) = Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private val Brand = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

private fun style(size: Int, line: Int, weight: Int, spacing: Double = 0.0) =
    TextStyle(fontFamily = Brand, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.sp)

/** Display, screen titles, section headings, card titles, body, descriptions, buttons and metadata, in this order. */
private val Type = Typography(
    displaySmall = style(34, 42, 800, -0.8),
    headlineLarge = style(30, 38, 800, -0.6), headlineMedium = style(26, 33, 800, -0.4), headlineSmall = style(22, 29, 700, -0.3),
    titleLarge = style(20, 27, 700, -0.2), titleMedium = style(16, 23, 700), titleSmall = style(14, 20, 700),
    bodyLarge = style(16, 24, 500), bodyMedium = style(14, 21, 500), bodySmall = style(12, 17, 500, 0.05),
    labelLarge = style(14, 20, 700), labelMedium = style(12, 16, 600, 0.1), labelSmall = style(11, 15, 600, 0.1),
)

private val LocalExtra = staticCompositionLocalOf { LightExtra }

val MaterialTheme.extra: ExtraColors
    @Composable @ReadOnlyComposable get() = LocalExtra.current

/** With [solid] all surfaces are opaque. */
@Composable
fun PdfMasterTheme(dark: Boolean = isSystemInDarkTheme(), solid: Boolean = false, content: @Composable () -> Unit) {
    val extra = if (dark) DarkExtra else LightExtra
    val level = rememberGlassLevel(solid)
    CompositionLocalProvider(LocalExtra provides extra, LocalGlass provides level, LocalBackdrop provides rememberBackdrop(extra.glass, level)) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = Type,
            shapes = Shapes(extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(30.dp)),
        ) {
            // Text outside of a Surface would otherwise be black, also on the dark background.
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content)
        }
    }
}
