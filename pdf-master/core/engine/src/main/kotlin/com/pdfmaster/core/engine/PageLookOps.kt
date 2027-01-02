package com.pdfmaster.core.engine

import android.content.Context
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.OverlayOps
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.cropBox
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import java.io.File

/** Changes that concern how whole pages look, without touching the text and drawings on them. */
internal class PageLookOps(private val context: Context, private val files: PdfFiles) {
    /** Moves the page edges inwards. The content outside stays in the file but is no longer shown or printed. */
    fun crop(spec: JobSpec.Crop, target: File, ctx: JobContext): Int = files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
        if (spec.frames.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Nothing is cropped yet")
        PdfFiles.guard {
            doc.pages.forEachIndexed { i, page ->
                ctx.checkCancelled()
                spec.frames[i]?.let { f ->
                    val b = cropBox(page.box, f)
                    if (b.width < MIN_SIDE || b.height < MIN_SIDE) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "The cropped page would be too small")
                    page.cropBox = PDRectangle(b.x, b.y, b.width, b.height)
                    // Boxes for print shops must not reach beyond the new edges.
                    for (n in listOf("TrimBox", "BleedBox", "ArtBox")) page.cosObject.removeItem(COSName.getPDFName(n))
                }
                ctx.progress(i + 1, doc.numberOfPages)
            }
        }
        files.save(doc, target, ctx)
        doc.numberOfPages
    }

    /**
     * Shows every page in shades of gray. A layer that takes the colour strength to zero is laid over the page with the
     * PDF blend mode made for it, so text stays text, drawings stay sharp, and brightness is kept exactly.
     */
    fun grayscale(spec: JobSpec.Grayscale, target: File, ctx: JobContext): Pair<Int, List<String>> = files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
        var notes = 0
        PdfFiles.guard {
            val state = PDExtendedGraphicsState().apply { cosObject.setItem(COSName.BM, COSName.getPDFName("Saturation")) }
            doc.pages.forEachIndexed { i, page ->
                ctx.checkCancelled()
                drain(doc, page, state)
                if (hasColors(page, i)) notes++
                ctx.progress(i + 1, doc.numberOfPages)
            }
            if (doc.version < 1.4f) doc.version = 1.4f
        }
        files.save(doc, target, ctx)
        doc.numberOfPages to if (notes > 0) listOf("Comments and form fields on $notes ${if (notes == 1) "page" else "pages"} keep their colors.") else emptyList()
    }

    private fun drain(doc: PDDocument, page: PDPage, state: PDExtendedGraphicsState) {
        val box = page.mediaBox
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { c ->
            c.setGraphicsStateParameters(state)
            c.setNonStrokingColor(1f, 1f, 1f)
            c.addRect(box.lowerLeftX, box.lowerLeftY, box.width, box.height)
            c.fill()
        }
        // Blending has to happen in RGB and only among the contents of this page.
        page.cosObject.setItem(COSName.GROUP, COSDictionary().apply {
            setItem(COSName.TYPE, COSName.GROUP)
            setItem(COSName.S, COSName.TRANSPARENCY)
            setItem(COSName.getPDFName("CS"), COSName.DEVICERGB)
            setBoolean(COSName.getPDFName("I"), true)
        })
    }

    /** Annotations with an appearance, except those that are known to be gray. */
    private fun hasColors(page: PDPage, index: Int): Boolean {
        val a = page.cosObject.getDictionaryObject(COSName.ANNOTS) as? COSArray ?: return false
        val gray = Annotations.read(page, index).filter { k -> OverlayOps.colorOf(k.element).let { it != null && it == OverlayOps.gray(it) } }.map { it.dict }
        return (0 until a.size()).any { i -> (a.getObject(i) as? COSDictionary)?.let { d -> d.getDictionaryObject(COSName.AP) != null && gray.none { it === d } } == true }
    }

    /** PDFBox finds the objects of a file whose index is lost; writing them again creates a complete, valid index. */
    fun repair(spec: JobSpec.Repair, target: File, ctx: JobContext): Pair<Int, List<String>> {
        val source = File(spec.source.path)
        val readable = runCatching { PdfRenderSession.open(context, source).use { it.pageCount } }.getOrDefault(0)
        return files.openForEditing(source, ctx.tempDir).use { doc ->
            val n = PdfFiles.guard {
                // Pages without any usable description would make viewers refuse the whole file again.
                val broken = doc.pages.mapIndexedNotNull { i, p -> i.takeIf { runCatching { p.mediaBox.width > 0 && p.cosObject.size() > 0 }.getOrDefault(false).not() } }
                broken.asReversed().forEach { doc.removePage(it) }
                doc.pages.forEach { materialize(it.cosObject) }
                doc.numberOfPages
            }
            if (n == 0) throw PdfMasterException(ErrorCode.CORRUPTED)
            files.save(doc, target, ctx)
            ctx.progress(1, 1)
            n to listOf(if (n > readable) "$n ${if (n == 1) "page was" else "pages were"} recovered. Compare the result with what you expect, because lost data can’t be restored." else "The file structure was rebuilt with all $n ${if (n == 1) "page" else "pages"}.")
        }
    }

    private companion object {
        /** Smallest page side PDF viewers must support. */
        const val MIN_SIDE = 3f
    }
}
