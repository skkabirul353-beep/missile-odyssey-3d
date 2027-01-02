package com.pdfmaster.core.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Serializable
enum class FontChoice(val label: String) { SANS("Sans"), SERIF("Serif"), MONO("Mono"), CASUAL("Casual"), CURSIVE("Cursive") }

@Serializable
enum class ShapeKind { RECTANGLE, ELLIPSE, LINE, ARROW }

@Serializable
enum class MarkupKind { HIGHLIGHT, UNDERLINE, STRIKE }

/**
 * Something drawn on top of a page. Coordinates are points on the page as displayed (top-left origin).
 * Colours are ARGB, so opacity is part of the colour.
 */
@Serializable
sealed interface OverlayElement {
    val id: String
}

@Serializable
@SerialName("text")
data class TextElement(
    override val id: String,
    val text: String,
    val x: Float,
    val y: Float,
    /** Wrap width. */
    val width: Float,
    val fontSize: Float = 16f,
    val color: Int = 0xFF101828.toInt(),
    val font: FontChoice = FontChoice.SANS,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val align: HAlign = HAlign.START,
    val rotation: Float = 0f,
) : OverlayElement

@Serializable
@SerialName("ink")
data class InkElement(
    override val id: String,
    val points: List<PointPt>,
    val color: Int,
    val strokeWidth: Float,
) : OverlayElement

@Serializable
@SerialName("shape")
data class ShapeElement(
    override val id: String,
    val kind: ShapeKind,
    val start: PointPt,
    val end: PointPt,
    val color: Int,
    val strokeWidth: Float,
) : OverlayElement

@Serializable
@SerialName("markup")
data class MarkupElement(
    override val id: String,
    val kind: MarkupKind,
    val rects: List<RectPt>,
    val color: Int,
) : OverlayElement

@Serializable
@SerialName("image")
data class ImageElement(
    override val id: String,
    /** Absolute path of an app-private copy of the picture. */
    val path: String,
    val rect: RectPt,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val signature: Boolean = false,
) : OverlayElement

/** Saved as a real PDF text annotation (sticky note), not drawn into the page. */
@Serializable
@SerialName("note")
data class NoteElement(
    override val id: String,
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int = 0xFFFFC53D.toInt(),
) : OverlayElement {
    companion object {
        const val SIZE = 22f
    }
}

/** Editing operations shared by the annotation editor. [textHeight] supplies the laid-out height of a text element. */
object OverlayOps {
    fun bounds(e: OverlayElement, textHeight: (TextElement) -> Float): RectPt = when (e) {
        is TextElement -> RectPt.ofSize(e.x, e.y, e.width, textHeight(e))
        is InkElement -> bounds(e.points).inset(-e.strokeWidth / 2)
        is ShapeElement -> RectPt.bounding(e.start, e.end)
        is MarkupElement -> e.rects.reduce { a, b -> a.union(b) }
        is ImageElement -> e.rect
        is NoteElement -> RectPt.ofSize(e.x, e.y, NoteElement.SIZE, NoteElement.SIZE)
    }

    fun rotationOf(e: OverlayElement): Float = when (e) {
        is TextElement -> e.rotation
        is ImageElement -> e.rotation
        else -> 0f
    }

    /** Pictures have no colour of their own. */
    fun colorOf(e: OverlayElement): Int? = when (e) {
        is TextElement -> e.color
        is InkElement -> e.color
        is ShapeElement -> e.color
        is MarkupElement -> e.color
        is NoteElement -> e.color
        is ImageElement -> null
    }

    fun withColor(e: OverlayElement, color: Int): OverlayElement = when (e) {
        is TextElement -> e.copy(color = color)
        is InkElement -> e.copy(color = color)
        is ShapeElement -> e.copy(color = color)
        is MarkupElement -> e.copy(color = color)
        is NoteElement -> e.copy(color = color)
        is ImageElement -> e
    }

    /** The same brightness without the colour. Opacity stays. */
    fun gray(color: Int): Int {
        val v = (0.30f * ((color shr 16) and 0xFF) + 0.59f * ((color shr 8) and 0xFF) + 0.11f * (color and 0xFF) + 0.5f).toInt().coerceIn(0, 255)
        return (color and 0xFF000000.toInt()) or (v shl 16) or (v shl 8) or v
    }

    private fun bounds(p: List<PointPt>) = RectPt(p.minOf { it.x }, p.minOf { it.y }, p.maxOf { it.x }, p.maxOf { it.y })

    fun translate(e: OverlayElement, dx: Float, dy: Float): OverlayElement = when (e) {
        is TextElement -> e.copy(x = e.x + dx, y = e.y + dy)
        is InkElement -> e.copy(points = e.points.map { PointPt(it.x + dx, it.y + dy) })
        is ShapeElement -> e.copy(
            start = PointPt(e.start.x + dx, e.start.y + dy),
            end = PointPt(e.end.x + dx, e.end.y + dy),
        )
        is MarkupElement -> e.copy(rects = e.rects.map { it.offset(dx, dy) })
        is ImageElement -> e.copy(rect = e.rect.offset(dx, dy))
        is NoteElement -> e.copy(x = e.x + dx, y = e.y + dy)
    }

    /** Resizes around the top-left corner. Images keep their aspect ratio. */
    fun resize(e: OverlayElement, dx: Float, dy: Float): OverlayElement = when (e) {
        is TextElement -> e.copy(width = max(24f, e.width + dx))
        is ImageElement -> {
            val ratio = e.rect.height / e.rect.width
            val w = max(12f, e.rect.width + if (abs(dx) * ratio >= abs(dy)) dx else dy / ratio)
            e.copy(rect = RectPt.ofSize(e.rect.left, e.rect.top, w, w * ratio))
        }
        is ShapeElement -> e.copy(end = PointPt(e.end.x + dx, e.end.y + dy))
        else -> e
    }

    fun rotate(e: OverlayElement, degrees: Float): OverlayElement {
        val n = ((degrees % 360f) + 360f) % 360f
        return when (e) {
            is TextElement -> e.copy(rotation = n)
            is ImageElement -> e.copy(rotation = n)
            else -> e
        }
    }

    fun hit(e: OverlayElement, x: Float, y: Float, slop: Float, textHeight: (TextElement) -> Float): Boolean {
        val b = bounds(e, textHeight)
        val (px, py) = unrotate(x, y, b, rotationOf(e))
        return when (e) {
            is InkElement -> e.points.zipWithNext().any { (a, c) -> segmentDistance(px, py, a, c) <= slop + e.strokeWidth / 2 } ||
                e.points.size == 1 && hypot(px - e.points[0].x, py - e.points[0].y) <= slop + e.strokeWidth
            is ShapeElement -> when (e.kind) {
                ShapeKind.LINE, ShapeKind.ARROW -> segmentDistance(px, py, e.start, e.end) <= slop + e.strokeWidth / 2
                else -> b.inset(-slop).contains(px, py) &&
                    !(b.width > 2 * slop && b.height > 2 * slop && b.inset(slop + e.strokeWidth).contains(px, py))
            }
            is MarkupElement -> e.rects.any { it.inset(-slop / 3).contains(px, py) }
            else -> b.inset(-slop / 2).contains(px, py)
        }
    }

    /** Converts a touch point into the element's own unrotated coordinates. */
    fun unrotate(x: Float, y: Float, b: RectPt, degrees: Float): Pair<Float, Float> {
        if (degrees == 0f) return x to y
        val r = Math.toRadians(-degrees.toDouble())
        val dx = x - b.centerX
        val dy = y - b.centerY
        return (b.centerX + dx * cos(r) - dy * sin(r)).toFloat() to (b.centerY + dx * sin(r) + dy * cos(r)).toFloat()
    }

    private fun segmentDistance(px: Float, py: Float, a: PointPt, b: PointPt): Float {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val len2 = vx * vx + vy * vy
        val t = if (len2 == 0f) 0f else (((px - a.x) * vx + (py - a.y) * vy) / len2).coerceIn(0f, 1f)
        return hypot(px - (a.x + t * vx), py - (a.y + t * vy))
    }

    /** Drops points that add no visible detail, which keeps saved projects and exported files small. */
    fun simplify(points: List<PointPt>, tolerance: Float = 0.35f): List<PointPt> {
        if (points.size < 3) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.size - 1] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.size - 1)
        while (stack.isNotEmpty()) {
            val (s, e) = stack.removeLast()
            var best = tolerance
            var index = -1
            for (i in s + 1 until e) {
                val d = segmentDistance(points[i].x, points[i].y, points[s], points[e])
                if (d > best) {
                    best = d
                    index = i
                }
            }
            if (index > 0) {
                keep[index] = true
                stack.addLast(s to index)
                stack.addLast(index to e)
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }
}

// ---------------------------------------------------------------- stamps

@Serializable
enum class Anchor(val h: HAlign, val v: VAlign) {
    TOP_LEFT(HAlign.START, VAlign.TOP), TOP_CENTER(HAlign.CENTER, VAlign.TOP), TOP_RIGHT(HAlign.END, VAlign.TOP),
    MIDDLE_LEFT(HAlign.START, VAlign.CENTER), CENTER(HAlign.CENTER, VAlign.CENTER), MIDDLE_RIGHT(HAlign.END, VAlign.CENTER),
    BOTTOM_LEFT(HAlign.START, VAlign.BOTTOM), BOTTOM_CENTER(HAlign.CENTER, VAlign.BOTTOM), BOTTOM_RIGHT(HAlign.END, VAlign.BOTTOM),
}

@Serializable
data class WatermarkSettings(
    val text: String = "CONFIDENTIAL",
    /** When set, this picture is used instead of [text]. */
    val imagePath: String? = null,
    val opacity: Float = 0.2f,
    val fontSize: Float = 56f,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val font: FontChoice = FontChoice.SANS,
    val color: Int = 0xFFB42318.toInt(),
    val rotation: Float = 315f,
    val anchor: Anchor = Anchor.CENTER,
    /** Picture width as a fraction of the page width. */
    val imageScale: Float = 0.4f,
    val behindContent: Boolean = false,
)

@Serializable
data class PageNumberSettings(
    val start: Int = 1,
    val anchor: Anchor = Anchor.BOTTOM_CENTER,
    val fontSize: Float = 11f,
    val color: Int = 0xFF344054.toInt(),
    val prefix: String = "",
    val suffix: String = "",
    val margin: Float = 24f,
)

@Serializable
data class HeaderFooterSettings(
    val header: String = "",
    val footer: String = "",
    val headerAlign: HAlign = HAlign.CENTER,
    val footerAlign: HAlign = HAlign.CENTER,
    val fontSize: Float = 10f,
    val color: Int = 0xFF344054.toInt(),
    val margin: Float = 24f,
)

object StampText {
    const val PAGE = "{page}"
    const val TOTAL = "{total}"
    const val DATE = "{date}"

    fun expand(template: String, page: Int, total: Int, date: String): String =
        template.replace(PAGE, page.toString()).replace(TOTAL, total.toString()).replace(DATE, date)

    fun pageNumber(s: PageNumberSettings, position: Int): String = "${s.prefix}${s.start + position}${s.suffix}"

    /** Top-left corner for a box of [w]×[h] anchored on a page. */
    fun anchored(page: SizePt, w: Float, h: Float, anchor: Anchor, margin: Float): PointPt {
        val x = when (anchor.h) {
            HAlign.START -> margin
            HAlign.CENTER -> (page.width - w) / 2
            HAlign.END -> page.width - margin - w
        }
        val y = when (anchor.v) {
            VAlign.TOP -> margin
            VAlign.CENTER -> (page.height - h) / 2
            VAlign.BOTTOM -> page.height - margin - h
        }
        return PointPt(x, y)
    }

    /** Size of a [w]×[h] box's bounding box after rotation. */
    fun rotatedBounds(w: Float, h: Float, degrees: Float): SizePt {
        val r = Math.toRadians(degrees.toDouble())
        val c = abs(cos(r)).toFloat()
        val s = abs(sin(r)).toFloat()
        return SizePt(w * c + h * s, w * s + h * c)
    }

    internal fun clampUnit(v: Float) = min(1f, max(0f, v))
}
