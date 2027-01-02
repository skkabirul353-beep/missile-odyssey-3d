package com.pdfmaster.core.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.os.ParcelFileDescriptor
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.LinkTarget
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.SafeLinks
import com.pdfmaster.core.domain.SizePt
import io.legere.pdfiumandroid.PdfDocument
import io.legere.pdfiumandroid.PdfPage
import io.legere.pdfiumandroid.PdfTextPage
import io.legere.pdfiumandroid.PdfiumCore
import io.legere.pdfiumandroid.api.PdfPasswordException
import java.io.Closeable
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

data class OutlineEntry(val title: String, val page: Int, val depth: Int)

/** An area of a page, as displayed, that leads somewhere. [target] is null when Pdfium can't tell what it does. */
data class PageLink(val rects: List<RectPt>, val target: LinkTarget?) {
    fun near(x: Float, y: Float, slop: Float): Float = rects.minOf { r -> maxOf(maxOf(r.left - x, 0f, x - r.right), maxOf(r.top - y, 0f, y - r.bottom)) }.let { if (it <= slop) it else Float.MAX_VALUE }
}

/** Text of one page. [rects] holds the displayed position of each character, null where it has none. */
class PageText(val text: String, private val rects: Array<RectPt?>) {
    val length: Int get() = text.length
    fun rect(i: Int): RectPt? = rects.getOrNull(i)

    /** Character at or nearest to a point, or -1 when the point is far from any text. */
    fun indexAt(x: Float, y: Float, slop: Float): Int {
        var best = -1
        var bestD = slop
        for (i in rects.indices) {
            val r = rects[i] ?: continue
            val dx = maxOf(r.left - x, 0f, x - r.right)
            val dy = maxOf(r.top - y, 0f, y - r.bottom)
            val d = sqrt(dx * dx + dy * dy)
            if (d == 0f) return i
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    fun wordAt(index: Int): IntRange {
        if (index !in text.indices || text[index].isWhitespace()) return index..index
        var s = index
        var e = index
        while (s > 0 && !text[s - 1].isWhitespace()) s--
        while (e < text.length - 1 && !text[e + 1].isWhitespace()) e++
        return s..e
    }

    /** One rectangle for every line touched by [range]. */
    fun lineRects(range: IntRange): List<RectPt> {
        val out = ArrayList<RectPt>()
        var fresh = true
        for (i in range) {
            if (i < text.length && (text[i] == '\n' || text[i] == '\r')) fresh = true
            val r = rect(i) ?: continue
            if (r.width <= 0f && r.height <= 0f) continue
            val last = out.lastOrNull()
            val sameRow = last != null && r.centerY > last.top && r.centerY < last.bottom && r.left < last.right + last.height * 3
            // Sideways text runs along a column instead.
            val sameColumn = last != null && !fresh && r.centerX > last.left && r.centerX < last.right &&
                maxOf(r.top - last.bottom, last.top - r.bottom) < last.width
            if (sameRow || sameColumn) out[out.size - 1] = last!!.union(r) else out += r
            fresh = false
        }
        return out
    }

    companion object {
        val EMPTY = PageText("", emptyArray())
    }
}

/**
 * A document opened for display with Pdfium. All calls are blocking and serialised; call them off the main thread.
 */
class PdfRenderSession private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val doc: PdfDocument,
) : Closeable {
    private val openPages = LinkedHashMap<Int, PdfPage>(4, 0.75f, true)
    private var closed = false

    val pageCount: Int = doc.getPageCount()

    /** Displayed size of every page in points. */
    val pageSizes: List<SizePt> by lazy {
        synchronized(this) {
            List(pageCount) { i ->
                val s = doc.getPageSize(i, 72 * PRECISION)
                // A page whose size cannot be read still needs a place in the layout.
                if (s.width <= 0 || s.height <= 0) SizePt(595f, 842f) else SizePt(s.width / PRECISION_F, s.height / PRECISION_F)
            }
        }
    }

    private fun page(i: Int): PdfPage {
        check(!closed) { "Session is closed" }
        openPages[i]?.let { return it }
        while (openPages.size >= MAX_OPEN_PAGES) {
            val eldest = openPages.entries.iterator().next()
            openPages.remove(eldest.key)
            eldest.value.close()
        }
        return doc.openPage(i)!!.also { openPages[i] = it }
    }

    /** Draws the page so that it covers [width]×[height] pixels starting at ([left], [top]) of [bitmap]. */
    fun render(pageIndex: Int, bitmap: Bitmap, left: Int, top: Int, width: Int, height: Int) = synchronized(this) {
        bitmap.eraseColor(Color.WHITE)
        PdfFiles.guard {
            page(pageIndex).renderPageBitmap(bitmap, left, top, width, height, true, false, Color.WHITE, Color.WHITE)
        }
    }

    /** Whole page at [width] pixels; height follows the page's shape. */
    fun renderPage(pageIndex: Int, width: Int): Bitmap {
        val s = pageSizes[pageIndex]
        val w = width.coerceIn(1, 20_000)
        val h = (w * s.height / s.width).toInt().coerceIn(1, 20_000)
        val b = PdfFiles.guard { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
        render(pageIndex, b, 0, 0, w, h)
        return b
    }

    /** Renders at [dpi], reducing the resolution when the bitmap would exceed [maxPixels]. Returns bitmap and real dpi. */
    fun renderDpi(pageIndex: Int, dpi: Int, maxPixels: Int): Pair<Bitmap, Int> {
        val s = pageSizes[pageIndex]
        val px = s.width.toDouble() * s.height * dpi * dpi / (72.0 * 72.0)
        val real = if (px > maxPixels) (dpi * sqrt(maxPixels / px)).toInt().coerceAtLeast(18) else dpi
        return renderPage(pageIndex, (s.width * real / 72f).toInt().coerceAtLeast(1)) to real
    }

    fun plainText(pageIndex: Int): String = synchronized(this) {
        PdfFiles.guard {
            page(pageIndex).openTextPage().use { t ->
                val n = t.textPageCountChars()
                if (n <= 0) "" else t.textPageGetText(0, n)?.replace("\u0000", "") ?: ""
            }
        }
    }

    /** The same characters as in [text], without their places on the page. Positions in both are equal. */
    fun characters(pageIndex: Int): String = synchronized(this) {
        PdfFiles.guard {
            page(pageIndex).openTextPage().use { t -> String(CharArray(t.textPageCountChars().coerceAtLeast(0)) { i -> char(t, i) }) }
        }
    }

    private fun char(t: PdfTextPage, i: Int): Char = t.textPageGetUnicode(i).let { if (it == '\u0000') ' ' else it }

    fun text(pageIndex: Int): PageText = synchronized(this) {
        PdfFiles.guard {
            val p = page(pageIndex)
            p.openTextPage().use { t ->
                val n = t.textPageCountChars()
                if (n <= 0) return@use PageText.EMPTY
                val sb = StringBuilder(n)
                val rects = arrayOfNulls<RectPt>(n)
                for (i in 0 until n) {
                    sb.append(char(t, i))
                    val b: RectF = t.textPageGetCharBox(i) ?: continue
                    rects[i] = displayed(p, pageIndex, b)
                }
                PageText(sb.toString(), rects)
            }
        }
    }

    /** Where a rectangle of the page's own coordinates is seen. */
    private fun displayed(p: PdfPage, pageIndex: Int, b: RectF): RectPt {
        val s = pageSizes[pageIndex]
        val r = p.mapRectToDevice(0, 0, (s.width * PRECISION).toInt(), (s.height * PRECISION).toInt(), 0, b)
        return RectPt(
            minOf(r.left, r.right) / PRECISION_F, minOf(r.top, r.bottom) / PRECISION_F,
            maxOf(r.left, r.right) / PRECISION_F, maxOf(r.top, r.bottom) / PRECISION_F,
        )
    }

    /** Links the document defines, and web and mail addresses that are only written on the page. */
    fun links(pageIndex: Int): List<PageLink> = synchronized(this) {
        PdfFiles.guard {
            val p = page(pageIndex)
            val out = ArrayList<PageLink>()
            for (l in p.getPageLinks()) {
                if (out.size >= MAX_LINKS) break
                val r = displayed(p, pageIndex, l.bounds)
                if (r.width <= 0f || r.height <= 0f) continue
                val uri = l.uri
                val to = l.destPageIdx ?: -1
                out += PageLink(listOf(r), if (!uri.isNullOrBlank()) SafeLinks.of(uri) else if (to in 0 until pageCount) LinkTarget.Page(to) else null)
            }
            val defined = out.flatMap { it.rects }
            p.openTextPage().use { t ->
                t.loadWebLink()?.use { w ->
                    for (i in 0 until w.countWebLinks()) {
                        if (out.size >= MAX_LINKS) break
                        val target = SafeLinks.of(w.getURL(i, 4096).orEmpty().trimEnd('\u0000')) as? LinkTarget.Address ?: continue
                        val rects = List(w.countRects(i)) { displayed(p, pageIndex, w.getRect(i, it)) }.filter { it.width > 0f && it.height > 0f }
                        // What the author made of the same words counts more.
                        if (rects.isNotEmpty() && rects.none { r -> defined.any { d -> r.centerX in d.left..d.right && r.centerY in d.top..d.bottom } }) out += PageLink(rects, target)
                    }
                }
            }
            out
        }
    }

    fun outline(): List<OutlineEntry> = synchronized(this) {
        val out = ArrayList<OutlineEntry>()
        fun walk(list: List<io.legere.pdfiumandroid.api.Bookmark>, depth: Int) {
            for (b in list) {
                if (out.size >= 2000) return
                val title = b.title?.trim().orEmpty()
                if (title.isNotEmpty() && b.pageIdx in 0 until pageCount) out += OutlineEntry(title, b.pageIdx.toInt(), depth)
                if (depth < 8) walk(b.children, depth + 1)
            }
        }
        runCatching { walk(doc.getTableOfContents(), 0) }
        out
    }

    override fun close() = synchronized(this) {
        if (closed) return
        closed = true
        openPages.values.forEach { runCatching { it.close() } }
        openPages.clear()
        runCatching { doc.close() }
        runCatching { descriptor.close() }
        Unit
    }

    companion object {
        private const val PRECISION = 20
        private const val PRECISION_F = 20f
        private const val MAX_OPEN_PAGES = 3
        private const val MAX_LINKS = 2000
        private var core: PdfiumCore? = null

        @Synchronized
        private fun core(context: Context): PdfiumCore =
            core ?: PdfiumCore(context.applicationContext, io.legere.pdfiumandroid.api.Config()).also { core = it }

        fun open(context: Context, file: File, password: String? = null): PdfRenderSession {
            if (!file.isFile) throw PdfMasterException(ErrorCode.SOURCE_MISSING)
            if (file.length() == 0L) throw PdfMasterException(ErrorCode.EMPTY_FILE)
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val doc = core(context).newDocument(pfd, password)
                if (doc.getPageCount() <= 0) {
                    doc.close()
                    throw PdfMasterException(ErrorCode.EMPTY_FILE)
                }
                return PdfRenderSession(pfd, doc)
            } catch (e: PdfPasswordException) {
                runCatching { pfd.close() }
                throw PdfMasterException(if (password.isNullOrEmpty()) ErrorCode.PASSWORD_REQUIRED else ErrorCode.WRONG_PASSWORD, cause = e)
            } catch (e: PdfMasterException) {
                runCatching { pfd.close() }
                throw e
            } catch (e: IOException) {
                runCatching { pfd.close() }
                throw PdfMasterException(ErrorCode.CORRUPTED, cause = e)
            } catch (e: RuntimeException) {
                runCatching { pfd.close() }
                throw PdfMasterException(ErrorCode.CORRUPTED, cause = e)
            }
        }
    }
}
