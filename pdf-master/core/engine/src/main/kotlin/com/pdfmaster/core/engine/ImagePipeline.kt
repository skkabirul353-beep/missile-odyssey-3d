package com.pdfmaster.core.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import com.pdfmaster.core.domain.EdgeDetector
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.ImageEdits
import com.pdfmaster.core.domain.ImageFilter
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.Quad
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object ImagePipeline {
    private const val BINS = 32
    /** Reads size and orientation without decoding pixels. Returns null for files Android cannot decode. */
    fun inspect(file: File): Triple<Int, Int, String>? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        val swap = exif(file) in setOf(5, 6, 7, 8)
        return Triple(if (swap) o.outHeight else o.outWidth, if (swap) o.outWidth else o.outHeight, o.outMimeType ?: "image/*")
    }

    fun exif(file: File): Int =
        runCatching { ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)

    /** Upright bitmap whose longest side is at most [maxSide]. */
    fun decode(file: File, maxSide: Int): Bitmap? = PdfFiles.guard {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return@guard null
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / (sample * 2) >= maxSide) sample *= 2
        val raw = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: return@guard null
        val m = Matrix()
        when (exif(file)) {
            2 -> m.postScale(-1f, 1f)
            3 -> m.postRotate(180f)
            4 -> m.postScale(1f, -1f)
            5 -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            6 -> m.postRotate(90f)
            7 -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            8 -> m.postRotate(270f)
        }
        val scale = min(1f, maxSide.toFloat() / max(raw.width, raw.height))
        if (scale < 1f) m.postScale(scale, scale)
        if (m.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { if (it !== raw) raw.recycle() }
    }

    /** Applies every edit of [item]. Pixel count stays below [maxPixels]. Transparent areas become [background]. */
    fun render(item: ImageItem, maxPixels: Int, maxSide: Int = 0, background: Int = Color.WHITE): Bitmap {
        val ratio = max(item.width, item.height) / sqrt(item.width.toDouble() * item.height)
        val decodeSide = min((sqrt(maxPixels.toDouble()) * ratio).toInt(), max(item.width, item.height))
        // When the result will be small anyway, decode small: previews stay fast and use little memory.
        val (ew, eh) = item.editedSize()
        val wanted = if (maxSide > 0) min(1.0, maxSide.toDouble() / max(ew, eh)) else 1.0
        val fromEdit = max(item.width, item.height) * min(1.0, item.edits.scale.toDouble() * wanted * 1.25)
        val src = decode(File(item.path), min(decodeSide, fromEdit.roundToInt().coerceAtLeast(64)))
            ?: throw PdfMasterException(ErrorCode.IMAGE_FAILED, item.name)
        return PdfFiles.guard { apply(src, item, maxSide, background) }
    }

    private fun apply(src: Bitmap, item: ImageItem, maxSide: Int, background: Int): Bitmap {
        val e = item.edits
        val k = src.width.toFloat() / item.width
        val (ow, oh) = item.editedSize()
        var w = ow * min(1f, k / e.scale)
        var h = oh * min(1f, k / e.scale)
        if (maxSide > 0 && max(w, h) > maxSide) {
            val s = maxSide / max(w, h)
            w *= s
            h *= s
        }
        val outW = w.roundToInt().coerceAtLeast(1)
        val outH = h.roundToInt().coerceAtLeast(1)
        val q = e.quad ?: e.crop.let { c ->
            Quad.of(listOf(
                com.pdfmaster.core.domain.PointPt(c.left, c.top), com.pdfmaster.core.domain.PointPt(c.right, c.top),
                com.pdfmaster.core.domain.PointPt(c.right, c.bottom), com.pdfmaster.core.domain.PointPt(c.left, c.bottom),
            ))
        }
        val from = FloatArray(8)
        q.points.forEachIndexed { i, p ->
            from[i * 2] = p.x * src.width
            from[i * 2 + 1] = p.y * src.height
        }
        val corners = listOf(0f to 0f, outW.toFloat() to 0f, outW.toFloat() to outH.toFloat(), 0f to outH.toFloat())
        val shift = com.pdfmaster.core.domain.normalizeRotation(e.rotation) / 90
        val to = FloatArray(8)
        for (i in 0..3) {
            val (x, y) = corners[(i + shift) % 4]
            to[i * 2] = x
            to[i * 2 + 1] = y
        }
        val m = Matrix().apply { setPolyToPoly(from, 0, to, 0, 4) }
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        out.eraseColor(background or 0xFF000000.toInt())
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        colorMatrix(e)?.let { p.colorFilter = ColorMatrixColorFilter(it) }
        Canvas(out).drawBitmap(src, m, p)
        src.recycle()
        when (e.filter) {
            ImageFilter.BLACK_WHITE -> binarize(out)
            ImageFilter.DOCUMENT -> whiten(out)
            else -> Unit
        }
        return out
    }

    fun colorMatrix(e: ImageEdits): ColorMatrix? {
        if (e.brightness == 0f && e.contrast == 1f && e.saturation == 1f && e.filter != ImageFilter.GRAYSCALE) return null
        val m = ColorMatrix()
        m.setSaturation(if (e.filter == ImageFilter.GRAYSCALE) 0f else e.saturation)
        val t = 128f * (1 - e.contrast) + e.brightness * 128f
        m.postConcat(ColorMatrix(floatArrayOf(
            e.contrast, 0f, 0f, 0f, t, 0f, e.contrast, 0f, 0f, t, 0f, 0f, e.contrast, 0f, t, 0f, 0f, 0f, 1f, 0f,
        )))
        return m
    }

    /** Local-average threshold (Bradley): keeps text readable under uneven light. */
    private fun binarize(b: Bitmap) = localPixels(b) { lum, mean, _ -> if (lum * 100 < mean * 86) Color.BLACK else Color.WHITE }

    /** Divides by the local background so that paper turns white while ink keeps its colour. */
    private fun whiten(b: Bitmap) = localPixels(b) { _, mean, c ->
        val k = 255f / max(60, mean)
        fun f(v: Int): Int {
            val n = v * k
            // A gentle curve cleans up residual grey paper without eating light pencil strokes.
            return (if (n > 215) 255f else n * n / 215f * 0.35f + n * 0.65f).toInt().coerceIn(0, 255)
        }
        Color.rgb(f(Color.red(c)), f(Color.green(c)), f(Color.blue(c)))
    }

    /**
     * Turns the bitmap grey and divides it by the brightness of the paper around each pixel. Shadows disappear, while
     * strokes keep their shape. Text recognition fails on unevenly lit photos without this step.
     *
     * The paper brightness is the 80th percentile of each grid cell, because an average would sink near dense text.
     */
    fun evenOut(b: Bitmap) {
        val w = b.width
        val h = b.height
        val cell = max(8, max(w, h) / 96)
        val gw = (w + cell - 1) / cell
        val gh = (h + cell - 1) / cell
        val bins = IntArray(gw * gh * BINS)
        val row = IntArray(w)
        for (y in 0 until h) {
            b.getPixels(row, 0, w, 0, y, w, 1)
            val g = y / cell * gw
            for (x in 0 until w) bins[(g + x / cell) * BINS + (lum(row[x]) * BINS shr 8)]++
        }
        val paper = IntArray(gw * gh) { c ->
            val total = (0 until BINS).sumOf { bins[c * BINS + it] }
            var above = 0
            var i = BINS
            while (i > 0 && above * 5 <= total) above += bins[c * BINS + --i]
            (i * 2 + 1) * 128 / BINS
        }
        val lit = around(paper, gw, gh, 1) { it.max() }
        val grid = around(lit, gw, gh, 2) { it.average().toInt() }
        interpolate(b, cell, gw, gh, grid) { lum, mean, _ ->
            val v = min(255, lum * 255 / max(40, mean))
            Color.rgb(v, v, v)
        }
    }

    private fun around(g: IntArray, gw: Int, gh: Int, r: Int, f: (List<Int>) -> Int) = IntArray(g.size) { i ->
        val cx = i % gw
        val cy = i / gw
        f(buildList { for (y in max(0, cy - r)..min(gh - 1, cy + r)) for (x in max(0, cx - r)..min(gw - 1, cx + r)) add(g[y * gw + x]) })
    }

    /**
     * Visits every pixel with its luminance and the mean luminance around it. Means come from a coarse grid, which
     * needs a fraction of the memory of a full integral image.
     */
    private inline fun localPixels(b: Bitmap, f: (lum: Int, mean: Int, color: Int) -> Int) {
        val w = b.width
        val h = b.height
        val cell = max(8, max(w, h) / 96)
        val gw = (w + cell - 1) / cell
        val gh = (h + cell - 1) / cell
        val sum = LongArray(gw * gh)
        val cnt = IntArray(gw * gh)
        val row = IntArray(w)
        for (y in 0 until h) {
            b.getPixels(row, 0, w, 0, y, w, 1)
            val g = y / cell * gw
            for (x in 0 until w) {
                sum[g + x / cell] += lum(row[x]).toLong()
                cnt[g + x / cell]++
            }
        }
        val grid = IntArray(gw * gh)
        for (gy in 0 until gh) for (gx in 0 until gw) {
            var s = 0L
            var n = 0L
            for (dy in -2..2) for (dx in -2..2) {
                val xx = gx + dx
                val yy = gy + dy
                if (xx in 0 until gw && yy in 0 until gh) {
                    s += sum[yy * gw + xx]
                    n += cnt[yy * gw + xx]
                }
            }
            grid[gy * gw + gx] = (s / max(1, n)).toInt()
        }
        interpolate(b, cell, gw, gh, grid, f)
    }

    private inline fun interpolate(b: Bitmap, cell: Int, gw: Int, gh: Int, grid: IntArray, f: (lum: Int, mean: Int, color: Int) -> Int) {
        val w = b.width
        val h = b.height
        val row = IntArray(w)
        for (y in 0 until h) {
            b.getPixels(row, 0, w, 0, y, w, 1)
            val fy = ((y + 0.5f) / cell - 0.5f).coerceIn(0f, gh - 1f)
            val y0 = fy.toInt()
            val y1 = min(gh - 1, y0 + 1)
            val ty = ((fy - y0) * 256).toInt()
            for (x in 0 until w) {
                val fx = ((x + 0.5f) / cell - 0.5f).coerceIn(0f, gw - 1f)
                val x0 = fx.toInt()
                val x1 = min(gw - 1, x0 + 1)
                val tx = ((fx - x0) * 256).toInt()
                val a = grid[y0 * gw + x0] * (256 - tx) + grid[y0 * gw + x1] * tx
                val c = grid[y1 * gw + x0] * (256 - tx) + grid[y1 * gw + x1] * tx
                row[x] = f(lum(row[x]), (a * (256 - ty) + c * ty) shr 16, row[x])
            }
            b.setPixels(row, 0, w, 0, y, w, 1)
        }
    }

    private fun lum(c: Int) = ((c shr 16 and 0xFF) * 77 + (c shr 8 and 0xFF) * 150 + (c and 0xFF) * 29) shr 8

    fun detectDocument(file: File): Quad? = decode(file, 320)?.let { b ->
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (i in px.indices) px[i] = lum(px[i])
        EdgeDetector.detect(px, b.width, b.height).also { _ -> b.recycle() }
    }

    fun jpeg(b: Bitmap, quality: Int): ByteArray = PdfFiles.guard {
        ByteArrayOutputStream(b.width * b.height / 8 + 1024).also {
            if (!b.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), it)) throw PdfMasterException(ErrorCode.IMAGE_FAILED)
        }.toByteArray()
    }
}

/** Minimal JPEG marker parser. */
internal object Jpeg {
    class Info(val width: Int, val height: Int, val components: Int)

    fun info(d: ByteArray): Info? {
        var found: Info? = null
        segments(d) { marker, pos, len ->
            if (found == null && marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC && len >= 8) {
                fun u16(i: Int) = ((d[i].toInt() and 0xFF) shl 8) or (d[i + 1].toInt() and 0xFF)
                found = Info(u16(pos + 7), u16(pos + 5), d[pos + 9].toInt() and 0xFF)
            }
            true
        }
        return found
    }

    /** Removes EXIF, GPS, comments and thumbnails while leaving the compressed picture data untouched. */
    fun stripMetadata(d: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(d.size)
        out.write(d, 0, 2)
        val rest = segments(d) { marker, pos, len ->
            val drop = marker == 0xFE || (marker in 0xE0..0xEF && marker != 0xE0 && marker != 0xEE)
            if (!drop) out.write(d, pos, len + 2)
            true
        }
        if (rest < 0) return d
        out.write(d, rest, d.size - rest)
        return out.toByteArray()
    }

    /** Calls [f] with marker, offset and length of each segment before the scan; returns the offset of the scan or -1. */
    private inline fun segments(d: ByteArray, f: (marker: Int, pos: Int, len: Int) -> Boolean): Int {
        if (d.size < 4 || d[0] != 0xFF.toByte() || d[1] != 0xD8.toByte()) return -1
        var i = 2
        while (i + 4 <= d.size) {
            if (d[i] != 0xFF.toByte()) return -1
            val m = d[i + 1].toInt() and 0xFF
            if (m == 0xFF) {
                i++
                continue
            }
            if (m == 0xDA) return i
            val len = ((d[i + 2].toInt() and 0xFF) shl 8) or (d[i + 3].toInt() and 0xFF)
            if (len < 2 || i + 2 + len > d.size) return -1
            f(m, i, len)
            i += 2 + len
        }
        return -1
    }
}
