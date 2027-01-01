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

/** Spacing scale of the design system. */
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
}

/** Colours that Material's scheme has no role for. */
@Immutable
data class ExtraColors(
    val create: Color,
    val edit: Color,
    val organize: Color,
    val convert: Color,
    val secure: Color,
    val canvas: Color,
    val success: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

private val LightExtra = ExtraColors(
    create = Color(0xFF0F3D8C), edit = Color(0xFFB54708), organize = Color(0xFF0B7285), convert = Color(0xFF6938EF), secure = Color(0xFF3B5168),
    canvas = Color(0xFFDDE4EE), success = Color(0xFF067647), warningContainer = Color(0xFFFEF0C7), onWarningContainer = Color(0xFF6B3A05),
)
private val DarkExtra = ExtraColors(
    create = Color(0xFF8FBCFF), edit = Color(0xFFFDB366), organize = Color(0xFF6FD3E3), convert = Color(0xFFBDA6FF), secure = Color(0xFFB4C4D6),
    canvas = Color(0xFF060B15), success = Color(0xFF5FD9A0), warningContainer = Color(0xFF4A3410), onWarningContainer = Color(0xFFFFDFA3),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0F3D8C), onPrimary = Color.White, primaryContainer = Color(0xFFDCE8FF), onPrimaryContainer = Color(0xFF0A2A61),
    secondary = Color(0xFF0A72B8), onSecondary = Color.White, secondaryContainer = Color(0xFFD5EDFF), onSecondaryContainer = Color(0xFF06395D),
    tertiary = Color(0xFFB54708), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFE6D1), onTertiaryContainer = Color(0xFF5C2400),
    background = Color(0xFFF4F7FB), onBackground = Color(0xFF111A2B), surface = Color(0xFFF4F7FB), onSurface = Color(0xFF111A2B),
    surfaceVariant = Color(0xFFE4EAF3), onSurfaceVariant = Color(0xFF4A5870),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDF2F9), surfaceContainerHighest = Color(0xFFE4EAF3),
    outline = Color(0xFF75839B), outlineVariant = Color(0xFFD3DBE8),
    error = Color(0xFFB42318), onError = Color.White, errorContainer = Color(0xFFFEE4E2), onErrorContainer = Color(0xFF7A150D),
)
private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8FBCFF), onPrimary = Color(0xFF062352), primaryContainer = Color(0xFF1B3F78), onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF6CC3FF), onSecondary = Color(0xFF03304D), secondaryContainer = Color(0xFF114A70), onSecondaryContainer = Color(0xFFD5EDFF),
    tertiary = Color(0xFFFDB366), onTertiary = Color(0xFF4A2000), tertiaryContainer = Color(0xFF6B3208), onTertiaryContainer = Color(0xFFFFE6D1),
    background = Color(0xFF0B1322), onBackground = Color(0xFFE6ECF6), surface = Color(0xFF0B1322), onSurface = Color(0xFFE6ECF6),
    surfaceVariant = Color(0xFF233048), onSurfaceVariant = Color(0xFFADBAD0),
    surfaceContainerLowest = Color(0xFF080E1A), surfaceContainerLow = Color(0xFF121C30), surfaceContainer = Color(0xFF141F35),
    surfaceContainerHigh = Color(0xFF1B2842), surfaceContainerHighest = Color(0xFF233048),
    outline = Color(0xFF8391AA), outlineVariant = Color(0xFF2C3A55),
    error = Color(0xFFFFB4A9), onError = Color(0xFF5F0E07), errorContainer = Color(0xFF7A1D14), onErrorContainer = Color(0xFFFFDAD5),
)

@OptIn(ExperimentalTextApi::class)
private fun manrope(w: Int) = Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private val Brand = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

private fun style(size: Int, line: Int, weight: Int, spacing: Double = 0.0) =
    TextStyle(fontFamily = Brand, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.sp)

private val Type = Typography(
    headlineLarge = style(30, 38, 800, -0.6), headlineMedium = style(26, 33, 800, -0.4), headlineSmall = style(22, 29, 700, -0.3),
    titleLarge = style(20, 27, 700, -0.2), titleMedium = style(16, 23, 700), titleSmall = style(14, 20, 700),
    bodyLarge = style(16, 24, 500), bodyMedium = style(14, 21, 500), bodySmall = style(12, 17, 500, 0.1),
    labelLarge = style(14, 20, 700), labelMedium = style(12, 16, 600, 0.1), labelSmall = style(11, 15, 600, 0.2),
)

private val LocalExtra = staticCompositionLocalOf { LightExtra }

val MaterialTheme.extra: ExtraColors
    @Composable @ReadOnlyComposable get() = LocalExtra.current

@Composable
fun PdfMasterTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtra provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = Type,
            shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp)),
        ) {
            // Text outside of a Surface would otherwise be black, also on the dark background.
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content)
        }
    }
}
