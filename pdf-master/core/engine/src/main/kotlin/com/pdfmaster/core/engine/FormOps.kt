package com.pdfmaster.core.engine

import android.content.Context
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FieldKind
import com.pdfmaster.core.domain.FieldOption
import com.pdfmaster.core.domain.FieldPlace
import com.pdfmaster.core.domain.FormField
import com.pdfmaster.core.domain.FormInfo
import com.pdfmaster.core.domain.FormRules
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.TextElement
import com.pdfmaster.core.domain.XfaForm
import com.tom_roush.harmony.awt.geom.AffineTransform
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.fixup.processor.AcroFormDefaultsProcessor
import com.tom_roush.pdfbox.pdmodel.fixup.processor.AcroFormOrphanWidgetsProcessor
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceEntry
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDSignatureField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDVariableText
import java.io.File
import java.util.IdentityHashMap
import kotlin.math.abs

private val V = COSName.V
private val OPT = COSName.getPDFName("Opt")
private val INDEX = COSName.getPDFName("I")
private val TOP_INDEX = COSName.getPDFName("TI")
private val OFF = COSName.getPDFName("Off")

/** Finds the fields of a document and describes them. */
internal class FormReader(private val doc: PDDocument) {
    /** One button of a check box or a group, and the name of its “on” state. */
    class Button(val widget: PDAnnotationWidget, val state: String, val label: String)

    private val pages = IdentityHashMap<COSBase, Int>().also { m ->
        doc.pages.forEachIndexed { i, p -> runCatching { p.annotations }.getOrNull()?.forEach { m[it.cosObject] = i } }
    }

    val acro: PDAcroForm? = run {
        if (doc.documentCatalog.cosObject.getDictionaryObject(COSName.ACRO_FORM) is COSDictionary) {
            val a = doc.documentCatalog.getAcroForm(null)
            if (a != null && (a.fields.isEmpty() || a.needAppearances)) {
                addDefaults()
                runCatching { AcroFormOrphanWidgetsProcessor(doc).process() }
            }
            a
        } else null
    }

    /** Supplies the font and text style that some writers forget. Only needed for drawing, because loading the fonts takes a moment. */
    fun addDefaults() { runCatching { AcroFormDefaultsProcessor(doc).process() } }

    val fields: List<PDTerminalField> by lazy {
        val out = ArrayList<PDTerminalField>()
        acro?.fieldTree?.let { t -> for (f in t) { if (out.size >= MAX_FIELDS) break; if (f is PDTerminalField) out += f } }
        out
    }

    fun info(): FormInfo {
        val a = acro ?: return FormInfo(emptyList())
        var unsupported = 0
        val found = LinkedHashMap<String, FormField>()
        for (f in fields) {
            val places = places(f)
            if (places.isEmpty() || f is PDButton && f.isPushButton) continue
            val d = runCatching { describe(f, places) }.getOrNull()
            if (d == null) unsupported++ else found.merge(d.name, d) { x, y -> x.copy(places = x.places + y.places) }
        }
        val order = found.values.sortedWith(compareBy { it.page })
        val root = doc.documentCatalog.cosObject
        val names = root.getDictionaryObject(COSName.NAMES) as? COSDictionary
        val scripts = names?.containsKey(COSName.getPDFName("JavaScript")) == true || a.cosObject.containsKey(COSName.getPDFName("CO")) ||
            fields.any { f -> f !is PDButton && (f.cosObject.containsKey(COSName.AA) || f.widgets.any { it.cosObject.containsKey(COSName.AA) }) }
        return FormInfo(
            order, if (!a.hasXFA()) XfaForm.NONE else if (order.isEmpty()) XfaForm.ONLY else XfaForm.WITH_FIELDS,
            runCatching { doc.signatureDictionaries.isNotEmpty() }.getOrDefault(false), scripts, unsupported,
        )
    }

    private fun place(w: PDAnnotationWidget, option: String?): FieldPlace? {
        if (w.isHidden || w.isNoView) return null
        val i = pages[w.cosObject] ?: return null
        val r = runCatching { w.rectangle }.getOrNull() ?: return null
        if (r.width <= 0f || r.height <= 0f) return null
        return FieldPlace(i, PageTransform.userRectToDisplayed(doc.getPage(i).box, r.lowerLeftX, r.lowerLeftY, r.upperRightX, r.upperRightY), option)
    }

    private fun places(f: PDTerminalField): List<FieldPlace> =
        if (f is PDButton && !f.isPushButton) buttons(f).mapNotNull { place(it.widget, it.state) } else f.widgets.mapNotNull { place(it, null) }

    fun buttons(f: PDButton): List<Button> {
        val labels = when (val o = f.cosObject.getDictionaryObject(OPT)) {
            is COSArray -> List(o.size()) { (o.getObject(it) as? COSString)?.string }
            is COSString -> listOf(o.string)
            else -> emptyList()
        }
        return f.widgets.mapIndexed { i, w ->
            val states = (w.cosObject.getDictionaryObject(COSName.AP) as? COSDictionary)?.getDictionaryObject(COSName.N).let { n -> if (n is COSDictionary && n !is COSStream) n.keySet().map { it.name }.filter { it != "Off" } else emptyList() }
            val state = states.firstOrNull() ?: if (f is PDRadioButton || f.widgets.size > 1) "$i" else "Yes"
            Button(w, state, labels.getOrNull(i)?.ifBlank { null } ?: state)
        }
    }

    private fun describe(f: PDTerminalField, places: List<FieldPlace>): FormField? {
        val name = f.fullyQualifiedName?.ifEmpty { null } ?: return null
        val base = FormField(name, label(f), FieldKind.TEXT, emptyList(), places, readOnly = f.isReadOnly, required = f.isRequired)
        return when (f) {
            is PDTextField -> if (f.isPassword || f.isFileSelect) null else base.copy(
                values = listOf(f.value.orEmpty().replace("\r\n", "\n").replace('\r', '\n')).filter { it.isNotEmpty() },
                multiline = f.isMultiline, maxLength = f.maxLen.coerceAtLeast(0),
            )
            is PDChoice -> {
                val stored = f.optionsExportValues
                val labels = f.optionsDisplayValues
                base.copy(
                    kind = if (f is PDComboBox) FieldKind.CHOICE else FieldKind.LIST, values = f.value.filter { it.isNotEmpty() },
                    options = stored.mapIndexed { i, v -> FieldOption(v, labels.getOrNull(i) ?: v) }.take(MAX_OPTIONS),
                    custom = f is PDComboBox && f.isEdit, multiple = f.isMultiSelect,
                )
            }
            is PDButton -> {
                val b = buttons(f)
                val options = b.distinctBy { it.state }.map { FieldOption(it.state, it.label) }
                val on = f.cosObject.getDictionaryObject(V).let { (it as? COSName)?.name ?: (it as? COSString)?.string } ?: b.firstOrNull { it.widget.cosObject.getCOSName(COSName.AS)?.name == it.state }?.state
                val group = f is PDRadioButton || options.size > 1
                base.copy(
                    kind = if (group) FieldKind.RADIO else FieldKind.CHECK, options = options,
                    values = listOfNotNull(on).filter { v -> options.any { it.value == v } }, canClear = f !is PDRadioButton || f.fieldFlags and NO_TOGGLE == 0,
                )
            }
            else -> null
        }
    }

    /** The author's description, or the last part of the name in a readable form. */
    private fun label(f: PDField): String = f.alternateFieldName?.trim()?.ifEmpty { null } ?: f.partialName.orEmpty().replace(Regex("\\[\\d+]"), "").replace(Regex("[_\\s]+"), " ").replace(Regex("(?<=[a-z])(?=[A-Z])"), " ").trim().ifEmpty { "Field" }.replaceFirstChar { it.uppercase() }

    companion object {
        const val MAX_FIELDS = 5000
        const val MAX_OPTIONS = 2000
        private const val NO_TOGGLE = 1 shl 14
    }
}

/** Writes values into a form and draws them the way the form wants them. */
internal class FormOps(private val context: Context, private val files: PdfFiles) {
    fun fill(spec: JobSpec.FillForm, target: File, ctx: JobContext): Int = files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
        OverlayForms(context, files, doc, ctx.tempDir).use { overlays ->
            PdfFiles.guard {
                val reader = FormReader(doc)
                val acro = reader.acro ?: throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "This document has no form")
                val known = reader.info().fields.associateBy { it.name }
                for ((name, values) in spec.values) {
                    val f = known[name] ?: throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "A field of this form no longer exists")
                    FormRules.problem(f, values.filter { it.isNotEmpty() })?.let { throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "${f.label}: $it") }
                }
                // Without this entry every program draws the fields again on its own, or shows none at all.
                val redraw = acro.needAppearances
                reader.addDefaults()
                acro.cosObject.removeItem(COSName.getPDFName("NeedAppearances"))
                val writer = FieldWriter(doc, acro, reader, overlays, ctx.checkCancelled)
                reader.fields.forEachIndexed { i, f ->
                    ctx.checkCancelled()
                    val d = known[f.fullyQualifiedName]
                    val values = spec.values[f.fullyQualifiedName]?.filter { it.isNotEmpty() }
                    if (d != null && values != null) writer.write(f, d, values) else if (d != null && (redraw || undrawn(f))) writer.draw(f, d, d.values)
                    ctx.progress(i + 1, reader.fields.size + 2)
                }
                if (acro.hasXFA()) acro.cosObject.removeItem(COSName.getPDFName("XFA"))
                // A promise of the original author's program about an unchanged file.
                doc.documentCatalog.cosObject.removeItem(COSName.PERMS)
                if (spec.flatten) {
                    val flattener = Flattener(doc)
                    for (p in doc.pages) { ctx.checkCancelled(); flattener.flatten(p) { it is PDAnnotationWidget } }
                    doc.documentCatalog.cosObject.removeItem(COSName.ACRO_FORM)
                }
            }
            files.save(doc, target, ctx)
            ctx.progress(1, 1)
            doc.numberOfPages
        }
    }

    /**
     * Draws the values of fields that come without a picture of themselves. Programs with a form filler show them anyway,
     * so they have to be in a print or a sheet too. Changes only the opened copy.
     */
    fun complete(doc: PDDocument, overlays: OverlayForms, checkCancelled: () -> Unit) {
        if (doc.documentCatalog.cosObject.getDictionaryObject(COSName.ACRO_FORM) !is COSDictionary) return
        val reader = FormReader(doc)
        val acro = reader.acro ?: return
        val redraw = acro.needAppearances
        val todo = reader.fields.filter { redraw || undrawn(it) }
        if (todo.isEmpty()) return
        val known = reader.info().fields.associateBy { it.name }
        reader.addDefaults()
        acro.cosObject.removeItem(COSName.getPDFName("NeedAppearances"))
        val writer = FieldWriter(doc, acro, reader, overlays, checkCancelled)
        for (f in todo) {
            checkCancelled()
            known[f.fullyQualifiedName]?.let { d -> runCatching { writer.draw(f, d, d.values) }.onFailure { if (it is kotlin.coroutines.cancellation.CancellationException) throw it } }
        }
    }

    private fun undrawn(f: PDTerminalField) = f.widgets.any { it.cosObject.getDictionaryObject(COSName.AP) == null }

    companion object {
        fun notes(spec: JobSpec.FillForm) = if (spec.flatten) listOf("The form is now part of the pages and can’t be filled in any more. The original still can.") else emptyList()
    }
}

private class FieldWriter(private val doc: PDDocument, private val acro: PDAcroForm, private val reader: FormReader, private val overlays: OverlayForms, private val checkCancelled: () -> Unit) {
    fun write(f: PDTerminalField, d: FormField, values: List<String>) {
        val c = f.cosObject
        when (f) {
            is PDTextField -> {
                val t = values.firstOrNull().orEmpty().replace("\r\n", "\n").replace('\r', '\n').let { if (f.isMultiline) it else it.replace('\n', ' ') }
                if (t.isEmpty()) c.removeItem(V) else c.setString(V, t)
                c.removeItem(COSName.getPDFName("RV"))
            }
            is PDChoice -> {
                when (values.size) {
                    0 -> c.removeItem(V)
                    1 -> c.setString(V, values[0])
                    else -> c.setItem(V, COSArray().apply { values.forEach { add(COSString(it)) } })
                }
                val at = values.map { v -> f.optionsExportValues.indexOf(v) }.filter { it >= 0 }.sorted()
                if (at.isEmpty() || f is PDComboBox) c.removeItem(INDEX) else c.setItem(INDEX, COSArray().apply { at.forEach { add(COSInteger.get(it.toLong())) } })
            }
            is PDButton -> if (values.isEmpty()) c.setItem(V, OFF) else c.setItem(V, COSName.getPDFName(values[0]))
            else -> return
        }
        draw(f, d, values)
    }

    fun draw(f: PDTerminalField, d: FormField, values: List<String>) {
        when (f) {
            is PDButton -> for (b in reader.buttons(f)) {
                ensureStates(b, f is PDRadioButton)
                b.widget.cosObject.setItem(COSName.AS, if (values.firstOrNull() == b.state) COSName.getPDFName(b.state) else OFF)
            }
            is PDVariableText -> {
                val shown = when (f) { is PDComboBox -> d.shown(values); is PDTextField -> f.value.orEmpty(); else -> "" }
                val lines = if (f is PDChoice && f !is PDComboBox) d.options.map { it.label } else listOf(shown)
                if (f is PDChoice && f !is PDComboBox) scrollTo(f, d, values)
                // Empty text needs no font. Otherwise the form's own one is best, if it has all the letters.
                if (!(canWrite(f, lines) && runCatching { ownFont(f, shown) }.isSuccess)) for (w in f.widgets) substitute(w, f, d, lines, values)
                if (f is PDTextField && f.isComb && f.maxLen in 2..1000) for (w in f.widgets) runCatching { cells(w, f.maxLen) }
            }
        }
    }

    private fun ownFont(f: PDVariableText, shown: String) {
        val stored = f.cosObject.getDictionaryObject(V)
        // PDFBox draws the stored value of a dropdown, but people should read the label that belongs to it.
        if (f is PDComboBox) { if (shown.isEmpty()) f.cosObject.removeItem(V) else f.cosObject.setString(V, shown) }
        try {
            acro.refreshAppearances(listOf<PDField>(f))
        } finally {
            if (stored == null) f.cosObject.removeItem(V) else f.cosObject.setItem(V, stored)
        }
    }

    /** The lines between the letters of a field with one box for each. */
    private fun cells(w: PDAnnotationWidget, n: Int) {
        val line = (w.borderStyle?.width ?: 1f).coerceIn(0f, 10f)
        val c = (w.cosObject.getDictionaryObject(COSName.MK) as? COSDictionary)?.getDictionaryObject(COSName.BC) as? COSArray ?: return
        val op = when (c.size()) { 1 -> "G"; 3 -> "RG"; 4 -> "K"; else -> return }
        val ap = w.normalAppearanceStream ?: return
        if (line == 0f) return
        val s = size(w)
        val lines = (1 until n).joinToString(" ") { "${s.width * it / n} 0 m ${s.width * it / n} ${s.height} l" }
        val old = ap.cosObject.createInputStream().use { it.readBytes() }
        ap.cosObject.createOutputStream(COSName.FLATE_DECODE).use { o ->
            o.write(old)
            o.write("\nq $line w ${c.toFloatArray().joinToString(" ")} $op $lines S Q\n".toByteArray(Charsets.US_ASCII))
        }
    }

    private class Style(val font: String?, val size: Float, val color: Int)

    private fun style(f: PDVariableText, w: PDAnnotationWidget): Style {
        val da = w.cosObject.getString(COSName.DA) ?: f.defaultAppearance ?: acro.defaultAppearance.orEmpty()
        val font = Regex("/(\\S+)\\s+(-?[\\d.]+)\\s+Tf").findAll(da).lastOrNull()
        fun n(s: String) = (s.toFloatOrNull() ?: 0f).coerceIn(0f, 1f)
        fun rgb(r: Float, g: Float, b: Float) = (0xFF shl 24) or ((r * 255).toInt() shl 16) or ((g * 255).toInt() shl 8) or (b * 255).toInt()
        val c = Regex("((?:[\\d.]+\\s+){1,4})(g|rg|k)(?=\\s|$)").findAll(da).lastOrNull()?.let { m ->
            val v = m.groupValues[1].trim().split(Regex("\\s+")).map(::n)
            when {
                m.groupValues[2] == "rg" && v.size >= 3 -> v.takeLast(3).let { rgb(it[0], it[1], it[2]) }
                m.groupValues[2] == "k" && v.size == 4 -> rgb((1 - v[0]) * (1 - v[3]), (1 - v[1]) * (1 - v[3]), (1 - v[2]) * (1 - v[3]))
                else -> v.last().let { rgb(it, it, it) }
            }
        } ?: 0xFF000000.toInt()
        return Style(font?.groupValues?.get(1), abs(font?.groupValues?.get(2)?.toFloatOrNull() ?: 0f), c)
    }

    private fun canWrite(f: PDVariableText, lines: List<String>): Boolean {
        val text = lines.joinToString("").filter { it != '\n' }
        if (text.isEmpty()) return true
        return f.widgets.all { w ->
            val name = style(f, w).font ?: return false
            val font = runCatching { (w.cosObject.getDictionaryObject(COSName.DR) as? COSDictionary)?.let { PDResources(it).getFont(COSName.getPDFName(name)) } ?: acro.defaultResources?.getFont(COSName.getPDFName(name)) }.getOrNull()
            // Fonts for other alphabets are usually stored with only the letters the author used.
            font != null && font !is PDType0Font && runCatching { font.encode(text) }.isSuccess
        }
    }

    private fun scrollTo(f: PDChoice, d: FormField, values: List<String>) {
        val first = d.options.indexOfFirst { it.value in values }
        val rows = f.widgets.minOf { w -> (w.rectangle.height / ((style(f, w).size.takeIf { it > 0 } ?: 12f) * 1.2f)).toInt() }.coerceAtLeast(1)
        if (first < rows) f.cosObject.removeItem(TOP_INDEX) else f.cosObject.setInt(TOP_INDEX, first)
    }

    // ---------------------------------------------------------------- appearances made here

    private fun turn(w: PDAnnotationWidget) = ((w.appearanceCharacteristics?.rotation ?: 0) % 360 + 360) % 360
    private fun size(w: PDAnnotationWidget) = w.rectangle.let { if (turn(w) % 180 == 0) SizePt(it.width, it.height) else SizePt(it.height, it.width) }

    /** Background and frame as the field describes them, then [draw]. */
    private fun appearance(w: PDAnnotationWidget, round: Boolean = false, draw: (PDPageContentStream, SizePt) -> Unit): PDAppearanceStream {
        val s = size(w)
        val r = w.rectangle
        val ap = PDAppearanceStream(doc)
        ap.resources = PDResources()
        ap.bBox = PDRectangle(s.width, s.height)
        val m = when (turn(w)) {
            90 -> AffineTransform.getTranslateInstance(r.width.toDouble(), 0.0)
            180 -> AffineTransform.getTranslateInstance(r.width.toDouble(), r.height.toDouble())
            270 -> AffineTransform.getTranslateInstance(0.0, r.height.toDouble())
            else -> AffineTransform()
        }
        m.rotate(Math.toRadians(turn(w).toDouble()))
        ap.setMatrix(m)
        PDPageContentStream(doc, ap).use { cs ->
            val mk = w.appearanceCharacteristics
            val line = (w.borderStyle?.width ?: 1f).coerceIn(0f, 10f)
            fun outline(inset: Float) = if (round) circle(cs, s.width / 2, s.height / 2, minOf(s.width, s.height) / 2 - inset) else cs.addRect(inset, inset, s.width - 2 * inset, s.height - 2 * inset)
            runCatching { mk?.background?.takeIf { it.components.isNotEmpty() } }.getOrNull()?.let { cs.setNonStrokingColor(it); outline(0f); cs.fill() }
            runCatching { mk?.borderColour?.takeIf { it.components.isNotEmpty() } }.getOrNull()?.let { if (line > 0f) { cs.setStrokingColor(it); cs.setLineWidth(line); outline(line / 2); cs.stroke() } }
            draw(cs, s)
        }
        return ap
    }

    private fun circle(cs: PDPageContentStream, x: Float, y: Float, r: Float) {
        val k = r * 0.5523f
        cs.moveTo(x + r, y)
        cs.curveTo(x + r, y + k, x + k, y + r, x, y + r)
        cs.curveTo(x - k, y + r, x - r, y + k, x - r, y)
        cs.curveTo(x - r, y - k, x - k, y - r, x, y - r)
        cs.curveTo(x + k, y - r, x + r, y - k, x + r, y)
        cs.closePath()
    }

    /** Some forms leave it to the program to draw marks. They get their own here. */
    private fun ensureStates(b: FormReader.Button, radio: Boolean) {
        val ap = b.widget.cosObject.getDictionaryObject(COSName.AP) as? COSDictionary
        val n = ap?.getDictionaryObject(COSName.N)
        if (n is COSDictionary && n !is COSStream && n.containsKey(COSName.getPDFName(b.state))) return
        val on = appearance(b.widget, radio) { cs, s ->
            val side = minOf(s.width, s.height)
            if (radio) {
                circle(cs, s.width / 2, s.height / 2, side * 0.27f)
                cs.fill()
            } else {
                val x = (s.width - side) / 2
                val y = (s.height - side) / 2
                cs.setLineWidth(side * 0.12f)
                cs.setLineCapStyle(1)
                cs.setLineJoinStyle(1)
                cs.moveTo(x + side * 0.24f, y + side * 0.50f)
                cs.lineTo(x + side * 0.42f, y + side * 0.28f)
                cs.lineTo(x + side * 0.77f, y + side * 0.74f)
                cs.stroke()
            }
        }
        val states = COSDictionary()
        states.setItem(COSName.getPDFName(b.state), on.cosObject)
        states.setItem(OFF, appearance(b.widget, radio) { _, _ -> }.cosObject)
        b.widget.appearance = PDAppearanceDictionary().apply { normalAppearance = PDAppearanceEntry(states) }
    }

    /** Draws the text with the fonts of the device, which know far more letters than the fonts inside forms. */
    private fun substitute(w: PDAnnotationWidget, f: PDVariableText, d: FormField, lines: List<String>, values: List<String>) {
        val st = style(f, w)
        val s = size(w)
        val pad = 2f + (w.borderStyle?.width ?: 1f).coerceIn(0f, 10f)
        val width = (s.width - 2 * pad).coerceAtLeast(1f)
        val height = (s.height - 2 * pad).coerceAtLeast(1f)
        val align = when (f.q) { PDVariableText.QUADDING_CENTERED -> HAlign.CENTER; PDVariableText.QUADDING_RIGHT -> HAlign.END; else -> HAlign.START }
        val list = f is PDChoice && f !is PDComboBox
        fun element(t: String, size: Float, x: Float = pad, w: Float = width, a: HAlign = align) = TextElement("t", t, x, 0f, w, size, st.color, align = a)
        val marks = ArrayList<com.pdfmaster.core.domain.RectPt>()
        val elements: List<TextElement> = when {
            list -> {
                val size = if (st.size > 0) st.size else 12f
                val row = size * 1.2f
                val from = f.cosObject.getInt(TOP_INDEX, 0).coerceIn(0, maxOf(0, lines.size - 1))
                lines.drop(from).take((s.height / row).toInt() + 1).mapIndexed { i, t ->
                    val y = pad / 2 + i * row
                    if (d.options[from + i].value in values) marks += com.pdfmaster.core.domain.RectPt(1f, y, s.width - 1f, minOf(y + row, s.height))
                    element(t.replace('\n', ' '), size, w = 5000f).copy(y = y)
                }
            }
            f is PDTextField && f.isMultiline -> {
                var size = if (st.size > 0) st.size else 12f
                while (st.size <= 0 && size > 4f && OverlayRenderer.textHeight(element(lines[0], size)) > height) size -= 0.5f
                listOf(element(lines[0], size).copy(y = pad))
            }
            f is PDTextField && f.isComb && f.maxLen > 0 -> {
                val cell = s.width / f.maxLen
                val size = if (st.size > 0) st.size else minOf(height * 0.75f, cell)
                val chars = lines[0].codePoints().toArray().map { String(Character.toChars(it)) }.take(f.maxLen)
                chars.mapIndexed { i, t -> element(t, size, i * cell, cell, HAlign.CENTER).let { it.copy(y = (s.height - OverlayRenderer.textHeight(it)) / 2) } }
            }
            else -> {
                val t = lines[0].replace('\n', ' ')
                val auto = (height * 0.8f).coerceIn(4f, 12f)
                val size = if (st.size > 0) st.size else (auto * width / OverlayRenderer.measure(element(t, auto)).width).coerceIn(4f, auto)
                // A line that is too long is cut at the edge of the field instead of continuing below it.
                val natural = OverlayRenderer.measure(element(t, size)).width
                val e = if (natural > width) element(t, size, pad, natural + 2f, HAlign.START) else element(t, size)
                listOf(e.copy(y = (s.height - OverlayRenderer.textHeight(e)) / 2))
            }
        }
        val drawn: PDFormXObject? = overlays.create(listOf(s to elements), checkCancelled).single()
        w.appearance = PDAppearanceDictionary().apply {
            setNormalAppearance(appearance(w) { cs, _ ->
                for (m in marks) { cs.setNonStrokingColor(153, 193, 218); cs.addRect(m.left, s.height - m.bottom, m.width, m.height); cs.fill() }
                cs.beginMarkedContent(COSName.TX)
                cs.saveGraphicsState()
                cs.addRect(1f, 1f, (s.width - 2f).coerceAtLeast(1f), (s.height - 2f).coerceAtLeast(1f))
                cs.clip()
                drawn?.let { cs.transform(com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(0f, -it.bBox.lowerLeftY)); cs.drawForm(it) }
                cs.restoreGraphicsState()
                cs.endMarkedContent()
            })
        }
    }
}
