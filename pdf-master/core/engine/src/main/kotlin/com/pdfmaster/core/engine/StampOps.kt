package com.pdfmaster.core.engine

import android.content.Context
import com.pdfmaster.core.domain.Anchor
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.HeaderFooterSettings
import com.pdfmaster.core.domain.ImageElement
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.NoteElement
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.OverlayOps
import com.pdfmaster.core.domain.PageNumberSettings
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.core.domain.StampText
import com.pdfmaster.core.domain.TextElement
import com.pdfmaster.core.domain.WatermarkSettings
import com.tom_roush.harmony.awt.geom.AffineTransform
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import java.io.File
import kotlin.math.min

/** Turns stamp settings into overlay elements. Shared by the live preview and the export. */
object StampFactory {
    fun watermark(w: WatermarkSettings, page: SizePt): List<OverlayElement> {
        val alpha = (w.opacity.coerceIn(0.02f, 1f) * 255).toInt()
        val margin = min(page.width, page.height) * 0.05f
        val path = w.imagePath
        if (path != null) {
            val size = ImagePipeline.inspect(File(path)) ?: return emptyList()
            val iw = page.width * w.imageScale.coerceIn(0.05f, 1f)
            val ih = iw * size.second / size.first
            val b = StampText.rotatedBounds(iw, ih, w.rotation)
            val p = StampText.anchored(page, b.width, b.height, w.anchor, margin)
            val rect = RectPt.ofSize(p.x + (b.width - iw) / 2, p.y + (b.height - ih) / 2, iw, ih)
            return listOf(ImageElement("wm", path, rect, w.rotation, w.opacity.coerceIn(0.02f, 1f)))
        }
        if (w.text.isBlank()) return emptyList()
        val base = TextElement(
            "wm", w.text, 0f, 0f, 1f, w.fontSize, (w.color and 0xFFFFFF) or (alpha shl 24), w.font, w.bold, w.italic, align = HAlign.CENTER, rotation = w.rotation,
        )
        val m = OverlayRenderer.measure(base)
        val b = StampText.rotatedBounds(m.width, m.height, w.rotation)
        val p = StampText.anchored(page, b.width, b.height, w.anchor, margin)
        return listOf(base.copy(x = p.x + (b.width - m.width) / 2, y = p.y + (b.height - m.height) / 2, width = m.width))
    }

    fun pageNumber(s: PageNumberSettings, page: SizePt, position: Int): List<OverlayElement> {
        val e = TextElement("pn", StampText.pageNumber(s, position), 0f, 0f, 1f, s.fontSize, s.color)
        val m = OverlayRenderer.measure(e)
        val p = StampText.anchored(page, m.width, m.height, s.anchor, s.margin)
        return listOf(e.copy(x = p.x, y = p.y, width = m.width))
    }

    fun headerFooter(s: HeaderFooterSettings, page: SizePt, number: Int, total: Int, date: String): List<OverlayElement> {
        fun line(id: String, text: String, align: HAlign, top: Boolean): OverlayElement? {
            if (text.isBlank()) return null
            val e = TextElement(id, StampText.expand(text, number, total, date), s.margin, 0f, page.width - 2 * s.margin, s.fontSize, s.color, align = align)
            val h = OverlayRenderer.textHeight(e)
            return StampText.anchored(page, e.width, h, if (top) Anchor.TOP_LEFT else Anchor.BOTTOM_LEFT, s.margin).let { e.copy(y = it.y) }
        }
        return listOfNotNull(line("hd", s.header, s.headerAlign, true), line("ft", s.footer, s.footerAlign, false))
    }

    /** Everything drawn above the content of one page, except a watermark placed behind the text. */
    fun elements(spec: JobSpec.Stamp, page: SizePt, position: Int, pageIndex: Int, pageCount: Int): List<OverlayElement> =
        spec.watermark?.let { watermark(it, page) }.orEmpty() +
            spec.numbers?.let { pageNumber(it, page, position) }.orEmpty() +
            spec.headerFooter?.let { headerFooter(it, page, pageIndex + 1, pageCount, spec.dateText) }.orEmpty()
}

internal class Stamper(private val context: Context, private val files: PdfFiles) {
    fun stamp(spec: JobSpec.Stamp, target: File, ctx: JobContext): Int =
        files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
            val count = doc.numberOfPages
            val selected = (spec.pages ?: (0 until count).toList()).filter { it in 0 until count }.distinct().sorted()
            if (selected.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Select at least one page")
            val pages = doc.pages.toList()
            OverlayForms(context, files, doc, ctx.tempDir).use { overlays ->
                // A watermark looks the same on equally sized pages, so one shared form keeps the file small.
                val sizes = selected.map { pages[it].box.displayed }
                val distinct = sizes.distinct()
                val marks = spec.watermark?.let { w ->
                    distinct.zip(overlays.create(distinct.map { it to StampFactory.watermark(w, it) }, ctx.checkCancelled)).toMap()
                }.orEmpty()
                val rest = spec.copy(watermark = null)
                val texts = overlays.create(
                    selected.mapIndexed { i, p -> sizes[i] to StampFactory.elements(rest, sizes[i], i, p, count) }, ctx.checkCancelled,
                )
                selected.forEachIndexed { i, p ->
                    ctx.checkCancelled()
                    PdfFiles.guard {
                        marks[sizes[i]]?.let { place(doc, pages[p], it, spec.watermark?.behindContent == true) }
                        texts[i]?.let { place(doc, pages[p], it, false) }
                    }
                    ctx.progress(i + 1, selected.size + 1)
                }
                files.save(doc, target, ctx)
                ctx.progress(selected.size + 1, selected.size + 1)
            }
            count
        }

    fun annotate(spec: JobSpec.Annotate, target: File, ctx: JobContext): Int =
        files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
            val pages = doc.pages.toList()
            val work = pages.indices.mapNotNull { p ->
                val known = if (spec.lifted) Annotations.read(pages[p], p) else emptyList()
                val elements = spec.overlays[p].orEmpty()
                if (known.isEmpty() && elements.isEmpty()) null else PageWork(pages[p], known, elements, spec.editable)
            }
            OverlayForms(context, files, doc, ctx.tempDir).use { overlays ->
                // First one drawing per page, then one for every annotation.
                val single = work.flatMap { w -> w.annotations.filter { it !is NoteElement }.map { w.page.box.displayed to listOf(it) } }
                val forms = overlays.create(work.map { it.page.box.displayed to it.drawn } + single, ctx.checkCancelled)
                val own = forms.drop(work.size).iterator()
                val noteLooks = HashMap<Pair<Int, Int>, PDAppearanceStream>()
                work.forEachIndexed { i, w ->
                    ctx.checkCancelled()
                    PdfFiles.guard {
                        if (w.flat.isNotEmpty()) Flattener(doc).flatten(w.page) { a -> w.flat.any { it === a.cosObject } }
                        forms[i]?.let { place(doc, w.page, it, false) }
                        if (w.gone.isNotEmpty()) w.page.annotations = Annotations.without(w.page.annotations, w.gone)
                        for (e in w.annotations) {
                            val old = w.changed[e.id]
                            val d = old ?: COSDictionary()
                            if (e is NoteElement) writeNote(doc, w.page, d, e, noteLooks) else own.next()?.let { Annotations.write(d, w.page, e, it) }
                            if (old == null) w.page.annotations = w.page.annotations + PDAnnotation.createAnnotation(d)
                        }
                    }
                    ctx.progress(i + 1, work.size + 1)
                }
                files.save(doc, target, ctx)
                ctx.progress(work.size + 1, work.size + 1)
            }
            pages.size
        }

    /** Takes the colour out of the annotations the editor can describe. Returns false, and writes nothing, when there are none. */
    fun grayAnnotations(source: SourceFile, target: File, ctx: JobContext): Boolean {
        var changed = false
        val overlays = files.openForEditing(File(source.path), ctx.tempDir).use { doc ->
            doc.pages.mapIndexed { p, page ->
                p to Annotations.read(page, p).map { k ->
                    val c = OverlayOps.colorOf(k.element)
                    if (c == null || c == OverlayOps.gray(c)) k.element else OverlayOps.withColor(k.element, OverlayOps.gray(c)).also { changed = true }
                }
            }.toMap()
        }
        if (changed) annotate(JobSpec.Annotate(source, overlays, "", editable = true, lifted = true), target, ctx)
        return changed
    }

    /** What has to happen on one page. Annotations that were not changed are not touched. */
    private class PageWork(val page: PDPage, known: List<Annotations.Known>, elements: List<OverlayElement>, editable: Boolean) {
        /** Drawn into the page. */
        val drawn = ArrayList<OverlayElement>()
        /** Written as annotations. */
        val annotations = ArrayList<OverlayElement>()
        /** Existing annotations that are rewritten, by element. */
        val changed = HashMap<String, COSDictionary>()
        /** Existing annotations that become part of the page as they are. */
        val flat = ArrayList<COSDictionary>()
        val gone = ArrayList<COSDictionary>()

        init {
            val before = known.associateBy { it.element.id }
            val left = elements.mapTo(HashSet()) { it.id }
            known.filter { it.element.id !in left }.forEach { gone += it.dict }
            for (e in elements) {
                val old = before[e.id]
                val annotation = e is NoteElement || old?.hasComment == true || editable && !Annotations.isFixed(e)
                when {
                    annotation && old?.element == e -> Unit
                    annotation -> {
                        annotations += e
                        old?.let { changed[e.id] = it.dict }
                    }
                    old?.element == e -> flat += old.dict
                    else -> {
                        drawn += e
                        old?.let { gone += it.dict }
                    }
                }
            }
        }
    }

    private fun place(doc: PDDocument, page: PDPage, form: PDFormXObject, behind: Boolean) {
        val mode = if (behind) PDPageContentStream.AppendMode.PREPEND else PDPageContentStream.AppendMode.APPEND
        // Resetting the context protects against pages that leave a changed coordinate system behind.
        PDPageContentStream(doc, page, mode, true, !behind).use { cs ->
            cs.saveGraphicsState()
            cs.transform(PageTransform.displayedToUser(page.box).toBox())
            val b = form.bBox
            cs.transform(com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(-b.lowerLeftX, -b.lowerLeftY))
            cs.drawForm(form)
            cs.restoreGraphicsState()
        }
    }

    /** A real, standard sticky note with its own icon, so every viewer shows it and its text stays editable. */
    private fun writeNote(doc: PDDocument, page: PDPage, d: COSDictionary, e: NoteElement, looks: HashMap<Pair<Int, Int>, PDAppearanceStream>) {
        val box = page.box
        val m = PageTransform.displayedToUser(box)
        val shown = box.displayed
        val s = NoteElement.SIZE
        val (x1, y1) = m.map(e.x.toDouble(), (shown.height - e.y).toDouble())
        val (x2, y2) = m.map((e.x + s).toDouble(), (shown.height - e.y - s).toDouble())
        Annotations.common(d, page, e, PDRectangle(min(x1, x2).toFloat(), min(y1, y2).toFloat(), s, s))
        d.setName(COSName.SUBTYPE, "Text")
        d.setName(COSName.NAME, PDAnnotationText.NAME_NOTE)
        d.setString(COSName.CONTENTS, e.text)
        d.removeItem(COSName.getPDFName("RC"))
        d.removeItem(COSName.AS)
        val look = looks.getOrPut(e.color to box.rotation) {
            PDAppearanceStream(doc).apply {
                bBox = PDRectangle(s, s)
                // Counter-rotate so the icon is upright on rotated pages.
                setMatrix(AffineTransform.getRotateInstance(Math.toRadians(box.rotation.toDouble())))
                resources = com.tom_roush.pdfbox.pdmodel.PDResources()
                PDPageContentStream(doc, this).use { cs ->
                    cs.fillColor(e.color)
                    cs.addRect(0.5f, 0.5f, s - 1, s - 1)
                    cs.fill()
                    val ink = 0xFF3A2E05.toInt()
                    cs.strokeColor(if (e.color == OverlayOps.gray(e.color)) OverlayOps.gray(ink) else ink)
                    cs.setLineWidth(1.3f)
                    for (i in 0..2) {
                        cs.moveTo(5f, s - 6.5f - i * 4.5f)
                        cs.lineTo(if (i == 2) 13f else 17f, s - 6.5f - i * 4.5f)
                        cs.stroke()
                    }
                }
            }
        }
        d.setItem(COSName.AP, COSDictionary().apply { setItem(COSName.N, look) })
    }
}
