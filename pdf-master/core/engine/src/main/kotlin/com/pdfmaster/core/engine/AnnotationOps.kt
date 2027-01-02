package com.pdfmaster.core.engine

import android.graphics.Color
import com.pdfmaster.core.domain.FontChoice
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.ImageElement
import com.pdfmaster.core.domain.InkElement
import com.pdfmaster.core.domain.MarkupElement
import com.pdfmaster.core.domain.MarkupKind
import com.pdfmaster.core.domain.NoteElement
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.OverlayOps
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.PointPt
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.ShapeElement
import com.pdfmaster.core.domain.ShapeKind
import com.pdfmaster.core.domain.StampText
import com.pdfmaster.core.domain.TextElement
import com.tom_roush.harmony.awt.geom.AffineTransform
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Translates between overlay elements and standard PDF annotations.
 *
 * Only annotations that an element can describe completely are offered for editing. Everything else, for example a
 * filled shape or a comment with replies, stays in the document as it is.
 */
internal object Annotations {
    class Known(val annotation: PDAnnotation, val element: OverlayElement) {
        val dict: COSDictionary get() = annotation.cosObject
        /** A remark that would be lost if the mark became a fixed part of the page. */
        val hasComment: Boolean get() = element !is TextElement && !annotation.contents.isNullOrBlank()
    }

    private val OWN = COSName.getPDFName("PDFMaster")
    private val INK_LIST = COSName.getPDFName("InkList")
    private val QUADS = COSName.getPDFName("QuadPoints")
    private val LINE = COSName.L
    private val ENDS = COSName.getPDFName("LE")
    private val OPACITY = COSName.CA
    private val DIFFERENCE = COSName.getPDFName("RD")
    private val REPLY = COSName.getPDFName("IRT")
    private val RICH = COSName.getPDFName("RC")
    private val INTERIOR = COSName.getPDFName("IC")
    private val EFFECT = COSName.getPDFName("BE")
    private val STYLE = COSName.getPDFName("BS")
    private val BORDER = COSName.BORDER
    private val POPUP = COSName.getPDFName("Popup")

    /** Becomes a fixed part of the page in every case. A signature that anyone could move would be worth little. */
    fun isFixed(e: OverlayElement) = e is ImageElement

    // ------------------------------------------------------------ reading

    /** Editable annotations of a page. The ids depend only on the file, so reading it again gives the same elements. */
    fun read(page: PDPage, index: Int): List<Known> {
        val all = runCatching { page.annotations }.getOrNull() ?: return emptyList()
        val answered = all.mapNotNull { it.cosObject.getDictionaryObject(REPLY) as? COSDictionary }
        return all.mapIndexedNotNull { i, a ->
            val d = a.cosObject
            val fixed = a.isHidden || a.isInvisible || a.isNoView || a.isReadOnly || a.isLocked || a.isLockedContents ||
                d.containsKey(REPLY) || d.containsKey(COSName.OC) || answered.any { it === d }
            if (fixed) null else runCatching { element(page, a, "pdf:$index:$i") }.getOrNull()?.let { Known(a, it) }
        }
    }

    private fun element(page: PDPage, a: PDAnnotation, id: String): OverlayElement? {
        val d = a.cosObject
        val own = d.getDictionaryObject(OWN) as? COSDictionary
        val rect = a.rectangle ?: return null
        val shown = displayed(page, rect)
        return when (a.subtype) {
            "Highlight" -> markup(page, d, id, MarkupKind.HIGHLIGHT, own != null)
            "Underline" -> markup(page, d, id, MarkupKind.UNDERLINE, own != null)
            "StrikeOut" -> markup(page, d, id, MarkupKind.STRIKE, own != null)
            "Ink" -> {
                val stroke = (d.getDictionaryObject(INK_LIST) as? COSArray)?.takeIf { it.size() == 1 }?.getObject(0) as? COSArray ?: return null
                val p = points(page, stroke).ifEmpty { return null }
                InkElement(id, p, color(d, 1f) ?: return null, width(d) ?: return null)
            }
            "Square", "Circle" -> {
                if ((d.getDictionaryObject(INTERIOR) as? COSArray)?.size().let { it != null && it > 0 } || d.containsKey(EFFECT)) return null
                val w = width(d) ?: return null
                // The differences are in page direction; unequal ones on a turned page are too rare to be worth the code.
                val rd = (d.getDictionaryObject(DIFFERENCE) as? COSArray)?.let(::numbers)
                if (rd != null && (rd.size != 4 || rd.any { abs(it - rd[0]) > 0.05f })) return null
                val r = shown.inset((rd?.get(0) ?: 0f) + w / 2)
                if (r.width <= 0 || r.height <= 0) return null
                val kind = if (a.subtype == "Square") ShapeKind.RECTANGLE else ShapeKind.ELLIPSE
                ShapeElement(id, kind, PointPt(r.left, r.top), PointPt(r.right, r.bottom), color(d, 1f) ?: return null, w)
            }
            "Line" -> {
                if (d.getBoolean(COSName.getPDFName("Cap"), false) || d.getFloat(COSName.getPDFName("LL"), 0f) != 0f) return null
                val p = points(page, d.getDictionaryObject(LINE) as? COSArray ?: return null)
                if (p.size != 2) return null
                val ends = (d.getDictionaryObject(ENDS) as? COSArray)?.let { e -> (0 until e.size()).map { e.getName(it) } } ?: listOf("None", "None")
                val kind = when (ends) {
                    listOf("None", "None") -> ShapeKind.LINE
                    listOf("None", "OpenArrow") -> ShapeKind.ARROW
                    else -> return null
                }
                ShapeElement(id, kind, p[0], p[1], color(d, 1f) ?: return null, width(d) ?: return null)
            }
            "Text" -> if (d.containsKey(COSName.getPDFName("StateModel"))) null else
                NoteElement(id, shown.left, shown.top, a.contents.orEmpty(), color(d, 1f) ?: 0xFFFFC53D.toInt())
            // Text of other apps has fonts and layouts that can't be told from the annotation alone.
            "FreeText" -> {
                val o = own ?: return null
                val e = TextElement(
                    id, a.contents?.replace("\r\n", "\n")?.replace('\r', '\n') ?: return null, 0f, 0f, o.getFloat("Width", shown.width), o.getFloat("Size", 16f),
                    color(d, 1f, o.getDictionaryObject("Color")) ?: return null, FontChoice.entries.firstOrNull { it.name == o.getNameAsString("Font") } ?: FontChoice.SANS,
                    o.getBoolean("Bold", false), o.getBoolean("Italic", false),
                    when (d.getInt(COSName.Q, 0)) { 1 -> HAlign.CENTER; 2 -> HAlign.END; else -> HAlign.START }, o.getFloat("Turn", 0f),
                )
                e.copy(x = shown.centerX - e.width / 2, y = shown.centerY - OverlayRenderer.textHeight(e) / 2)
            }
            else -> null
        }
    }

    private fun markup(page: PDPage, d: COSDictionary, id: String, kind: MarkupKind, own: Boolean): MarkupElement? {
        val n = (d.getDictionaryObject(QUADS) as? COSArray)?.let(::numbers) ?: return null
        if (n.isEmpty() || n.size % 8 != 0) return null
        val rects = n.toList().chunked(8).map { q ->
            val xs = q.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = q.filterIndexed { i, _ -> i % 2 == 1 }
            val l = xs.min(); val r = xs.max(); val b = ys.min(); val t = ys.max()
            // Marks on slanted text can't be described by upright rectangles.
            if (xs.any { min(it - l, r - it) > 1f } || ys.any { min(it - b, t - it) > 1f }) return null
            displayed(page, PDRectangle(l, b, r - l, t - b))
        }
        // Other apps mix a solid colour with the text below. Here the colour itself must let the text show through.
        val c = color(d, if (kind == MarkupKind.HIGHLIGHT && !own) 0.4f else 1f) ?: return null
        return MarkupElement(id, kind, rects, c)
    }

    private fun numbers(a: COSArray) = FloatArray(a.size()) { (a.getObject(it) as COSNumber).floatValue() }
    private fun points(page: PDPage, a: COSArray) = numbers(a).toList().chunked(2).filter { it.size == 2 }.map { (x, y) ->
        displayed(page, PDRectangle(x, y, 0f, 0f)).let { PointPt(it.left, it.top) }
    }

    private fun displayed(page: PDPage, r: PDRectangle) =
        PageTransform.userRectToDisplayed(page.box, r.lowerLeftX, r.lowerLeftY, r.upperRightX, r.upperRightY)

    /** Null for colours that can't be kept exactly. */
    private fun color(d: COSDictionary, most: Float, value: COSBase? = d.getDictionaryObject(COSName.C)): Int? {
        val c = (value as? COSArray)?.let(::numbers) ?: return null
        val rgb = when (c.size) { 1 -> floatArrayOf(c[0], c[0], c[0]); 3 -> c; else -> return null }.map { (it.coerceIn(0f, 1f) * 255 + 0.5f).toInt() }
        val alpha = (min(d.getFloat(OPACITY, 1f).coerceIn(0f, 1f), most) * 255 + 0.5f).toInt()
        return Color.argb(alpha, rgb[0], rgb[1], rgb[2])
    }

    /** Line width, or null for dashed and other special lines. */
    private fun width(d: COSDictionary): Float? {
        val style = d.getDictionaryObject(STYLE) as? COSDictionary
        if (style != null) return if ((style.getNameAsString(COSName.S) ?: "S") == "S") style.getFloat(COSName.W, 1f).takeIf { it > 0 } else null
        val border = d.getDictionaryObject(BORDER) as? COSArray ?: return 1f
        return if (border.size() == 3) (border.getObject(2) as? COSNumber)?.floatValue()?.takeIf { it > 0 } else null
    }

    // ------------------------------------------------------------ writing

    /**
     * Describes [e] in [d], a new dictionary or the one of the annotation that was changed. Entries this app doesn't
     * know, such as the author or a comment, stay. [form] is the drawing of the element on a page of its size.
     */
    fun write(d: COSDictionary, page: PDPage, e: OverlayElement, form: PDFormXObject) {
        val box = page.box
        val high = box.displayed.height
        val toUser = PageTransform.displayedToUser(box)
        fun user(p: PointPt) = toUser.map(p.x.toDouble(), (high - p.y).toDouble()).let { (x, y) -> listOf(x.toFloat(), y.toFloat()) }

        val area = area(e)
        val offset = form.bBox
        val m = AffineTransform(toUser.toBox().createAffineTransform())
        m.translate(-offset.lowerLeftX.toDouble(), -offset.lowerLeftY.toDouble())
        form.setMatrix(m)
        form.bBox = PDRectangle(area.left + offset.lowerLeftX, high - area.bottom + offset.lowerLeftY, area.width, area.height)
        val (a, b) = user(PointPt(area.left, area.top)) to user(PointPt(area.right, area.bottom))
        common(d, page, e, PDRectangle(min(a[0], b[0]), min(a[1], b[1]), abs(a[0] - b[0]), abs(a[1] - b[1])))
        d.setItem(COSName.AP, COSDictionary().apply { setItem(COSName.N, form.cosObject) })
        d.removeItem(COSName.AS)

        fun line(w: Float) {
            d.setItem(STYLE, COSDictionary().apply { setItem(COSName.W, COSFloat(w)); setName(COSName.S, "S") })
            d.removeItem(BORDER)
        }
        when (e) {
            is MarkupElement -> {
                d.setName(COSName.SUBTYPE, when (e.kind) { MarkupKind.HIGHLIGHT -> "Highlight"; MarkupKind.UNDERLINE -> "Underline"; MarkupKind.STRIKE -> "StrikeOut" })
                d.setItem(QUADS, array(e.rects.flatMap { r -> listOf(PointPt(r.left, r.top), PointPt(r.right, r.top), PointPt(r.left, r.bottom), PointPt(r.right, r.bottom)).flatMap(::user) }))
            }
            is InkElement -> {
                d.setName(COSName.SUBTYPE, "Ink")
                d.setItem(INK_LIST, COSArray().apply { add(array(e.points.flatMap(::user))) })
                line(e.strokeWidth)
            }
            is ShapeElement -> {
                line(e.strokeWidth)
                if (e.kind == ShapeKind.LINE || e.kind == ShapeKind.ARROW) {
                    d.setName(COSName.SUBTYPE, "Line")
                    d.setItem(LINE, array(user(e.start) + user(e.end)))
                    d.setItem(ENDS, COSArray().apply { add(COSName.getPDFName("None")); add(COSName.getPDFName(if (e.kind == ShapeKind.ARROW) "OpenArrow" else "None")) })
                } else {
                    d.setName(COSName.SUBTYPE, if (e.kind == ShapeKind.RECTANGLE) "Square" else "Circle")
                    d.removeItem(DIFFERENCE)
                }
            }
            is TextElement -> {
                d.setName(COSName.SUBTYPE, "FreeText")
                d.setString(COSName.CONTENTS, e.text)
                d.removeItem(RICH)
                val rgb = listOf(Color.red(e.color), Color.green(e.color), Color.blue(e.color)).joinToString(" ") { String.format(Locale.ROOT, "%.3f", it / 255f) }
                d.setString(COSName.DA, "/Helv ${String.format(Locale.ROOT, "%.2f", e.fontSize)} Tf $rgb rg")
                d.setInt(COSName.Q, when (e.align) { HAlign.START -> 0; HAlign.CENTER -> 1; HAlign.END -> 2 })
                // The colour entry of a text box is its background, which has to stay clear.
                d.setItem(BORDER, array(listOf(0f, 0f, 0f)))
            }
            is NoteElement, is ImageElement -> error("not drawn as a form")
        }
        d.setItem(OWN, COSDictionary().apply {
            if (e is TextElement) {
                setItem("Width", COSFloat(e.width))
                setItem("Size", COSFloat(e.fontSize))
                setItem("Color", rgb(e.color))
                setName("Font", e.font.name)
                setBoolean("Bold", e.bold)
                setBoolean("Italic", e.italic)
                setItem("Turn", COSFloat(e.rotation))
            }
        })
        if (e is TextElement) d.removeItem(COSName.C)
    }

    /** Entries that every annotation has. */
    fun common(d: COSDictionary, page: PDPage, e: OverlayElement, rect: PDRectangle) {
        val color = when (e) {
            is TextElement -> e.color
            is InkElement -> e.color
            is ShapeElement -> e.color
            is MarkupElement -> e.color
            is NoteElement -> e.color
            is ImageElement -> Color.BLACK
        }
        // The author of a changed annotation stays, also when other apps left out its name.
        val fresh = !d.containsKey(COSName.SUBTYPE)
        d.setItem(COSName.TYPE, COSName.ANNOT)
        d.setItem(COSName.RECT, rect.cosArray)
        d.setItem(COSName.C, rgb(color))
        if (Color.alpha(color) < 255) d.setItem(OPACITY, COSFloat(Color.alpha(color) / 255f)) else d.removeItem(OPACITY)
        d.setItem(COSName.P, page)
        d.setInt(COSName.F, d.getInt(COSName.F, 0) or PRINT)
        val now = Calendar.getInstance()
        d.setDate(COSName.M, now)
        if (fresh) {
            d.setString(COSName.NM, UUID.randomUUID().toString())
            d.setString(COSName.T, "PDF Master")
            d.setDate(COSName.CREATION_DATE, now)
        }
    }

    private fun rgb(c: Int) = array(listOf(Color.red(c), Color.green(c), Color.blue(c)).map { it / 255f })
    private fun array(v: List<Float>) = COSArray().apply { v.forEach { add(COSFloat(it)) } }

    /** The part of the page that the drawing of [e] may touch. */
    private fun area(e: OverlayElement): RectPt {
        val b = OverlayOps.bounds(e, OverlayRenderer::textHeight)
        return when (e) {
            is InkElement -> b.inset(-1f)
            is ShapeElement -> b.inset(-e.strokeWidth / 2 - when (e.kind) {
                ShapeKind.ARROW -> max(8f, e.strokeWidth * 4f)
                ShapeKind.LINE -> 1f
                else -> 0f
            })
            is TextElement -> StampText.rotatedBounds(b.width, b.height, e.rotation).let {
                // Slanted and decorated letters may reach over the edge of their line.
                RectPt.ofSize(b.centerX - it.width / 2, b.centerY - it.height / 2, it.width, it.height).inset(-e.fontSize * 0.25f)
            }
            else -> b
        }
    }

    /** Annotations of [page] without [gone] and without the windows that belonged to them. */
    fun without(all: List<PDAnnotation>, gone: Collection<COSDictionary>): List<PDAnnotation> = all.filter { a ->
        val d: COSBase = a.cosObject
        gone.none { g -> g === d || g.getDictionaryObject(POPUP) === d || a.subtype == "Popup" && a.cosObject.getDictionaryObject(COSName.PARENT) === g }
    }

    private const val PRINT = 4
}
