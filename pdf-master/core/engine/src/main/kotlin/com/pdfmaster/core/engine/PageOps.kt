package com.pdfmaster.core.engine

import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.PageBox
import com.pdfmaster.core.domain.PageRef
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.normalizeRotation
import com.tom_roush.harmony.awt.geom.AffineTransform
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDPageTree
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import java.io.Closeable
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap

private val INHERITABLE = listOf(COSName.RESOURCES, COSName.MEDIA_BOX, COSName.CROP_BOX, COSName.ROTATE)

/** Copies attributes inherited from parent nodes into the page itself, so it can move to another tree safely. */
internal fun materialize(page: COSDictionary) {
    for (key in INHERITABLE) {
        if (page.getDictionaryObject(key) == null) PDPageTree.getInheritableAttribute(page, key)?.let { page.setItem(key, it) }
    }
}

private fun identitySet(): MutableSet<COSBase> = Collections.newSetFromMap(IdentityHashMap())

/** Reorders, rotates, duplicates, removes, merges and inserts pages without touching page content. */
internal class Assembler(private val files: PdfFiles) {
    fun run(spec: JobSpec.Assemble, target: File, ctx: JobContext) {
        if (spec.pages.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "The document needs at least one page")
        val used = spec.pages.filterIsInstance<PageRef.Source>().map { it.source }.distinct().sorted()
        val opened = ArrayList<PDDocument>()
        try {
            if (used.isEmpty()) opened += files.newDocument(ctx.tempDir)
            for (i in used) {
                ctx.checkCancelled()
                opened += files.openForEditing(File(spec.sources[i].path), ctx.tempDir)
            }
            val dest = opened[0]
            val offsets = HashMap<Int, Int>()
            val merger = PDFMergerUtility()
            opened.forEachIndexed { n, doc ->
                ctx.checkCancelled()
                if (used.isNotEmpty()) offsets[used[n]] = dest.numberOfPages.takeIf { n > 0 } ?: 0
                if (n > 0) PdfFiles.guard { merger.appendDocument(dest, doc) }
                ctx.progress(n + 1, opened.size + 1)
            }
            PdfFiles.guard { arrange(dest, spec.pages, offsets, ctx) }
            files.save(dest, target, ctx)
            ctx.progress(opened.size + 1, opened.size + 1)
        } finally {
            opened.forEach { runCatching { it.close() } }
        }
    }

    private fun arrange(doc: PDDocument, refs: List<PageRef>, offsets: Map<Int, Int>, ctx: JobContext) {
        val all = doc.pages.map { it.cosObject }
        all.forEach(::materialize)
        val tree = COSDictionary()
        val kids = COSArray()
        val used = identitySet()
        refs.forEach { ref ->
            ctx.checkCancelled()
            val dict = when (ref) {
                is PageRef.Blank -> PDPage(PDRectangle(ref.size.width, ref.size.height)).cosObject.apply {
                    setInt(COSName.ROTATE, normalizeRotation(ref.rotation))
                }
                is PageRef.Source -> {
                    val original = all.getOrNull((offsets[ref.source] ?: 0) + ref.page)
                        ?: throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "A selected page no longer exists")
                    val base = normalizeRotation(original.getInt(COSName.ROTATE, 0))
                    val d = if (used.add(original)) original else copyPage(original)
                    if (ref.rotation != 0 || d !== original) pendingRotation += d to normalizeRotation(base + ref.rotation)
                    d
                }
            }
            dict.setItem(COSName.PARENT, tree)
            kids.add(dict)
        }
        // Applied afterwards so that duplicates are always measured against the original rotation.
        pendingRotation.forEach { (d, r) -> d.setInt(COSName.ROTATE, r) }
        pendingRotation.clear()
        tree.setItem(COSName.TYPE, COSName.PAGES)
        tree.setItem(COSName.KIDS, kids)
        tree.setInt(COSName.COUNT, kids.size())
        val catalog = doc.documentCatalog.cosObject
        val outline = doc.documentCatalog.documentOutline
        val removed = all.filter { it !in used }
        val unchanged = removed.isEmpty() && kids.size() == all.size && (0 until kids.size()).all { kids.getObject(it) === all[it] }
        if (outline != null && removed.isNotEmpty()) pruneOutline(doc, outline, used)
        catalog.setItem(COSName.PAGES, tree)
        if (!unchanged) catalog.removeItem(COSName.getPDFName("PageLabels"))
        if (removed.isNotEmpty()) {
            dropFields(catalog, removed)
            // Structure tags can repeat the text of removed pages.
            catalog.removeItem(COSName.STRUCT_TREE_ROOT)
            catalog.removeItem(COSName.getPDFName("MarkInfo"))
            // Links elsewhere may still reference a removed page; emptying it guarantees its content is not saved.
            removed.forEach { it.clear() }
        }
    }

    private val pendingRotation = ArrayList<Pair<COSDictionary, Int>>()

    private fun copyPage(original: COSDictionary): COSDictionary {
        val copy = COSDictionary(original)
        (original.getDictionaryObject(COSName.ANNOTS) as? COSArray)?.let { annots ->
            val list = COSArray()
            for (i in 0 until annots.size()) {
                val a = annots.getObject(i) as? COSDictionary ?: continue
                if (a.getCOSName(COSName.SUBTYPE) == COSName.getPDFName("Popup")) continue
                list.add(COSDictionary(a).apply {
                    setItem(COSName.P, copy)
                    removeItem(COSName.getPDFName("Popup"))
                })
            }
            copy.setItem(COSName.ANNOTS, list)
        }
        return copy
    }

    private fun dropFields(catalog: COSDictionary, removed: List<COSDictionary>) {
        val form = catalog.getDictionaryObject(COSName.ACRO_FORM) as? COSDictionary ?: return
        val widgets = identitySet()
        for (p in removed) (p.getDictionaryObject(COSName.ANNOTS) as? COSArray)?.let { a ->
            for (i in 0 until a.size()) a.getObject(i)?.let { widgets += it }
        }
        fun prune(list: COSArray, depth: Int) {
            for (i in list.size() - 1 downTo 0) {
                val f = list.getObject(i) as? COSDictionary ?: continue
                val kids = f.getDictionaryObject(COSName.KIDS) as? COSArray
                if (f in widgets) {
                    list.remove(i)
                } else if (kids != null && kids.size() > 0 && depth < 32) {
                    prune(kids, depth + 1)
                    if (kids.size() == 0) list.remove(i)
                }
            }
        }
        (form.getDictionaryObject(COSName.FIELDS) as? COSArray)?.let { prune(it, 0) }
        (form.getDictionaryObject(COSName.getPDFName("CO")) as? COSArray)?.let { prune(it, 0) }
    }

    private fun pruneOutline(doc: PDDocument, old: PDDocumentOutline, kept: Set<COSBase>) {
        val fresh = PDDocumentOutline()
        fun copy(from: PDOutlineNode, to: PDOutlineNode, depth: Int) {
            for (item in from.children()) {
                val page = runCatching { item.findDestinationPage(doc) }.getOrNull()
                val node = PDOutlineItem().apply { title = item.title ?: "" }
                if (depth < 32) copy(item, node, depth + 1)
                val keep = page != null && page.cosObject in kept
                if (!keep && !node.hasChildren()) continue
                if (keep) for (k in listOf(COSName.DEST, COSName.A, COSName.C, COSName.F)) {
                    item.cosObject.getItem(k)?.let { node.cosObject.setItem(k, it) }
                }
                to.addLast(node)
            }
        }
        val ok = runCatching { copy(old, fresh, 0) }.isSuccess
        doc.documentCatalog.documentOutline = if (ok && fresh.hasChildren()) fresh else null
    }
}

/** Writes page groups of one document into separate files. */
internal class Splitter(private val files: PdfFiles) {
    /** Calls [onPart] after each finished file. */
    fun run(spec: JobSpec.Split, ctx: JobContext, targetFor: (String) -> File, onPart: (File, Int) -> Unit) {
        if (spec.parts.isEmpty() || spec.parts.any { it.pages.isEmpty() }) {
            throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Every part needs at least one page")
        }
        files.openForEditing(File(spec.source.path), ctx.tempDir).use { src ->
            val pages = src.pages.toList()
            val flattener = Flattener(src)
            spec.parts.forEachIndexed { n, part ->
                ctx.checkCancelled()
                files.newDocument(ctx.tempDir).use { out ->
                    PdfFiles.guard {
                        out.documentInformation = src.documentInformation
                        for (i in part.pages) {
                            val p = pages.getOrNull(i) ?: throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "A selected page no longer exists")
                            materialize(p.cosObject)
                            // Form widgets point back to the whole form, so they become plain page content.
                            flattener.flatten(p) { it.subtype == "Widget" }
                            out.addPage(PDPage(standalone(p.cosObject)))
                        }
                    }
                    val target = targetFor(part.name)
                    files.save(out, target, ctx)
                    onPart(target, part.pages.size)
                }
                ctx.progress(n + 1, spec.parts.size)
            }
        }
    }

    /** Page copy without references to other pages, so each part contains only its own content. */
    private fun standalone(page: COSDictionary): COSDictionary {
        val copy = COSDictionary(page)
        for (k in listOf("Parent", "B", "StructParents", "Tabs", "PieceInfo")) copy.removeItem(COSName.getPDFName(k))
        val annots = page.getDictionaryObject(COSName.ANNOTS) as? COSArray ?: return copy
        val list = COSArray()
        for (i in 0 until annots.size()) {
            val a = annots.getObject(i) as? COSDictionary ?: continue
            val type = a.getNameAsString(COSName.SUBTYPE)
            if (type == "Popup" || type == "Widget") continue
            val c = COSDictionary(a)
            for (k in listOf("Popup", "IRT", "StructParent", "Parent")) c.removeItem(COSName.getPDFName(k))
            if (type == "Link") {
                val action = c.getDictionaryObject(COSName.A) as? COSDictionary
                // Internal jumps would drag their target pages into this file.
                if (action == null || action.getNameAsString(COSName.S) != "URI") continue
                c.removeItem(COSName.DEST)
            }
            c.setItem(COSName.P, copy)
            list.add(c)
        }
        if (list.size() > 0) copy.setItem(COSName.ANNOTS, list) else copy.removeItem(COSName.ANNOTS)
        return copy
    }
}

/** Draws annotation appearances (filled form fields, highlights, stamps) into the page so they survive page imports. */
internal class Flattener(private val doc: PDDocument) {
    private val done = identitySet()

    fun flatten(page: PDPage, which: (PDAnnotation) -> Boolean = { true }) {
        if (!done.add(page.cosObject)) return
        val annots = runCatching { page.annotations }.getOrNull() ?: return
        val drawn = annots.filter { which(it) && !it.isHidden && !it.isNoView && it.subtype != "Popup" && it.subtype != "Link" }
        if (drawn.isEmpty()) return
        val keep = annots.filterNot { a -> which(a) }
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            for (a in drawn) {
                val ap = runCatching { a.normalAppearanceStream }.getOrNull() ?: continue
                val rect = a.rectangle ?: continue
                val bbox = ap.bBox ?: continue
                val t = bbox.transform(ap.matrix)
                val b = android.graphics.RectF().also { t.computeBounds(it, true) }
                if (b.width() == 0f || b.height() == 0f) continue
                val m = AffineTransform()
                m.translate(rect.lowerLeftX.toDouble(), rect.lowerLeftY.toDouble())
                m.scale(rect.width / b.width().toDouble(), rect.height / b.height().toDouble())
                m.translate(-b.left.toDouble(), -minOf(b.top, b.bottom).toDouble())
                cs.saveGraphicsState()
                cs.transform(com.tom_roush.pdfbox.util.Matrix(m))
                cs.drawForm(ap)
                cs.restoreGraphicsState()
            }
        }
        page.annotations = keep
    }
}

/** Imports pages of [source] into [target] as vector forms and draws them anywhere on a sheet. */
internal class PageStamper(private val target: PDDocument, private val source: PDDocument) {
    private val util = LayerUtility(target)
    private val flattener = Flattener(source)
    private val forms = HashMap<Int, Pair<PDFormXObject, PageBox>>()

    private fun form(index: Int) = forms.getOrPut(index) {
        val page = source.getPage(index)
        flattener.flatten(page)
        val box = page.box
        val f = util.importPageAsForm(source, page)
        f.setMatrix(AffineTransform())
        f.bBox = PDRectangle(box.x, box.y, box.width, box.height)
        f to box
    }

    fun draw(cs: PDPageContentStream, page: Int, content: RectPt, rotation: Int, clip: RectPt?, sheetHeight: Float) {
        val (form, box) = form(page)
        cs.saveGraphicsState()
        if (clip != null) {
            cs.addRect(clip.left, sheetHeight - clip.bottom, clip.width, clip.height)
            cs.clip()
        }
        cs.transform(PageTransform.pageToSheet(box, rotation, content, sheetHeight).toBox())
        cs.drawForm(form)
        cs.restoreGraphicsState()
    }
}
