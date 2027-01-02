package com.pdfmaster.docs.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/*
 * Colors by hue, strength and tone. Hue and strength follow OKLCH, where a hue keeps its character when it gets lighter.
 * The tone is the perceived lightness from 0 to 100. It alone decides the contrast, so palettes can be built to a contrast.
 */

/** Hue in degrees and strength, from 0 to about 0.3. */
internal data class Hue(val h: Float, val c: Float) {
    fun strength(max: Float) = copy(c = minOf(c, max))
}

private fun linear(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
private fun gamma(v: Float) = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1 / 2.4f) - 0.055f

internal fun Color.hue(): Hue {
    val r = linear(red); val g = linear(green); val b = linear(blue)
    val l = cbrt(0.41222146f * r + 0.53633255f * g + 0.051445995f * b)
    val m = cbrt(0.2119035f * r + 0.6806995f * g + 0.10739696f * b)
    val s = cbrt(0.08830246f * r + 0.28171885f * g + 0.6299787f * b)
    val x = 1.9779985f * l - 2.4285922f * m + 0.4505937f * s
    val y = 0.025904037f * l + 0.78277177f * m - 0.80867577f * s
    return Hue((Math.toDegrees(atan2(y, x).toDouble()).toFloat() + 360f) % 360f, hypot(x, y))
}

private fun rgb(l: Float, a: Float, b: Float): FloatArray {
    val p = (l + 0.39633778f * a + 0.21580376f * b).let { it * it * it }
    val q = (l - 0.10556135f * a - 0.06385417f * b).let { it * it * it }
    val s = (l - 0.08948418f * a - 1.2914855f * b).let { it * it * it }
    return floatArrayOf(4.0767417f * p - 3.3077116f * q + 0.23096994f * s, -1.268438f * p + 2.6097574f * q - 0.34131938f * s, -0.0041960863f * p - 0.7034186f * q + 1.7076147f * s)
}

/** The color of this hue at a [tone]. What a screen can't show becomes weaker, never lighter or darker. */
internal fun Hue.tone(tone: Float, alpha: Float = 1f): Color {
    val t = tone.coerceIn(0f, 100f)
    val y = if (t > 8f) ((t + 16f) / 116f).pow(3) else t / 903.3f
    val u = cos(Math.toRadians(h.toDouble())).toFloat()
    val v = sin(Math.toRadians(h.toDouble())).toFloat()
    var strength = c
    while (true) {
        var lo = 0f
        var hi = 1f
        repeat(16) {
            val mid = (lo + hi) / 2
            val (r, g, b) = rgb(mid, strength * u, strength * v)
            if (0.2126f * r + 0.7152f * g + 0.0722f * b < y) lo = mid else hi = mid
        }
        val out = rgb((lo + hi) / 2, strength * u, strength * v)
        if (strength < 0.004f || out.all { it in -0.002f..1.002f }) return Color(gamma(out[0].coerceIn(0f, 1f)), gamma(out[1].coerceIn(0f, 1f)), gamma(out[2].coerceIn(0f, 1f)), alpha)
        strength *= 0.92f
    }
}

/** Shortest way from one hue to another, in degrees. */
internal fun turn(from: Float, to: Float) = ((to - from + 540f) % 360f) - 180f
internal fun Hue.towards(to: Float, by: Float) = turn(h, to).let { d -> copy(h = (h + d.coerceIn(-by, by) + 360f) % 360f) }

/** Moves a hue away until it can't be mistaken for another one. */
internal fun Hue.apart(from: Float, least: Float = 26f) = turn(from, h).let { d -> if (kotlin.math.abs(d) >= least) this else copy(h = (from + (if (d < 0) -least else least) + 360f) % 360f) }


/** The darkest and the lightest of some grounds. Contrast depends on nothing else. */
internal class Grounds(colors: List<Color>) {
    private val dark = colors.minOf { it.luminance() }
    private val light = colors.maxOf { it.luminance() }
    fun contrast(c: Color): Float {
        val y = c.luminance() + 0.05f
        return minOf(maxOf(y, dark + 0.05f) / minOf(y, dark + 0.05f), maxOf(y, light + 0.05f) / minOf(y, light + 0.05f))
    }
}

/** The color of this hue that is closest to [start] and still reaches the contrast [least] on all [grounds]. */
internal fun Hue.readable(start: Float, grounds: Grounds, least: Float, darker: Boolean): Color {
    var t = start
    while (true) {
        val c = tone(t)
        if (t <= 0f || t >= 100f || grounds.contrast(c) >= least) return c
        t += if (darker) -1f else 1f
    }
}

internal fun Color.on(ground: Color) = compositeOver(ground)
