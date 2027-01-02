package com.pdfmaster.docs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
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
import com.pdfmaster.docs.data.Look
import com.pdfmaster.docs.data.ThemeMode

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
    /** Lies over glass where something is chosen. Text on it is `onPrimaryContainer`. */
    val chosen: Color,
    /** Ends of the gradient on main buttons and selected options. */
    val actionStart: Color,
    val actionEnd: Color,
    val dark: Boolean,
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

private val LocalExtra = staticCompositionLocalOf<ExtraColors> { error("PdfMasterTheme is missing") }

val MaterialTheme.extra: ExtraColors
    @Composable @ReadOnlyComposable get() = LocalExtra.current

/** Whether a look is dark at this moment. */
@Composable
fun Look.isDark(): Boolean = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }

/** The one place where colors, type, shapes and glass come from. Can be nested to show another look in a part of the screen. */
@Composable
fun PdfMasterTheme(look: Look = Look(), dark: Boolean = look.isDark(), content: @Composable () -> Unit) {
    val colors = remember(look.theme, look.custom, dark) { themeColors(look.theme, dark, look.custom) }
    val level = rememberGlassLevel(look.solid)
    CompositionLocalProvider(LocalExtra provides colors.extra, LocalGlass provides level, LocalBackdrop provides rememberBackdrop(colors.extra.glass, level)) {
        MaterialTheme(
            colorScheme = colors.scheme,
            typography = Type,
            shapes = Shapes(extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(30.dp)),
        ) {
            // Text outside of a Surface would otherwise be black, also on the dark background.
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content)
        }
    }
}
