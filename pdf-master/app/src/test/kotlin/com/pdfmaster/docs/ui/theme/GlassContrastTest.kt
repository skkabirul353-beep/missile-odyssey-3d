package com.pdfmaster.docs.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Glass must never make text hard to read: every pair is measured on the least favourable ground it can meet. */
class GlassContrastTest {
    private fun ratio(a: Color, b: Color): Float { val (x, y) = a.luminance() to b.luminance(); return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f) }
    private fun check(what: String, text: Color, ground: Color, least: Float) {
        val r = ratio(text.compositeOver(ground), ground)
        assertTrue("$what: $r", r >= least)
    }

    private fun theme(name: String, c: ColorScheme, x: ExtraColors) {
        val g = x.glass
        // The backdrop with and without every one of its lights at full strength.
        val backdrops = listOf(g.base, g.baseEnd).flatMap { b -> listOf(b) + g.glows.map { it.color.compositeOver(b) } }
        for (b in backdrops) for (ground in listOf(b, x.canvas.compositeOver(b), g.sheet.compositeOver(b), g.card.top.compositeOver(b), g.card.bottom.compositeOver(b), g.inset.top.compositeOver(g.card.bottom.compositeOver(b)), g.inset.bottom.compositeOver(g.sheet.compositeOver(b)))) {
            check("$name text", c.onSurface, ground, 7f)
            check("$name second text", c.onSurfaceVariant, ground, 4.5f)
            check("$name link", c.primary, ground, 4.5f)
        }
        // Dense glass over the brightest and the darkest page.
        for (page in listOf(Color.White, Color.Black)) for (f in listOf(g.float.top, g.float.bottom)) {
            check("$name float", c.onSurface, f.compositeOver(page), 7f)
            check("$name float, second", c.onSurfaceVariant, f.compositeOver(page), 4.5f)
        }
        // The navigation blurs what is below it. A blurred list is never all black or white, but mixes with the backdrop.
        for (page in listOf(Color.White, Color.Black)) for (f in listOf(g.blurred.top, g.blurred.bottom)) {
            val ground = f.compositeOver(lerp(page, g.base, 0.35f))
            check("$name navigation", c.onSurface.copy(alpha = 0.82f), ground, 4.5f)
            check("$name navigation, chosen", c.primary, c.primary.copy(alpha = if (x.dark) 0.20f else 0.12f).compositeOver(ground), 3f)
        }
        for (k in listOf(0f, 0.5f, 1f)) {
            check("$name main button", c.onPrimary, lerp(x.actionStart, x.actionEnd, k), 4.5f)
            check("$name hero", Color.White, lerp(x.heroStart, x.heroEnd, k), 4.5f)
            for (a in listOf(x.create, x.edit, x.manage, x.secure, x.enhance, x.advanced)) check("$name icon", Color.White, lerp(a.light, a.deep, k), 3f)
        }
    }

    @Test fun lightGlassIsReadable() = theme("light", LightScheme, LightExtra)
    @Test fun darkGlassIsReadable() = theme("dark", DarkScheme, DarkExtra)
}
