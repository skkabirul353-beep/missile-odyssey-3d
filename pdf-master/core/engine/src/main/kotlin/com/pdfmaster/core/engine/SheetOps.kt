package com.pdfmaster.core.engine

import android.content.Context
import com.pdfmaster.core.domain.BookletPlanner
import com.pdfmaster.core.domain.CardMarks
import com.pdfmaster.core.domain.CardPlanner
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.ImageEdits
import com.pdfmaster.core.domain.ImageFilter
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.LayoutException
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.NupPlanner
import com.pdfmaster.core.domain.NupSettings
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.PageBox
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PrintPlanner
import com.pdfmaster.core.domain.PrintScale
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.Scaling
import com.pdfmaster.core.domain.SheetPlan
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.StampText
import com.pdfmaster.core.domain.TextElement
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.CCITTFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.File

/** Header, footer and sheet number of one N-up sheet. Used by both the preview and the export. */
object SheetDecorations {
    fun of(s: NupSettings, plan: SheetPlan, index: Int, total: Int): List<OverlayElement> {
        val t = s.text
        val out = ArrayList<OverlayElement>(2)
        val w = plan.contentArea.width
        fun text(id: String, value: String, y: Float, align: HAlign) =
            TextElement(id, value, plan.contentArea.left, y, w, t.fontSize, color = 0xFF344054.toInt(), align = align)
        if (t.header.isNotBlank()) {
            out += text("h", StampText.expand(t.header, index + 1, total, ""), plan.contentArea.top - t.fontSize * 1.7f, t.align)
        }
        val footer = listOf(t.footer.trim().let { StampText.expand(it, index + 1, total, "") }, if (t.numberSheets) "${index + 1} / $total" else "")
            .filter { it.isNotEmpty() }.joinToString("   ")
        if (footer.isNotEmpty()) out += text("f", footer, plan.contentArea.bottom + t.fontSize * 0.4f, t.align)
        return out
    }
}

internal fun PDPageContentStream.fillColor(argb: Int) =
    setNonStrokingColor((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

internal fun PDPageContentStream.strokeColor(argb: Int) =
    setStrokingColor((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

internal fun <T> planning(block: () -> T): T = try {
    block()
} catch (e: LayoutException) {
    throw PdfMasterException(ErrorCode.INVALID_SETTINGS, e.message, e)
}

/** N-up, booklet and card sheets. Page content stays vector because pages are embedded as form XObjects. */
internal class SheetComposer(private val context: Context, private val files: PdfFiles, private val budget: MemoryBudget) {
    fun nup(spec: JobSpec.Nup, target: File, ctx: JobContext): Int {
        val s = spec.settings
        return compose(spec.source.path, target, ctx, { sizeOf -> NupPlanner.plan(spec.pages, s, sizeOf) }, s.background, { i, plan, n ->
            SheetDecorations.of(s, plan, i, n)
        }) { cs, plan ->
            if (s.border && s.borderWidth > 0f) {
                cs.strokeColor(s.borderColor)
                cs.setLineWidth(s.borderWidth)
                for (p in plan.placements) {
                    cs.addRect(p.cell.left, plan.size.height - p.cell.bottom, p.cell.width, p.cell.height)
                    cs.stroke()
                }
            }
        }
    }

    fun booklet(spec: JobSpec.Booklet, target: File, ctx: JobContext): Int {
        val s = spec.settings
        return compose(spec.source.path, target, ctx, { sizeOf -> BookletPlanner.plan(spec.pages, s, sizeOf) }, 0xFFFFFFFF.toInt(), { _, _, _ -> emptyList() }) { cs, plan ->
            if (s.foldLine) {
                cs.strokeColor(0xFFB0B7C3.toInt())
                cs.setLineWidth(0.4f)
                cs.setLineDashPattern(floatArrayOf(4f, 4f), 0f)
                if (plan.size.isLandscape) {
                    cs.moveTo(plan.size.width / 2, 0f)
                    cs.lineTo(plan.size.width / 2, plan.size.height)
                } else {
                    cs.moveTo(0f, plan.size.height / 2)
                    cs.lineTo(plan.size.width, plan.size.height / 2)
                }
                cs.stroke()
            }
        }
    }

    /** One page on each sheet of the paper the user chose in the print window. */
    fun print(source: File, pages: List<Int>, paper: SizePt, margins: Margins, scale: PrintScale, target: File, ctx: JobContext): Int =
        compose(source.path, target, ctx, { sizeOf -> PrintPlanner.plan(pages.map(sizeOf), paper, margins, scale) }, 0xFFFFFFFF.toInt(), { _, _, _ -> emptyList() }) { _, _ -> }

    private fun compose(
        source: String,
        target: File,
        ctx: JobContext,
        planner: ((Int) -> SizePt) -> List<SheetPlan>,
        background: Int,
        decorate: (Int, SheetPlan, Int) -> List<OverlayElement>,
        after: (PDPageContentStream, SheetPlan) -> Unit,
    ): Int = files.openForEditing(File(source), ctx.tempDir).use { src ->
        files.newDocument(ctx.tempDir).use { out ->
            val count = src.numberOfPages
            val plans = planning {
                planner { i ->
                    if (i !in 0 until count) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "A selected page no longer exists")
                    src.getPage(i).box.displayed
                }
            }
            if (plans.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Select at least one page")
            OverlayForms(context, files, src, ctx.tempDir).use { missing -> OverlayForms(context, files, out, ctx.tempDir).use { overlays ->
                PdfFiles.guard { FormOps(context, files).complete(src, missing, ctx.checkCancelled) }
                val deco = overlays.create(plans.mapIndexed { i, p -> p.size to decorate(i, p, plans.size) }, ctx.checkCancelled)
                val stamper = PageStamper(out, src)
                plans.forEachIndexed { i, plan ->
                    ctx.checkCancelled()
                    PdfFiles.guard {
                        val page = PDPage(PDRectangle(plan.size.width, plan.size.height))
                        out.addPage(page)
                        PDPageContentStream(out, page, PDPageContentStream.AppendMode.OVERWRITE, true).use { cs ->
                            if (background and 0xFFFFFF != 0xFFFFFF) {
                                cs.fillColor(background)
                                cs.addRect(0f, 0f, plan.size.width, plan.size.height)
                                cs.fill()
                            }
                            for (p in plan.placements) {
                                stamper.draw(cs, p.pageIndex, p.content, p.rotation, p.cell.takeIf { p.clipToCell }, plan.size.height)
                            }
                            after(cs, plan)
                            deco[i]?.let { cs.drawForm(it) }
                        }
                    }
                    ctx.progress(i + 1, plans.size + 1)
                }
                files.save(out, target, ctx)
                ctx.progress(plans.size + 1, plans.size + 1)
            } }
            plans.size
        }
    }

    fun cards(spec: JobSpec.Cards, target: File, ctx: JobContext): Int = files.newDocument(ctx.tempDir).use { out ->
        val s = spec.settings
        val plans = planning {
            CardPlanner.plan(spec.images.map { it.editedSize().let { (w, h) -> SizePt(w.toFloat(), h.toFloat()) } }, s)
        }
        if (plans.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Add at least one picture")
        val embedder = ImageEmbedder(out, budget)
        val cache = HashMap<Int, ImageEmbedder.Embedded>()
        plans.forEachIndexed { i, plan ->
            ctx.checkCancelled()
            PdfFiles.guard {
                val page = PDPage(PDRectangle(plan.size.width, plan.size.height))
                out.addPage(page)
                PDPageContentStream(out, page, PDPageContentStream.AppendMode.OVERWRITE, true).use { cs ->
                    for (p in plan.placements) {
                        // 600 dpi at the printed size is beyond what home printers can resolve.
                        val side = (maxOf(p.content.width, p.content.height) / 72f * 600f).toInt().coerceAtLeast(200)
                        val img = cache.getOrPut(p.pageIndex) { embedder.embed(spec.images[p.pageIndex], 92, side, true, 0xFFFFFFFF.toInt()) }
                        img.draw(cs, p.content, p.cell, plan.size.height)
                    }
                    if (s.marks != CardMarks.NONE) {
                        cs.strokeColor(0xFF667085.toInt())
                        cs.setLineWidth(0.35f)
                        if (s.marks == CardMarks.CUT_LINES) cs.setLineDashPattern(floatArrayOf(3f, 2f), 0f)
                        for (l in CardPlanner.marks(plan, s.marks)) {
                            cs.moveTo(l.x1, plan.size.height - l.y1)
                            cs.lineTo(l.x2, plan.size.height - l.y2)
                        }
                        cs.stroke()
                    }
                }
            }
            ctx.progress(i + 1, plans.size + 1)
        }
        files.save(out, target, ctx)
        ctx.progress(plans.size + 1, plans.size + 1)
        plans.size
    }
}

/** Embeds pictures, reusing the original JPEG data whenever nothing about the picture was changed. */
internal class ImageEmbedder(private val doc: PDDocument, private val budget: MemoryBudget) {
    class Embedded(private val image: PDImageXObject, private val rotation: Int) {
        fun draw(cs: PDPageContentStream, content: RectPt, clip: RectPt, sheetHeight: Float) {
            cs.saveGraphicsState()
            cs.addRect(clip.left, sheetHeight - clip.bottom, clip.width, clip.height)
            cs.clip()
            // Images occupy the unit square, so a 1×1 "page" gives the right matrix.
            cs.drawImage(image, PageTransform.pageToSheet(PageBox(0f, 0f, 1f, 1f, rotation), 0, content, sheetHeight).toBox())
            cs.restoreGraphicsState()
        }
    }

    fun embed(item: ImageItem, quality: Int, maxSide: Int, keepJpeg: Boolean, background: Int): Embedded {
        val file = File(item.path)
        if (!file.isFile) throw PdfMasterException(ErrorCode.IMAGE_FAILED, item.name)
        val onlyTurned = item.edits.copy(rotation = 0) == ImageEdits.NONE
        if (keepJpeg && onlyTurned && file.length() < MAX_RAW) {
            val upright = when (ImagePipeline.exif(file)) { 0, 1 -> 0; 3 -> 180; 6 -> 90; 8 -> 270; else -> -1 }
            val fits = maxSide <= 0 || maxOf(item.width, item.height) <= maxSide
            if (upright >= 0 && fits) {
                val raw = file.readBytes()
                val info = Jpeg.info(raw)
                // CMYK files are often stored inverted and need a real conversion.
                if (info != null && (info.components == 3 || info.components == 1)) {
                    return Embedded(JPEGFactory.createFromByteArray(doc, Jpeg.stripMetadata(raw)), upright + item.edits.rotation)
                }
            }
        }
        val bmp = ImagePipeline.render(item, budget.maxPixels(), maxSide, background)
        try {
            if (item.edits.filter == ImageFilter.BLACK_WHITE) {
                // One bit per pixel stays sharp and is far smaller than JPEG.
                runCatching { return Embedded(CCITTFactory.createFromImage(doc, bmp), 0) }
                return Embedded(LosslessFactory.createFromImage(doc, bmp), 0)
            }
            return Embedded(JPEGFactory.createFromByteArray(doc, ImagePipeline.jpeg(bmp, quality)), 0)
        } finally {
            bmp.recycle()
        }
    }

    private companion object {
        const val MAX_RAW = 60L * 1024 * 1024
    }
}

internal class ImagePdfWriter(private val files: PdfFiles, private val budget: MemoryBudget) {
    fun run(spec: JobSpec.ImagesToPdf, target: File, ctx: JobContext): Int = files.newDocument(ctx.tempDir).use { out ->
        if (spec.images.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Add at least one picture")
        val s = spec.settings
        val embedder = ImageEmbedder(out, budget)
        spec.images.forEachIndexed { i, item ->
            ctx.checkCancelled()
            PdfFiles.guard {
                val (size, content, clip) = place(item, s)
                val img = embedder.embed(item, s.quality, s.maxSide, s.keepOriginalJpeg, s.background)
                val page = PDPage(PDRectangle(size.width, size.height))
                out.addPage(page)
                PDPageContentStream(out, page, PDPageContentStream.AppendMode.OVERWRITE, true).use { cs ->
                    if (s.background and 0xFFFFFF != 0xFFFFFF) {
                        cs.fillColor(s.background)
                        cs.addRect(0f, 0f, size.width, size.height)
                        cs.fill()
                    }
                    img.draw(cs, content, clip, size.height)
                }
            }
            ctx.progress(i + 1, spec.images.size + 1)
        }
        files.save(out, target, ctx)
        ctx.progress(spec.images.size + 1, spec.images.size + 1)
        spec.images.size
    }

    companion object {
        /** Page size, picture rectangle and clip area for one picture. */
        fun place(item: ImageItem, s: com.pdfmaster.core.domain.ImagePdfSettings): Triple<SizePt, RectPt, RectPt> = planning {
            val (w, h) = item.editedSize()
            // Pictures have no physical size; 150 dpi gives sensible page sizes for phone photos.
            val natural = SizePt(w * 72f / 150f, h * 72f / 150f)
            val m = s.margins
            val size = s.paper?.let { p ->
                val o = if (!s.autoOrientation) s.orientation else
                    if (w > h) com.pdfmaster.core.domain.Orientation.LANDSCAPE else com.pdfmaster.core.domain.Orientation.PORTRAIT
                p.oriented(o)
            } ?: run {
                val k = minOf(1f, 14000f / maxOf(natural.width, natural.height))
                SizePt(natural.width * k + m.left + m.right, natural.height * k + m.top + m.bottom)
            }
            val area = RectPt(m.left, m.top, size.width - m.right, size.height - m.bottom)
            if (area.width < 10f || area.height < 10f) throw LayoutException("Margins leave no room for the picture")
            val content = Scaling.place(natural, area, if (s.paper == null) com.pdfmaster.core.domain.ScaleMode.FIT else s.scaleMode, s.hAlign, s.vAlign)
            Triple(size, content, area)
        }
    }
}

/** Page size, picture rectangle and clip area of one picture page. Public so that previews use the exporter's own maths. */
object ImagePagePlan {
    fun place(item: ImageItem, s: com.pdfmaster.core.domain.ImagePdfSettings): Triple<SizePt, RectPt, RectPt> = ImagePdfWriter.place(item, s)
}
