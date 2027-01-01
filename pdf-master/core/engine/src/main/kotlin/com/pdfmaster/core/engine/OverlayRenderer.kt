package com.pdfmaster.core.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.pdfmaster.core.domain.FontChoice
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.ImageElement
import com.pdfmaster.core.domain.InkElement
import com.pdfmaster.core.domain.MarkupElement
import com.pdfmaster.core.domain.MarkupKind
import com.pdfmaster.core.domain.NoteElement
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.PointPt
import com.pdfmaster.core.domain.ShapeElement
import com.pdfmaster.core.domain.ShapeKind
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.TextElement
import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Draws overlay elements on an Android canvas whose unit is one PDF point. The same code paints the editor preview and
 * the exported PDF, so what the user sees is what is written. Text goes through Android's text stack, which shapes
 * Bengali, Hindi and other complex scripts correctly.
 */
object OverlayRenderer {
    fun paint(e: TextElement): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        textSize = e.fontSize
        color = e.color
        typeface = typeface(e.font, e.bold, e.italic)
    }

    fun typeface(f: FontChoice, bold: Boolean, italic: Boolean): Typeface {
        val family = when (f) {
            FontChoice.SANS -> "sans-serif"
            FontChoice.SERIF -> "serif"
            FontChoice.MONO -> "monospace"
            FontChoice.CASUAL -> "casual"
            FontChoice.CURSIVE -> "cursive"
        }
        val style = (if (bold) Typeface.BOLD else 0) or (if (italic) Typeface.ITALIC else 0)
        return Typeface.create(family, style)
    }

    fun layout(e: TextElement): StaticLayout {
        val align = when (e.align) {
            HAlign.START -> Layout.Alignment.ALIGN_NORMAL
            HAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            HAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
        }
        return StaticLayout.Builder.obtain(e.text, 0, e.text.length, paint(e), max(1, ceil(e.width).toInt()))
            .setAlignment(align).setIncludePad(false).build()
    }

    fun textHeight(e: TextElement): Float = layout(e).height.toFloat()

    /** Width and height of [text] on unwrapped lines. */
    fun measure(e: TextElement): SizePt {
        val p = paint(e)
        val w = e.text.split('\n').maxOf { Layout.getDesiredWidth(it, p) }
        val width = ceil(w) + 1f
        return SizePt(width, layout(e.copy(width = width)).height.toFloat())
    }

    fun draw(c: Canvas, e: OverlayElement, image: (ImageElement) -> Bitmap?) {
        when (e) {
            is TextElement -> {
                val l = layout(e)
                c.save()
                c.rotate(e.rotation, e.x + e.width / 2, e.y + l.height / 2f)
                c.translate(e.x, e.y)
                l.draw(c)
                c.restore()
            }
            is InkElement -> drawInk(c, e)
            is ShapeElement -> drawShape(c, e)
            is MarkupElement -> drawMarkup(c, e)
            is ImageElement -> image(e)?.let { b ->
                c.save()
                c.rotate(e.rotation, e.rect.centerX, e.rect.centerY)
                val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { alpha = (e.opacity * 255).toInt().coerceIn(0, 255) }
                c.drawBitmap(b, null, RectF(e.rect.left, e.rect.top, e.rect.right, e.rect.bottom), p)
                c.restore()
            }
            is NoteElement -> drawNote(c, e)
        }
    }

    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun inkPath(points: List<PointPt>): Path = Path().apply {
        if (points.isEmpty()) return@apply
        moveTo(points[0].x, points[0].y)
        if (points.size == 1) lineTo(points[0].x + 0.01f, points[0].y)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            quadTo(a.x, a.y, (a.x + b.x) / 2, (a.y + b.y) / 2)
        }
        points.last().let { lineTo(it.x, it.y) }
    }

    private fun drawInk(c: Canvas, e: InkElement) = c.drawPath(inkPath(e.points), stroke(e.color, e.strokeWidth))

    private fun drawShape(c: Canvas, e: ShapeElement) {
        val p = stroke(e.color, e.strokeWidth)
        val r = RectF(minOf(e.start.x, e.end.x), minOf(e.start.y, e.end.y), maxOf(e.start.x, e.end.x), maxOf(e.start.y, e.end.y))
        when (e.kind) {
            ShapeKind.RECTANGLE -> c.drawRect(r, p.apply { strokeJoin = Paint.Join.MITER })
            ShapeKind.ELLIPSE -> c.drawOval(r, p)
            ShapeKind.LINE -> c.drawLine(e.start.x, e.start.y, e.end.x, e.end.y, p)
            ShapeKind.ARROW -> {
                val a = atan2(e.end.y - e.start.y, e.end.x - e.start.x)
                val len = max(8f, e.strokeWidth * 4f)
                val path = Path().apply {
                    moveTo(e.start.x, e.start.y)
                    lineTo(e.end.x, e.end.y)
                    for (d in floatArrayOf(2.6f, -2.6f)) {
                        moveTo(e.end.x, e.end.y)
                        lineTo(e.end.x + len * cos(a + d), e.end.y + len * sin(a + d))
                    }
                }
                c.drawPath(path, p)
            }
        }
    }

    private fun drawMarkup(c: Canvas, e: MarkupElement) {
        for (r in e.rects) when (e.kind) {
            MarkupKind.HIGHLIGHT -> c.drawRect(r.left, r.top, r.right, r.bottom, Paint().apply { color = e.color })
            MarkupKind.UNDERLINE, MarkupKind.STRIKE -> {
                val w = (r.height * 0.07f).coerceIn(0.6f, 3f)
                val y = if (e.kind == MarkupKind.UNDERLINE) r.bottom - w / 2 else r.centerY + r.height * 0.05f
                c.drawLine(r.left, y, r.right, y, stroke(e.color, w).apply { strokeCap = Paint.Cap.BUTT })
            }
        }
    }

    private fun drawNote(c: Canvas, e: NoteElement) {
        val s = NoteElement.SIZE
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = e.color }
        c.drawRoundRect(e.x, e.y, e.x + s, e.y + s, 4f, 4f, fill)
        val line = stroke(0xFF3A2E05.toInt(), 1.4f)
        for (i in 0..2) c.drawLine(e.x + 5, e.y + 6.5f + i * 4.5f, e.x + (if (i == 2) 13f else 17f), e.y + 6.5f + i * 4.5f, line)
    }
}

/**
 * Turns overlay drawings into vector form XObjects of a PDFBox document.
 *
 * Keep this object open until the target document has been saved, because PDFBox reads the imported streams lazily.
 */
internal class OverlayForms(
    private val context: Context,
    private val files: PdfFiles,
    private val target: PDDocument,
    private val temp: File,
) : Closeable {
    private val open = ArrayList<Closeable>()
    private val garbage = ArrayList<File>()

    /** One form per entry; null for entries without anything to draw. */
    fun create(pages: List<Pair<SizePt, List<OverlayElement>>>, checkCancelled: () -> Unit): List<PDFormXObject?> {
        if (pages.all { it.second.isEmpty() }) return pages.map { null }
        val out = ArrayList<PDFormXObject?>(pages.size)
        // Android keeps a PdfDocument completely in native memory, so long documents are produced in slices.
        for (slice in pages.chunked(SLICE)) {
            val pdf = PdfDocument()
            val file = File.createTempFile("overlay", ".pdf", temp.apply { mkdirs() })
            garbage += file
            val cache = BitmapCache()
            try {
                var n = 0
                for ((size, elements) in slice) {
                    checkCancelled()
                    if (elements.isEmpty()) continue
                    val info = PdfDocument.PageInfo.Builder(ceil(size.width).toInt(), ceil(size.height).toInt(), ++n).create()
                    val page = pdf.startPage(info)
                    for (e in elements) OverlayRenderer.draw(page.canvas, e) { cache.get(it.path) }
                    pdf.finishPage(page)
                }
                FileOutputStream(file).use { pdf.writeTo(it) }
            } finally {
                pdf.close()
                cache.clear()
            }
            val src = files.open(file, temp)
            open += src
            val util = LayerUtility(target)
            var i = 0
            for ((size, elements) in slice) {
                if (elements.isEmpty()) {
                    out += null
                    continue
                }
                checkCancelled()
                val page = src.getPage(i++)
                val form = util.importPageAsForm(src, page)
                form.setMatrix(com.tom_roush.harmony.awt.geom.AffineTransform())
                // The overlay page was rounded up to whole points and is aligned with the page's top edge.
                val h = page.mediaBox.height
                form.bBox = PDRectangle(0f, h - size.height, size.width, size.height)
                out += form
            }
        }
        return out
    }

    override fun close() {
        open.forEach { runCatching { it.close() } }
        garbage.forEach { it.delete() }
    }

    private class BitmapCache {
        private val map = HashMap<String, Bitmap?>()
        fun get(path: String): Bitmap? = map.getOrPut(path) { ImagePipeline.decode(File(path), 2400) }
        fun clear() {
            map.values.forEach { it?.recycle() }
            map.clear()
        }
    }

    private companion object {
        const val SLICE = 200
    }
}
