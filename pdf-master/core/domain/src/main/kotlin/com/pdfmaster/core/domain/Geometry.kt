package com.pdfmaster.core.domain

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

/** PostScript points (1/72 inch). Unless stated otherwise, origin is top-left and y grows downwards. */
@Serializable
data class SizePt(val width: Float, val height: Float) {
    val isLandscape: Boolean get() = width > height
    fun rotated(degrees: Int): SizePt = if (normalizeRotation(degrees) % 180 == 0) this else SizePt(height, width)
}

@Serializable
data class PointPt(val x: Float, val y: Float)

@Serializable
data class RectPt(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
    fun inset(d: Float): RectPt = RectPt(left + d, top + d, right - d, bottom - d)
    fun offset(dx: Float, dy: Float): RectPt = RectPt(left + dx, top + dy, right + dx, bottom + dy)
    fun union(o: RectPt): RectPt = RectPt(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))

    companion object {
        fun ofSize(x: Float, y: Float, w: Float, h: Float) = RectPt(x, y, x + w, y + h)
        fun bounding(a: PointPt, b: PointPt) = RectPt(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))
    }
}

@Serializable
data class Margins(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f) {
    companion object {
        fun all(v: Float) = Margins(v, v, v, v)
    }
}

fun normalizeRotation(degrees: Int): Int = ((degrees % 360) + 360) % 360

object Units {
    const val POINTS_PER_INCH = 72f
    const val MM_PER_INCH = 25.4f
    fun mmToPt(mm: Float): Float = mm / MM_PER_INCH * POINTS_PER_INCH
    fun ptToMm(pt: Float): Float = pt / POINTS_PER_INCH * MM_PER_INCH
}

@Serializable
enum class Orientation { PORTRAIT, LANDSCAPE }

@Serializable
data class PaperSize(val id: String, val label: String, val widthPt: Float, val heightPt: Float) {
    fun oriented(o: Orientation): SizePt {
        val s = min(widthPt, heightPt)
        val l = max(widthPt, heightPt)
        return if (o == Orientation.PORTRAIT) SizePt(s, l) else SizePt(l, s)
    }

    companion object {
        private fun mm(id: String, label: String, w: Float, h: Float) = PaperSize(id, label, Units.mmToPt(w), Units.mmToPt(h))
        val A3 = mm("A3", "A3", 297f, 420f)
        val A4 = mm("A4", "A4", 210f, 297f)
        val A5 = mm("A5", "A5", 148f, 210f)
        val LETTER = PaperSize("LETTER", "Letter", 612f, 792f)
        val LEGAL = PaperSize("LEGAL", "Legal", 612f, 1008f)
        val PRESETS = listOf(A4, A3, A5, LETTER, LEGAL)

        const val MIN_MM = 20f
        const val MAX_MM = 2000f

        /** Custom paper from millimetres; values are limited to what common PDF viewers can open. */
        fun customMm(w: Float, h: Float): PaperSize =
            mm("CUSTOM", "Custom", w.coerceIn(MIN_MM, MAX_MM), h.coerceIn(MIN_MM, MAX_MM))

        val MIN_PT = Units.mmToPt(MIN_MM)
        val MAX_PT = Units.mmToPt(MAX_MM)

        /** Like [customMm], for sizes that are already in points. */
        fun custom(w: Float, h: Float): PaperSize = PaperSize("CUSTOM", "Custom", w.coerceIn(MIN_PT, MAX_PT), h.coerceIn(MIN_PT, MAX_PT))
    }
}

@Serializable
enum class ScaleMode {
    /** Whole content visible, aspect ratio kept. */
    FIT,

    /** Cell completely covered, aspect ratio kept, overflow cropped. */
    FILL,

    /** Natural size, aspect ratio kept; only ever shrinks when the content is larger than the cell. */
    ORIGINAL,
}

@Serializable
enum class HAlign { START, CENTER, END }

@Serializable
enum class VAlign { TOP, CENTER, BOTTOM }

object Scaling {
    /** Places [content] inside [cell]. No mode ever changes the content's aspect ratio. */
    fun place(
        content: SizePt,
        cell: RectPt,
        mode: ScaleMode,
        h: HAlign = HAlign.CENTER,
        v: VAlign = VAlign.CENTER,
    ): RectPt {
        require(content.width > 0 && content.height > 0) { "Content must have a positive size" }
        val fit = min(cell.width / content.width, cell.height / content.height)
        val scale = when (mode) {
            ScaleMode.FIT -> fit
            ScaleMode.FILL -> max(cell.width / content.width, cell.height / content.height)
            ScaleMode.ORIGINAL -> min(1f, fit)
        }
        val w = content.width * scale
        val hh = content.height * scale
        val x = when (h) {
            HAlign.START -> cell.left
            HAlign.CENTER -> cell.left + (cell.width - w) / 2f
            HAlign.END -> cell.right - w
        }
        val y = when (v) {
            VAlign.TOP -> cell.top
            VAlign.CENTER -> cell.top + (cell.height - hh) / 2f
            VAlign.BOTTOM -> cell.bottom - hh
        }
        return RectPt(x, y, x + w, y + hh)
    }
}

/**
 * PDF transformation matrix [a b c d e f]: X = a*x + c*y + e, Y = b*x + d*y + f.
 * PDF user space has its origin bottom-left with y growing upwards.
 */
data class PdfMatrix(val a: Double, val b: Double, val c: Double, val d: Double, val e: Double, val f: Double) {
    fun map(x: Double, y: Double): Pair<Double, Double> = (a * x + c * y + e) to (b * x + d * y + f)
}

/** Box of a page in its own, unrotated user space (lower-left corner plus size). */
data class PageBox(val x: Float, val y: Float, val width: Float, val height: Float, val rotation: Int = 0) {
    /** Size as a reader sees it, after applying the page's /Rotate entry. */
    val displayed: SizePt get() = SizePt(width, height).rotated(rotation)
}

object PageTransform {
    /**
     * Matrix that draws a page (given by [box]) so that, after honouring its own rotation plus an extra clockwise
     * [extraRotation], it exactly covers [target] (top-left coordinates) on a sheet that is [sheetHeight] high.
     */
    fun pageToSheet(box: PageBox, extraRotation: Int, target: RectPt, sheetHeight: Float): PdfMatrix {
        val r = normalizeRotation(box.rotation + extraRotation)
        val w = box.width.toDouble()
        val h = box.height.toDouble()
        val shown = SizePt(box.width, box.height).rotated(r)
        val sx = target.width.toDouble() / shown.width
        val sy = target.height.toDouble() / shown.height
        // Rotated coordinates: X = ax*x' + cx*y' + ex , Y = by*x' + dy*y' + fy  with x' = x - box.x, y' = y - box.y
        val m = when (r) {
            0 -> doubleArrayOf(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
            90 -> doubleArrayOf(0.0, -1.0, 1.0, 0.0, 0.0, w)
            180 -> doubleArrayOf(-1.0, 0.0, 0.0, -1.0, w, h)
            270 -> doubleArrayOf(0.0, 1.0, -1.0, 0.0, h, 0.0)
            else -> error("Rotation must be a multiple of 90")
        }
        val a = m[0] * sx
        val b = m[1] * sy
        val c = m[2] * sx
        val d = m[3] * sy
        val e = m[4] * sx + target.left - a * box.x - c * box.y
        val f = m[5] * sy + (sheetHeight - target.bottom) - b * box.x - d * box.y
        return PdfMatrix(a, b, c, d, e, f)
    }

    /** Maps displayed coordinates (bottom-left origin, y up) back to the page's unrotated user space. */
    fun displayedToUser(box: PageBox): PdfMatrix {
        val w = box.width.toDouble()
        val h = box.height.toDouble()
        val x0 = box.x.toDouble()
        val y0 = box.y.toDouble()
        return when (normalizeRotation(box.rotation)) {
            0 -> PdfMatrix(1.0, 0.0, 0.0, 1.0, x0, y0)
            90 -> PdfMatrix(0.0, 1.0, -1.0, 0.0, x0 + w, y0)
            180 -> PdfMatrix(-1.0, 0.0, 0.0, -1.0, x0 + w, y0 + h)
            270 -> PdfMatrix(0.0, -1.0, 1.0, 0.0, x0, y0 + h)
            else -> error("Rotation must be a multiple of 90")
        }
    }

    /** Maps a user-space rectangle to displayed top-left coordinates. */
    fun userRectToDisplayed(box: PageBox, left: Float, bottom: Float, right: Float, top: Float): RectPt {
        val shown = box.displayed
        val m = pageToSheet(box, 0, RectPt(0f, 0f, shown.width, shown.height), shown.height)
        val (x1, y1) = m.map(left.toDouble(), bottom.toDouble())
        val (x2, y2) = m.map(right.toDouble(), top.toDouble())
        return RectPt(
            min(x1, x2).toFloat(), shown.height - max(y1, y2).toFloat(),
            max(x1, x2).toFloat(), shown.height - min(y1, y2).toFloat(),
        )
    }
}

/**
 * The part of an unrotated page box that shows as [frame] once the page is turned by [rotation] degrees clockwise.
 * [frame] uses fractions from the top-left corner of the displayed page; the result has its origin at the bottom left.
 */
fun cropBox(box: PageBox, frame: RectPt): PageBox {
    val l = frame.left.coerceIn(0f, 1f)
    val t = frame.top.coerceIn(0f, 1f)
    val r = frame.right.coerceIn(0f, 1f)
    val b = frame.bottom.coerceIn(0f, 1f)
    // Left, bottom, right and top as fractions of the unrotated box, measured from its bottom-left corner.
    val f = when (normalizeRotation(box.rotation)) {
        90 -> floatArrayOf(t, l, b, r)
        180 -> floatArrayOf(1 - r, t, 1 - l, b)
        270 -> floatArrayOf(1 - b, 1 - r, 1 - t, 1 - l)
        else -> floatArrayOf(l, 1 - b, r, 1 - t)
    }
    return PageBox(box.x + f[0] * box.width, box.y + f[1] * box.height, (f[2] - f[0]) * box.width, (f[3] - f[1]) * box.height, box.rotation)
}
