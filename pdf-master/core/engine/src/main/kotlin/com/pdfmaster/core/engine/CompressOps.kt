package com.pdfmaster.core.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pdfmaster.core.domain.CompressionSettings
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.tom_roush.pdfbox.contentstream.PDFStreamEngine
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.contentstream.operator.state.Concatenate
import com.tom_roush.pdfbox.contentstream.operator.state.Restore
import com.tom_roush.pdfbox.contentstream.operator.state.Save
import com.tom_roush.pdfbox.contentstream.operator.state.SetGraphicsStateParameters
import com.tom_roush.pdfbox.contentstream.operator.state.SetMatrix
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDTransparencyGroup
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File
import java.util.IdentityHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Re-encodes oversized pictures. Text, fonts, vector drawings and page sizes are left exactly as they are. */
internal class Compressor(private val files: PdfFiles, private val budget: MemoryBudget) {
    class Outcome(val smaller: Boolean, val note: String?)

    /** A picture stream and the largest size, in points, at which it is drawn. */
    private class Use(val image: PDImageXObject, var width: Float, var height: Float) {
        val stream: COSStream get() = image.cosObject
        val bytes: Long get() = stream.length
        fun scaleFor(dpi: Int): Float {
            if (width <= 0 || height <= 0) return 1f
            val current = max(image.width / (width / 72f), image.height / (height / 72f))
            return if (current > dpi * 1.15f) dpi / current else 1f
        }
    }

    fun run(spec: JobSpec.Compress, target: File, ctx: JobContext): Outcome {
        val source = File(spec.source.path)
        return files.openForEditing(source, ctx.tempDir).use { doc ->
            val uses = PdfFiles.guard { collect(doc, ctx) }
            var skipped = 0
            var changed = 0
            uses.forEachIndexed { i, u ->
                ctx.checkCancelled()
                when (PdfFiles.guard { shrink(u, spec.settings) }) {
                    true -> changed++
                    false -> Unit
                    null -> skipped++
                }
                ctx.progress(i + 1, uses.size + 1)
            }
            PdfFiles.guard { deflateRawStreams(doc, ctx) }
            files.save(doc, target, ctx)
            ctx.progress(uses.size + 1, uses.size + 1)
            val notes = ArrayList<String>()
            if (skipped > 0) notes += (if (skipped == 1) "1 picture uses" else "$skipped pictures use") + " a format that was left unchanged to protect quality."
            // A few saved bytes are not worth a second file.
            val smaller = target.length() < source.length() * 98 / 100
            if (!smaller) {
                notes.add(0, if (uses.isEmpty()) {
                    "This PDF contains no pictures to compress, so it cannot be made smaller without damaging it."
                } else {
                    "This PDF is already well compressed. No smaller version was possible at this level."
                })
            } else if (changed == 0) {
                notes.add(0, if (uses.isEmpty()) "This PDF has no pictures, so only its file structure could be reduced." else "Only the file structure could be reduced; the pictures are already compact.")
            }
            Outcome(smaller, notes.joinToString(" ").ifEmpty { null })
        }
    }

    /** Projected size from really encoding up to [samples] of the largest pictures. */
    fun estimate(source: File, settings: CompressionSettings, ctx: JobContext, samples: Int = 4): Long =
        files.openForEditing(source, ctx.tempDir).use { doc ->
            val uses = PdfFiles.guard { collect(doc, ctx) }.filter { supported(it) }.sortedByDescending { it.bytes }
            val sampled = uses.take(samples)
            var before = 0L
            var after = 0L
            for (u in sampled) {
                ctx.checkCancelled()
                val out = PdfFiles.guard { encode(u, settings) }?.size?.toLong() ?: u.bytes
                before += u.bytes
                after += min(out, u.bytes)
            }
            val ratio = if (before > 0) after.toDouble() / before else 1.0
            val saved = (before - after) + (uses.drop(samples).sumOf { it.bytes } * (1 - ratio)).toLong()
            (source.length() - saved).coerceAtLeast(1024)
        }

    private fun collect(doc: PDDocument, ctx: JobContext): List<Use> {
        val found = IdentityHashMap<COSStream, Use>()
        val engine = object : PDFStreamEngine() {
            init {
                addOperator(Concatenate())
                addOperator(Save())
                addOperator(Restore())
                addOperator(SetMatrix())
                addOperator(SetGraphicsStateParameters())
            }

            override fun processOperator(operator: Operator, operands: MutableList<COSBase>) {
                if (operator.name != "Do") return super.processOperator(operator, operands)
                val name = operands.firstOrNull() as? COSName ?: return
                when (val x = runCatching { resources?.getXObject(name) }.getOrNull()) {
                    is PDImageXObject -> {
                        val m = graphicsState.currentTransformationMatrix
                        val w = hypot(m.scaleX, m.shearY)
                        val h = hypot(m.shearX, m.scaleY)
                        val u = found.getOrPut(x.cosObject) { Use(x, 0f, 0f) }
                        u.width = max(u.width, w)
                        u.height = max(u.height, h)
                    }
                    is PDTransparencyGroup -> showTransparencyGroup(x)
                    is PDFormXObject -> showForm(x)
                }
            }

            // Damaged operators must not stop the analysis of the rest of the document.
            override fun operatorException(operator: Operator, operands: MutableList<COSBase>, e: java.io.IOException) = Unit
        }
        for (page in doc.pages) {
            ctx.checkCancelled()
            try {
                engine.processPage(page)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Pictures on an unreadable page simply stay as they are.
            }
        }
        return found.values.toList()
    }

    private fun supported(u: Use): Boolean {
        val s = u.stream
        val i = u.image
        val filters = i.stream.filters.orEmpty()
        return !i.isStencil && i.bitsPerComponent == 8 && u.bytes > 8 * 1024 &&
            s.getDictionaryObject(COSName.MASK) == null &&
            (i.decode == null || i.decode.size() == 0) &&
            filters.none { it == COSName.JPX_DECODE || it == COSName.JBIG2_DECODE || it == COSName.CCITTFAX_DECODE }
    }

    /** True when replaced, false when already small enough, null when the format is not handled. */
    private fun shrink(u: Use, settings: CompressionSettings): Boolean? {
        if (u.bytes <= 8 * 1024) return false
        if (!supported(u)) return if (u.image.isStencil || u.image.bitsPerComponent == 1) false else null
        val data = encode(u, settings) ?: return null
        if (data.size > u.bytes * 0.92) return false
        val info = Jpeg.info(data) ?: return null
        val s = u.stream
        // Replaces the stream in place, so every page that shares this picture benefits.
        s.createRawOutputStream().use { it.write(data) }
        s.setItem(COSName.FILTER, COSName.DCT_DECODE)
        s.removeItem(COSName.DECODE_PARMS)
        s.setInt(COSName.WIDTH, info.width)
        s.setInt(COSName.HEIGHT, info.height)
        s.setInt(COSName.BITS_PER_COMPONENT, 8)
        s.setItem(COSName.COLORSPACE, if (info.components == 1) COSName.DEVICEGRAY else COSName.DEVICERGB)
        return true
    }

    private fun encode(u: Use, settings: CompressionSettings): ByteArray? {
        val scale = u.scaleFor(settings.dpi)
        val w = (u.image.width * scale).roundToInt().coerceAtLeast(1)
        val h = (u.image.height * scale).roundToInt().coerceAtLeast(1)
        val bmp = decode(u, w, h) ?: return null
        val sized = if (bmp.width == w && bmp.height == h) bmp else
            Bitmap.createScaledBitmap(bmp, w, h, true).also { if (it !== bmp) bmp.recycle() }
        return ImagePipeline.jpeg(sized, settings.quality).also { sized.recycle() }
    }

    private fun decode(u: Use, w: Int, h: Int): Bitmap? {
        val filters = u.image.stream.filters.orEmpty()
        if (filters.size == 1 && filters[0] == COSName.DCT_DECODE) {
            val raw = u.stream.createRawInputStream().use { it.readBytes() }
            val info = Jpeg.info(raw)
            if (info == null || info.components !in listOf(1, 3)) return null
            var sample = 1
            while (info.width / (sample * 2) >= w && info.height / (sample * 2) >= h) sample *= 2
            return BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        if (u.image.width.toLong() * u.image.height > budget.maxPixels()) return null
        return runCatching { u.image.opaqueImage }.getOrElse { if (it is OutOfMemoryError) throw it else null }
    }

    private fun deflateRawStreams(doc: PDDocument, ctx: JobContext) {
        for (o in doc.document.objects) {
            ctx.checkCancelled()
            val s = o.getObject() as? COSStream ?: continue
            if (s.getDictionaryObject(COSName.FILTER) != null || s.length < 512) continue
            if (s.getCOSName(COSName.TYPE) == COSName.METADATA) continue
            val data = s.createInputStream().use { it.readBytes() }
            s.createOutputStream(COSName.FLATE_DECODE).use { it.write(data) }
        }
    }
}
