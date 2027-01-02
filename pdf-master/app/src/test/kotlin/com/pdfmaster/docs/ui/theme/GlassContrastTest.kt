package com.pdfmaster.docs.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.pdfmaster.docs.data.ColorTheme
import com.pdfmaster.docs.data.CustomColors
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Glass must never make text hard to read: every pair is measured on the least favorable ground it can meet, in every theme. */
class GlassContrastTest {
    private val found = sortedMapOf<String, Float>()
    private fun ratio(a: Color, b: Color): Float { val (x, y) = a.luminance() to b.luminance(); return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f) }
    private fun check(what: String, text: Color, ground: Color, least: Float) {
        val r = ratio(text.compositeOver(ground), ground)
        found.merge(what, r, ::minOf)
        if (r < least) problems += "$what: $r, needs $least"
    }
    private val problems = linkedSetOf<String>()

    private fun measure(name: String, t: ThemeColors) {
        val c = t.scheme
        val x = t.extra
        val g = x.glass
        // The backdrop with and without every one of its lights at full strength, and the shade where pages lie.
        val backdrops = listOf(g.base, g.middle, g.baseEnd).flatMap { b -> listOf(b) + g.glows.map { it.color.compositeOver(b) } }.let { l -> l + l.map { x.canvas.compositeOver(it) } }
        for (b in backdrops) {
            val glass = listOf(g.card.sheen, g.card.top, g.card.bottom, g.sheet).map { it.compositeOver(b) }
            val pressed = glass.flatMap { s -> listOf(g.inset.top, g.inset.bottom).map { it.compositeOver(s) } }
            for (ground in listOf(b) + glass) check("$name text", c.onSurface, ground, 7f)
            for (ground in pressed) check("$name text on chips", c.onSurface, ground, 4.5f)
            for (ground in listOf(b) + glass + pressed) {
                check("$name second text", c.onSurfaceVariant, ground, 4.5f)
                check("$name accent", c.primary, ground, 4.5f)
            }
            for (ground in glass) for (k in listOf(0.8f, 1f, 1.25f)) check("$name chosen", c.onPrimaryContainer, x.chosen.copy(alpha = x.chosen.alpha * k).compositeOver(ground), 4.5f)
        }
        // The navigation where no content lies below it.
        for (b in backdrops.take(backdrops.size / 2)) for (f in listOf(g.blurred.top, g.blurred.bottom)) check("$name navigation, chosen, plain", c.onPrimaryContainer, x.chosen.compositeOver(f.compositeOver(b)), 4.5f)
        // Dense glass over the brightest and the darkest page.
        for (page in listOf(Color.White, Color.Black)) for (f in listOf(g.float.sheen, g.float.top, g.float.bottom)) {
            check("$name float", c.onSurface, f.compositeOver(page), 7f)
            check("$name float, second", c.onSurfaceVariant, f.compositeOver(page), 4.5f)
        }
        // The navigation blurs what is below it. A blurred list is never all black or white, but mixes with the backdrop.
        for (page in listOf(Color.White, Color.Black)) for (f in listOf(g.blurred.sheen, g.blurred.top, g.blurred.bottom)) {
            val ground = f.compositeOver(lerp(page, g.base, 0.5f))
            check("$name navigation", c.onSurface, ground, 4.5f)
            check("$name navigation, chosen", c.onPrimaryContainer, x.chosen.compositeOver(ground), 3f)
        }
        for (k in listOf(0f, 0.5f, 1f)) {
            check("$name main button", c.onPrimary, lerp(x.actionStart, x.actionEnd, k), 4.5f)
            check("$name hero", Color.White, lerp(x.heroStart, x.heroEnd, k), 4.5f)
            for (a in listOf(x.create, x.edit, x.manage, x.secure, x.enhance, x.advanced)) check("$name icon", Color.White, lerp(a.light, a.deep, k), 3f)
        }
        for (a in listOf(x.create, x.edit, x.manage, x.secure, x.enhance, x.advanced)) check("$name family", a.ink, a.soft, 4.5f)
        for (s in listOf(c.background, c.surfaceContainerLow, c.surfaceContainerHigh)) { check("$name solid", c.onSurface, s, 7f); check("$name solid, second", c.onSurfaceVariant, s, 4.5f); check("$name solid, accent", c.primary, s, 4.5f) }
        check("$name solid, chosen", c.onPrimaryContainer, c.primaryContainer, 4.5f)
        check("$name notice", c.onSecondaryContainer, c.secondaryContainer, 4.5f)
        // The six families must not look alike. Graphite is calm on purpose.
        val inks = listOf(x.create, x.edit, x.manage, x.secure, x.enhance, x.advanced).map { it.light.hue() }
        for (i in inks.indices) for (j in 0 until i) if (kotlin.math.abs(turn(inks[i].h, inks[j].h)) < 18f) problems += "$name: families $i and $j look alike"
    }

    private fun finish() {
        println(found.entries.joinToString("\n") { (k, v) -> "CONTRAST $k ${"%.1f".format(v)}" })
        assertEquals("", problems.joinToString("\n"))
    }

    @Test fun everyThemeIsReadable() {
        for (t in ColorTheme.entries) for (dark in listOf(false, true)) measure("${t.name} ${if (dark) "dark" else "light"}", themeColors(t, dark))
        for (t in ColorTheme.entries) { val g = themeColors(t, true).extra.glass.glows.first().color; println("LIGHT ${t.name} ${g.alpha}") }
        finish()
    }

    /** Whatever a user picks, text stays readable. */
    @Test fun everyCustomThemeIsReadable() {
        val r = Random(7)
        fun any() = when (r.nextInt(6)) { 0 -> -1; 1 -> 0xFF000000.toInt(); 2 -> 0xFFFFFF00.toInt(); 3 -> 0xFF0000FF.toInt(); else -> r.nextInt() or 0xFF000000.toInt() }
        repeat(150) { n ->
            val u = CustomColors(any(), any(), any(), any(), any(), any(), listOf(0f, 0.5f, 1f, r.nextFloat())[n % 4])
            for (dark in listOf(false, true)) measure("custom ${if (dark) "dark" else "light"}", themeColors(ColorTheme.CUSTOM, dark, u))
        }
        finish()
    }

    /** Prints the finished tokens as the tables of THEME_PALETTE_SPECIFICATION.md. */
    @Test fun tokensForTheDocumentation() {
        fun h(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF) + if (c.alpha < 0.995f) " %d%%".format((c.alpha * 100).roundToInt()) else ""
        for (t in ColorTheme.entries) {
            val sides = listOf(false, true).map { themeColors(t, it) }
            val rows = linkedMapOf<String, (ThemeColors) -> List<Color>>(
                "Background, top to bottom" to { it.extra.glass.run { listOf(base, middle, baseEnd) } },
                "Gradient lights" to { it.extra.glass.glows.map { g -> g.color } },
                "Primary accent" to { listOf(it.scheme.primary) },
                "Secondary accent" to { listOf(it.scheme.secondary) },
                "Text, second text" to { listOf(it.scheme.onSurface, it.scheme.onSurfaceVariant) },
                "Solid surface" to { listOf(it.scheme.surface, it.scheme.surfaceContainerLow) },
                "Card glass: sheen, body, end" to { it.extra.glass.card.run { listOf(sheen, top, bottom) } },
                "Floating glass" to { it.extra.glass.float.run { listOf(sheen, top, bottom) } },
                "Blurred glass" to { it.extra.glass.blurred.run { listOf(sheen, top, bottom) } },
                "Sheet" to { listOf(it.extra.glass.sheet) },
                "Border: lit, middle, shade" to { it.extra.glass.card.run { listOf(lit, mid, shade) } },
                "Shadow" to { listOf(it.extra.glass.card.shadow, it.extra.glass.float.shadow) },
                "Chosen: fill, text" to { listOf(it.extra.chosen, it.scheme.onPrimaryContainer) },
                "Main button, its text" to { listOf(it.extra.actionStart, it.extra.actionEnd, it.scheme.onPrimary) },
                "Hero card" to { listOf(it.extra.heroStart, it.extra.heroEnd) },
                "Create, edit, manage" to { it.extra.run { listOf(create, edit, manage) }.map { a -> a.light } },
                "Security, enhance, advanced" to { it.extra.run { listOf(secure, enhance, advanced) }.map { a -> a.light } },
            )
            println("DOC ### ${t.title}\nDOC \nDOC | Token | Light | Dark |\nDOC |---|---|---|")
            for ((name, get) in rows) println("DOC | $name | ${sides.joinToString(" | ") { s -> get(s).joinToString(" · ", transform = ::h) }} |")
            println("DOC ")
        }
    }

    /** A slider of the custom theme asks for new colors in every frame. */
    @Test fun colorsAreReadyInTime() {
        fun run(n: Int) { repeat(n) { themeColors(ColorTheme.CUSTOM, it % 2 == 0, CustomColors(clear = it / n.toFloat())) } }
        run(200)
        val start = System.nanoTime()
        run(200)
        val each = (System.nanoTime() - start) / 200 / 1e6
        println("DERIVE %.3f ms".format(each))
        assertTrue("$each ms", each < 8)
    }

    @Test fun tonesAreExact() {
        for (h in 0 until 360 step 15) for (t in listOf(20f, 50f, 80f)) {
            val y = Hue(h.toFloat(), 0.15f).tone(t).luminance()
            val want = ((t + 16f) / 116f).let { it * it * it }
            assertTrue("hue $h tone $t: $y, not $want", kotlin.math.abs(y - want) < 0.02f)
        }
    }
}
