package com.pdfmaster.docs.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.pdfmaster.docs.data.ColorTheme
import com.pdfmaster.docs.data.CustomColors
import java.util.concurrent.ConcurrentHashMap

/*
 * Every theme is described by a few colors, once for light and once for dark. All other tokens are derived from them here,
 * so that a theme can't be incomplete, and text is moved to a tone that stays readable on every glass of the theme.
 */

/** The background of a theme: three colors from top to bottom and the lights above them. */
internal class Ground(val top: Color, val middle: Color, val bottom: Color, val glows: List<Glow>)

/** What is written down for a theme. [clear] is the transparency of its glass, from 0 to 1. */
internal class Seed(val primary: Color, val secondary: Color, val tint: Color, val light: Ground, val dark: Ground, val clear: Float = 0.5f)

/** A finished theme in one appearance. */
@Immutable
class ThemeColors internal constructor(val scheme: ColorScheme, val extra: ExtraColors)

/** The places of the lights: upper right, left, right below, lower left. */
private fun lights(vararg l: Pair<Int, Float>): List<Glow> {
    val at = listOf(Triple(0.96f, 0.02f, 0.78f), Triple(-0.1f, 0.34f, 0.74f), Triple(1.06f, 0.70f, 0.74f), Triple(0.08f, 1.02f, 0.66f))
    return l.mapIndexed { i, (rgb, a) -> Glow(c(rgb).copy(alpha = a), at[i].first, at[i].second, at[i].third) }
}
private fun c(rgb: Int) = Color(0xFF000000.toInt() or rgb)

private val seeds: Map<ColorTheme, Seed> = mapOf(
    ColorTheme.CLASSIC to Seed(
        c(0x1F5FE0), c(0x1E8FE0), c(0xB7CCF5),
        Ground(c(0xFAFBFE), c(0xF2F5FB), c(0xE9EEF7), lights(0xA9C8FF to 0.62f, 0xCDC6FF to 0.46f, 0xAEE0F5 to 0.50f, 0xFFDCC8 to 0.28f)),
        Ground(c(0x0F1A33), c(0x0B1427), c(0x080F1E), lights(0x1F5BD0 to 0.58f, 0x4A35B0 to 0.40f, 0x0F6E8C to 0.40f, 0x2A4FA8 to 0.24f)),
    ),
    ColorTheme.AURORA to Seed(
        c(0x7A4DF3), c(0x4F7BFF), c(0xC9B8FF),
        Ground(c(0xFBF8FF), c(0xF3EEFF), c(0xE8E6FF), lights(0xB79CFF to 0.74f, 0x8DB2FF to 0.60f, 0xF2B5EE to 0.50f, 0xA5D8FF to 0.45f)),
        Ground(c(0x1A1038), c(0x150D30), c(0x0D0A24), lights(0x7B3FF2 to 0.60f, 0x2F62F0 to 0.54f, 0xC23FC0 to 0.34f, 0x2A8BD8 to 0.30f)),
    ),
    ColorTheme.OCEAN to Seed(
        c(0x0878C9), c(0x0FB5C9), c(0xA9DDF5),
        Ground(c(0xF3FBFF), c(0xE6F5FC), c(0xD9EEF8), lights(0x7CCBFF to 0.68f, 0x7FE6E8 to 0.60f, 0x9CB9FF to 0.48f, 0xB5F0E0 to 0.40f)),
        Ground(c(0x06203A), c(0x05182D), c(0x041022), lights(0x0A6FD0 to 0.60f, 0x0BA3B8 to 0.46f, 0x2347B8 to 0.42f, 0x0C8F86 to 0.30f)),
    ),
    ColorTheme.SUNSET to Seed(
        c(0xD6456B), c(0xF07F4F), c(0xFFC9C9),
        Ground(c(0xFFF9F6), c(0xFFF0EC), c(0xFCE4E4), lights(0xFFB59A to 0.68f, 0xFFA8C0 to 0.62f, 0xFFD9A0 to 0.50f, 0xD9B8FF to 0.40f)),
        Ground(c(0x2E1420), c(0x24101C), c(0x180A14), lights(0xD1466A to 0.50f, 0xE0703C to 0.38f, 0x7E3FA8 to 0.40f, 0xB23A5E to 0.28f)),
    ),
    ColorTheme.EMERALD to Seed(
        c(0x0E8F63), c(0x14A3A0), c(0xB4EBD2),
        Ground(c(0xF4FDF8), c(0xE7F8F0), c(0xDAF1E9), lights(0x86E3B8 to 0.68f, 0x8CE0DC to 0.58f, 0xC6EFA0 to 0.40f, 0xA6D8FF to 0.35f)),
        Ground(c(0x06261F), c(0x051D19), c(0x041412), lights(0x0D9A68 to 0.50f, 0x0A8C96 to 0.44f, 0x4C8F2C to 0.24f, 0x0B5F8A to 0.30f)),
    ),
    ColorTheme.ARCTIC to Seed(
        c(0x2E7FB8), c(0x5AB8D6), c(0xDCEFF8),
        Ground(c(0xFBFEFF), c(0xF1F9FD), c(0xE4F1F8), lights(0xB4E2FA to 0.78f, 0xD0DAEA to 0.70f, 0xBFEFF2 to 0.60f, 0xD3D8FB to 0.42f)),
        Ground(c(0x10222F), c(0x0D1B27), c(0x09131C), lights(0x3B8DB8 to 0.44f, 0x7D9DB5 to 0.30f, 0x3FA9B8 to 0.28f, 0x5068A8 to 0.28f)),
        clear = 0.68f,
    ),
    ColorTheme.COSMIC to Seed(
        c(0x4B4FE2), c(0x8A5CF6), c(0xC0C2FF),
        Ground(c(0xF8F8FF), c(0xEFEFFE), c(0xE3E4FB), lights(0xA3A8FF to 0.70f, 0xC3A6FF to 0.58f, 0x93C0FF to 0.50f, 0xE4B8F5 to 0.35f)),
        Ground(c(0x0E0E34), c(0x0A0B29), c(0x06071A), lights(0x3A3FE0 to 0.58f, 0x7A3FE0 to 0.42f, 0x1B57C0 to 0.40f, 0xA03FB8 to 0.22f)),
    ),
    ColorTheme.GRAPHITE to Seed(
        c(0x4E5866), c(0x7D8795), c(0xD8DCE2),
        Ground(c(0xFAFAFB), c(0xF1F2F4), c(0xE5E7EB), lights(0xCDD3DC to 0.80f, 0xE3DFDA to 0.70f, 0xC0C8D3 to 0.52f, 0xDAD6DE to 0.40f)),
        Ground(c(0x1E2024), c(0x17191C), c(0x101113), lights(0x525963 to 0.56f, 0x5B554F to 0.34f, 0x3C4452 to 0.50f, 0x45424C to 0.34f)),
    ),
)

/** The custom theme takes hues from the user and keeps lightness and strength in the range where the glass works. */
private fun seedOf(u: CustomColors): Seed {
    val ground = Color(u.background).hue()
    fun glows(t: Float, max: Float, vararg a: Float) = listOf(u.glowA, u.glowB, u.secondary, u.primary).mapIndexed { i, v -> Color(v).hue().strength(max).tone(t).toArgb() to a[i] }.toTypedArray()
    return Seed(
        Color(u.primary), Color(u.secondary), Color(u.tint),
        ground.strength(0.03f).let { Ground(it.tone(98.5f), it.tone(96f), it.tone(92.5f), lights(*glows(80f, 0.13f, 0.68f, 0.58f, 0.44f, 0.34f))) },
        ground.strength(0.06f).let { Ground(it.tone(10f), it.tone(7.5f), it.tone(4.5f), lights(*glows(42f, 0.2f, 0.54f, 0.46f, 0.34f, 0.26f))) },
        u.clear.coerceIn(0f, 1f),
    )
}

private val finished = ConcurrentHashMap<Pair<ColorTheme, Boolean>, ThemeColors>()

/** The tokens of a theme. Built-in themes are derived once. */
fun themeColors(theme: ColorTheme, dark: Boolean, custom: CustomColors = CustomColors()): ThemeColors =
    if (theme == ColorTheme.CUSTOM) derive(seedOf(custom), dark) else finished.getOrPut(theme to dark) { derive(seeds.getValue(theme), dark) }

// -------------------------------------------------------------------- glass

private fun glassOf(s: Seed, dark: Boolean): GlassColors {
    val k = s.clear
    val tint = s.tint.hue()
    val g = if (dark) s.dark else s.light
    val none = Color.Transparent
    return if (!dark) {
        // White with a breath of the theme. What lies behind gives it its color.
        val body = lerp(Color.White, tint.tone(90f), 0.18f)
        val edge = tint.strength(0.06f)
        GlassColors(
            card = GlassTint(Color.White.copy(alpha = 0.94f - 0.24f * k), body.copy(alpha = 0.78f - 0.36f * k), body.copy(alpha = 0.60f - 0.36f * k), Color.White, Color.White.copy(alpha = 0.55f), edge.tone(62f, 0.24f), edge.tone(30f, 0.11f)),
            float = GlassTint(Color.White.copy(alpha = 0.97f), body.copy(alpha = 0.94f - 0.07f * k), body.copy(alpha = 0.91f - 0.09f * k), Color.White, Color.White.copy(alpha = 0.8f), edge.tone(62f, 0.34f), edge.tone(28f, 0.20f)),
            blurred = GlassTint(Color.White.copy(alpha = 0.86f - 0.2f * k), body.copy(alpha = 0.74f - 0.24f * k), body.copy(alpha = 0.62f - 0.24f * k), Color.White, Color.White.copy(alpha = 0.6f), edge.tone(62f, 0.3f), edge.tone(28f, 0.20f)),
            inset = GlassTint(edge.tone(45f, 0.085f), edge.tone(45f, 0.07f), edge.tone(50f, 0.05f), edge.tone(40f, 0.12f), edge.tone(45f, 0.08f), Color.White.copy(alpha = 0.75f), none),
            sheet = body.copy(alpha = 0.84f - 0.26f * k), base = g.top, middle = g.middle, baseEnd = g.bottom, glows = g.glows,
        )
    } else {
        val body = tint.strength(0.075f)
        val deep = tint.strength(0.05f).let { it.copy(c = it.c * 0.7f) }
        GlassColors(
            card = GlassTint(body.tone(86f, 0.20f - 0.07f * k), body.tone(78f, 0.16f - 0.09f * k), body.tone(72f, 0.12f - 0.08f * k), body.tone(94f, 0.44f), body.tone(88f, 0.13f), body.tone(80f, 0.09f), Color.Black.copy(alpha = 0.22f)),
            float = GlassTint(deep.tone(27f, 0.96f), deep.tone(21f, 0.95f - 0.07f * k), deep.tone(15f, 0.94f - 0.07f * k), body.tone(95f, 0.46f), body.tone(88f, 0.15f), body.tone(85f, 0.2f), Color.Black.copy(alpha = 0.42f)),
            blurred = GlassTint(deep.tone(32f, 0.74f - 0.2f * k), deep.tone(22f, 0.74f - 0.22f * k), deep.tone(14f, 0.68f - 0.22f * k), body.tone(95f, 0.46f), body.tone(88f, 0.15f), body.tone(85f, 0.2f), Color.Black.copy(alpha = 0.42f)),
            inset = GlassTint(body.tone(78f, 0.07f), body.tone(78f, 0.07f), body.tone(78f, 0.11f), body.tone(80f, 0.10f), body.tone(80f, 0.15f), body.tone(84f, 0.26f), none),
            sheet = deep.tone(14f, 0.86f - 0.24f * k), base = g.top, middle = g.middle, baseEnd = g.bottom, glows = g.glows,
        )
    }
}

/** The backdrop with each of its lights, and the glass that lies on it. */
private fun GlassColors.plain(canvas: Color): List<Color> {
    val b = listOf(base, middle, baseEnd).let { l -> l + l.flatMap { x -> glows.map { it.color.on(x) } } }
    val below = b + b.map { canvas.on(it) }
    return below + below.flatMap { x -> listOf(card.sheen, card.top, card.bottom, sheet).map { it.on(x) } }
}

/** Everything that text of this theme can stand on: also parts pressed into the glass, and dense glass over a page. */
private fun GlassColors.grounds(canvas: Color): List<Color> = plain(canvas).let { l ->
    l + l.flatMap { x -> listOf(inset.top, inset.bottom).map { it.on(x) } } + listOf(Color.White, Color.Black).flatMap { p -> listOf(float.sheen, float.top, float.bottom).map { it.on(p) } }
}

// -------------------------------------------------------------------- derived tokens

private val families = listOf(Hue(262f, 0.19f), Hue(52f, 0.16f), Hue(205f, 0.11f), Hue(155f, 0.13f), Hue(292f, 0.21f), Hue(355f, 0.19f))

/**
 * Six colors that belong together and stay apart. The first family takes the color of the theme; the family that had a
 * similar one takes over the blue.
 */
private fun palette(primary: Hue, dark: Boolean): List<Accent> {
    val near = families.indices.minBy { kotlin.math.abs(turn(families[it].h, primary.h)) }
    val calm = (primary.c / 0.15f).coerceIn(0.45f, 1f)
    val vivid = primary.c > 0.05f
    return families.mapIndexed { i, own ->
        val h = when {
            !vivid -> own
            i == 0 -> primary.copy(c = primary.c.coerceIn(0.11f, 0.21f))
            i == near -> families[0].apart(primary.h)
            else -> own.towards(primary.h, 8f).apart(primary.h)
        }.let { it.copy(c = it.c * calm) }
        Accent(
            ink = if (dark) h.strength(0.13f).tone(82f) else h.tone(37f), soft = if (dark) h.strength(0.06f).tone(21f) else h.strength(0.035f).tone(94f),
            light = h.tone(58f), deep = h.tone(40f),
        )
    }
}

private fun derive(s: Seed, dark: Boolean): ThemeColors {
    val p = s.primary.hue()
    val q = s.secondary.hue()
    val n = p.strength(0.02f)
    val canvas = if (dark) n.tone(3f, 0.34f) else n.strength(0.03f).tone(62f, 0.20f)
    val darker = !dark
    // The lights become calmer until text is clear even in the middle of them.
    val best = n.strength(0.01f).tone(if (dark) 97f else 6f)
    var glass = glassOf(s, dark)
    while (Grounds(glass.plain(canvas)).contrast(best) < 7.1f || Grounds(glass.grounds(canvas)).contrast(best) < 5.2f) glass = glass.copy(glows = glass.glows.map { it.copy(color = it.color.copy(alpha = it.color.alpha * 0.95f)) })
    val grounds = Grounds(glass.grounds(canvas))
    val plain = glass.plain(canvas)
    val text = n.strength(if (dark) 0.012f else 0.03f).readable(if (dark) 94f else 10f, Grounds(plain), 7f, darker)
    val quiet = n.strength(if (dark) 0.022f else 0.035f).readable(if (dark) 77f else 37f, grounds, 4.5f, darker)
    val primary = p.strength(if (dark) 0.14f else 0.24f).readable(if (dark) 77f else 40f, grounds, 4.5f, darker)
    val secondary = q.strength(if (dark) 0.13f else 0.2f).readable(if (dark) 80f else 40f, grounds, 4.5f, darker)
    // Chosen parts: a breath of the accent over the glass, with text that is readable on it.
    val chosen = if (dark) p.strength(0.17f).tone(62f, 0.28f) else p.tone(55f, 0.17f)
    val onChosen = p.strength(if (dark) 0.05f else 0.2f).readable(if (dark) 92f else 30f, Grounds(plain.map { chosen.copy(alpha = chosen.alpha * 1.25f).on(it) }), 4.5f, darker)
    val on = if (dark) p.strength(0.1f).tone(14f) else Color.White
    val family = palette(p, dark)
    fun m(t: Float) = n.tone(t)
    val scheme = if (!dark) lightColorScheme(
        primary = primary, onPrimary = on, primaryContainer = p.strength(0.05f).tone(91f), onPrimaryContainer = onChosen,
        secondary = secondary, onSecondary = Color.White, secondaryContainer = q.strength(0.035f).tone(94f), onSecondaryContainer = q.strength(0.1f).tone(24f),
        tertiary = family[1].ink, onTertiary = Color.White, tertiaryContainer = family[1].soft, onTertiaryContainer = Hue(52f, 0.1f).tone(22f),
        background = m(97.5f), onBackground = text, surface = m(97.5f), onSurface = text, surfaceVariant = m(93f), onSurfaceVariant = quiet,
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White, surfaceContainerHigh = m(95f), surfaceContainerHighest = m(93f),
        outline = m(53f), outlineVariant = m(89f), inverseSurface = m(14f), inverseOnSurface = m(96f), inversePrimary = p.strength(0.13f).tone(77f),
        error = Color(0xFFB42318), onError = Color.White, errorContainer = Color(0xFFFEE4E2), onErrorContainer = Color(0xFF7A150D),
    ) else darkColorScheme(
        primary = primary, onPrimary = on, primaryContainer = p.strength(0.11f).tone(29f), onPrimaryContainer = onChosen,
        secondary = secondary, onSecondary = q.strength(0.08f).tone(18f), secondaryContainer = q.strength(0.07f).tone(26f), onSecondaryContainer = q.strength(0.04f).tone(93f),
        tertiary = family[1].ink, onTertiary = Hue(52f, 0.08f).tone(18f), tertiaryContainer = family[1].soft, onTertiaryContainer = Hue(52f, 0.05f).tone(92f),
        background = m(7f), onBackground = text, surface = m(7f), onSurface = text, surfaceVariant = m(22f), onSurfaceVariant = quiet,
        surfaceContainerLowest = m(5f), surfaceContainerLow = m(12f), surfaceContainer = m(14f), surfaceContainerHigh = m(18f), surfaceContainerHighest = m(22f),
        outline = m(61f), outlineVariant = m(25f), inverseSurface = m(93f), inverseOnSurface = m(14f), inversePrimary = p.tone(38f),
        error = Color(0xFFFFB4A9), onError = Color(0xFF5F0E07), errorContainer = Color(0xFF6E1D15), onErrorContainer = Color(0xFFFFDAD5),
    )
    val lean = p.towards(q.h, 14f)
    return ThemeColors(
        scheme,
        ExtraColors(
            create = family[0], edit = family[1], manage = family[2], secure = family[3], enhance = family[4], advanced = family[5],
            canvas = canvas, heroStart = p.tone(if (dark) 42f else 47.5f), heroEnd = p.towards(q.h, 60f).let { if (it.h in 24f..110f && p.h !in 24f..110f) it.copy(h = if (turn(p.h, it.h) > 0) 24f else 111f, c = minOf(it.c, 0.17f)) else it }.tone(if (dark) 31f else 41f),
            star = if (dark) Color(0xFFFFC24D) else Color(0xFFB86E00),
            success = if (dark) Color(0xFF5FD9A0) else Color(0xFF056B40), successContainer = if (dark) Color(0xFF12402C) else Color(0xFFDDF6E8),
            warning = if (dark) Color(0xFFFFC978) else Color(0xFF8A4A08), warningContainer = if (dark) Color(0xFF4A3410) else Color(0xFFFEF0C7), onWarningContainer = if (dark) Color(0xFFFFDFA3) else Color(0xFF6B3A05),
            glass = glass, chosen = chosen,
            actionStart = if (dark) lean.strength(0.13f).tone(85f) else lean.tone(48f), actionEnd = if (dark) p.strength(0.15f).tone(74f) else p.tone(38f), dark = dark,
        ),
    )
}
