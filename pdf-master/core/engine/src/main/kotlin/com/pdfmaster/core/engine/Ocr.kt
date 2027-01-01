package com.pdfmaster.core.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.googlecode.tesseract.android.TessBaseAPI
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.PageTransform
import com.pdfmaster.core.domain.PdfMasterException
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.util.Matrix
import java.io.Closeable
import java.io.File
import java.util.Locale

/** A recognised word; the box is given as fractions of the page. */
data class OcrWord(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float)
data class OcrPage(val text: String, val words: List<OcrWord>)

/** Language models on this device. English, Bengali and Hindi ship with the app; more can be added from files. */
class OcrLanguages(private val context: Context) {
    private val root = File(context.filesDir, "ocr")
    private val dir = File(root, "tessdata")
    val dataPath: String get() = root.path

    @Synchronized
    fun installed(): List<String> {
        install()
        return dir.listFiles { f -> f.extension == "traineddata" }.orEmpty().map { it.nameWithoutExtension }
            .sortedWith(compareBy({ BUNDLED.indexOf(it).let { i -> if (i < 0) 99 else i } }, { it }))
    }

    private fun install() {
        dir.mkdirs()
        for (l in BUNDLED) {
            val target = File(dir, "$l.traineddata")
            val size = context.assets.openFd("tessdata/$l.traineddata").use { it.length }
            if (target.length() == size) continue
            val part = File(dir, "$l.part")
            context.assets.open("tessdata/$l.traineddata").use { i -> part.outputStream().use { i.copyTo(it) } }
            part.renameTo(target)
        }
    }

    /** Adds a Tesseract model file. It is accepted only when the engine can really load it. */
    @Synchronized
    fun add(name: String, source: File): String {
        val code = name.removeSuffix(".traineddata")
        if (!name.endsWith(".traineddata") || !Regex("[A-Za-z]{2,}(_[A-Za-z]+)*").matches(code) || code in BUNDLED) {
            throw PdfMasterException(ErrorCode.UNSUPPORTED_FORMAT, "Choose a Tesseract file such as “fra.traineddata”")
        }
        install()
        val target = File(dir, name)
        source.copyTo(target, overwrite = true)
        val api = TessBaseAPI()
        val ok = runCatching { api.init(dataPath, code, TessBaseAPI.OEM_LSTM_ONLY) }.getOrDefault(false)
        api.recycle()
        if (!ok) {
            target.delete()
            throw PdfMasterException(ErrorCode.UNSUPPORTED_FORMAT, "This file is not a usable language model")
        }
        return code
    }

    fun remove(code: String) {
        if (code !in BUNDLED) File(dir, "$code.traineddata").delete()
    }

    companion object {
        val BUNDLED = listOf("eng", "ben", "hin")
        fun displayName(code: String): String = when (code) {
            "eng" -> "English"
            "ben" -> "Bengali · বাংলা"
            "hin" -> "Hindi · हिन्दी"
            else -> Locale.forLanguageTag(code.substringBefore('_')).getDisplayLanguage(Locale.ENGLISH)
                .takeIf { it.isNotBlank() && !it.equals(code, true) }?.let { "$it ($code)" } ?: code
        }
    }
}

/** Offline OCR with Tesseract. One instance per job; not thread-safe. */
internal class TesseractOcr(languages: OcrLanguages, codes: List<String>) : Closeable {
    private val api = TessBaseAPI()

    init {
        val available = languages.installed()
        val missing = codes.filter { it !in available }
        if (codes.isEmpty() || missing.isNotEmpty()) {
            api.recycle()
            throw PdfMasterException(ErrorCode.OCR_LANGUAGE_MISSING, missing.joinToString { OcrLanguages.displayName(it) }.ifEmpty { null })
        }
        if (!api.init(languages.dataPath, codes.joinToString("+"), TessBaseAPI.OEM_LSTM_ONLY)) {
            api.recycle()
            throw PdfMasterException(ErrorCode.OCR_FAILED)
        }
        api.pageSegMode = 3 // fully automatic layout analysis
    }

    fun recognize(bitmap: Bitmap): OcrPage = PdfFiles.guard {
        api.setImage(bitmap)
        api.setVariable("user_defined_dpi", "300")
        val text = api.utF8Text.orEmpty()
        val words = ArrayList<OcrWord>()
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        api.resultIterator?.let { it2 ->
            it2.begin()
            do {
                val t = it2.getUTF8Text(WORD)?.trim().orEmpty()
                val r: Rect? = it2.getBoundingRect(WORD)
                if (t.isNotEmpty() && r != null && r.width() > 1 && r.height() > 1 && it2.confidence(WORD) > MIN_CONFIDENCE) {
                    words += OcrWord(t, r.left / w, r.top / h, r.right / w, r.bottom / h)
                }
            } while (it2.next(WORD))
            it2.delete()
        }
        api.clear()
        OcrPage(text.trim(), words)
    }

    override fun close() = api.recycle()

    private companion object {
        const val WORD = 3
        const val MIN_CONFIDENCE = 20f
    }
}

/** Saves finished OCR pages so an interrupted job continues instead of starting again. */
internal class OcrCheckpoint(private val dir: File) {
    fun load(page: Int): OcrPage? = runCatching {
        val lines = File(dir, "ocr_$page.txt").takeIf { it.isFile }?.readLines() ?: return null
        val n = lines[0].toInt()
        val words = lines.subList(1, n + 1).map { l ->
            val p = l.split('\t', limit = 5)
            OcrWord(p[4], p[0].toFloat(), p[1].toFloat(), p[2].toFloat(), p[3].toFloat())
        }
        OcrPage(lines.drop(n + 1).joinToString("\n"), words)
    }.getOrNull()

    fun store(page: Int, p: OcrPage) {
        dir.mkdirs()
        val part = File(dir, "ocr_$page.part")
        part.writeText(buildString {
            appendLine(p.words.size)
            for (w in p.words) appendLine("${w.left}\t${w.top}\t${w.right}\t${w.bottom}\t${w.text}")
            append(p.text)
        })
        part.renameTo(File(dir, "ocr_$page.txt"))
    }
}

/** Adds invisible, selectable text on top of a scanned page. The page image itself is not modified. */
internal class TextLayer(private val context: Context, private val doc: PDDocument) {
    private val fonts = HashMap<String, PDFont>()
    private val order = listOf("NotoSans-Regular.ttf", "NotoSansBengali-Regular.ttf", "NotoSansDevanagari-Regular.ttf")
    private fun font(name: String) = fonts.getOrPut(name) { context.assets.open("fonts/$name").use { PDType0Font.load(doc, it, true) } }

    private fun encodable(f: PDFont, s: String) = runCatching { f.getStringWidth(s) }.getOrNull()?.takeIf { it > 0 }

    /** Splits text into runs a bundled font can encode. Characters without a font are left out. */
    private fun runs(text: String): List<Pair<PDFont, String>> {
        for (n in order) if (encodable(font(n), text) != null) return listOf(font(n) to text)
        val out = ArrayList<Pair<PDFont, StringBuilder>>()
        var i = 0
        while (i < text.length) {
            val c = text.codePointAt(i)
            val s = String(Character.toChars(c))
            i += s.length
            val f = order.firstOrNull { n -> runCatching { font(n).encode(s) }.isSuccess }?.let(::font) ?: continue
            if (out.lastOrNull()?.first === f) out.last().second.append(s) else out += f to StringBuilder(s)
        }
        return out.map { it.first to it.second.toString() }
    }

    /** Returns the number of words written. */
    fun add(page: PDPage, words: List<OcrWord>): Int {
        if (words.isEmpty()) return 0
        val box = page.box
        val shown = box.displayed
        var written = 0
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.saveGraphicsState()
            cs.transform(PageTransform.displayedToUser(box).toBox())
            cs.beginText()
            cs.setRenderingMode(RenderingMode.NEITHER)
            for (w in words) {
                val runs = runs(w.text)
                val total = runs.sumOf { (f, s) -> (encodable(f, s) ?: 0f).toDouble() }.toFloat()
                if (total <= 0f) continue
                val x = w.left * shown.width
                val height = (w.bottom - w.top) * shown.height
                val width = (w.right - w.left) * shown.width
                val size = (height * 0.85f).coerceAtLeast(1f)
                val y = shown.height - w.bottom * shown.height + height * 0.18f
                // Stretch the text so that selecting it matches the printed word.
                val k = width / (total / 1000f * size)
                var at = x
                runs.forEachIndexed { i, (f, s) ->
                    cs.setFont(f, size)
                    cs.setTextMatrix(Matrix(k, 0f, 0f, 1f, at, y))
                    val tail = if (i == runs.lastIndex && encodable(f, " ") != null) " " else ""
                    cs.showText(s + tail)
                    at += (encodable(f, s) ?: 0f) / 1000f * size * k
                }
                written++
            }
            cs.endText()
            cs.restoreGraphicsState()
        }
        return written
    }
}

internal class TextOps(
    private val context: Context,
    private val files: PdfFiles,
    private val languages: OcrLanguages,
    private val budget: MemoryBudget,
) {
    private fun ocrPixels() = minOf(budget.maxPixels(), 12_000_000)

    fun searchable(source: File, codes: List<String>, skipWithText: Boolean, target: File, ctx: JobContext): Pair<Int, List<String>> {
        val checkpoint = OcrCheckpoint(ctx.checkpointDir)
        var skipped = 0
        var words = 0
        val results = HashMap<Int, OcrPage>()
        val count: Int
        PdfRenderSession.open(context, source).use { view ->
            count = view.pageCount
            TesseractOcr(languages, codes).use { ocr ->
                for (i in 0 until count) {
                    ctx.checkCancelled()
                    if (skipWithText && view.plainText(i).any { it.isLetterOrDigit() }) {
                        skipped++
                    } else {
                        results[i] = checkpoint.load(i) ?: run {
                            val (bmp, _) = view.renderDpi(i, 300, ocrPixels())
                            try {
                                ocr.recognize(bmp).also { checkpoint.store(i, it) }
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                    ctx.progress(i + 1, count + 1)
                }
            }
        }
        files.openForEditing(source, ctx.tempDir).use { doc ->
            val layer = TextLayer(context, doc)
            val pages = doc.pages.toList()
            for ((i, r) in results.toSortedMap()) {
                ctx.checkCancelled()
                pages.getOrNull(i)?.let { p -> words += PdfFiles.guard { layer.add(p, r.words) } }
            }
            files.save(doc, target, ctx)
            ctx.progress(count + 1, count + 1)
        }
        val notes = ArrayList<String>()
        if (skipped > 0) notes += "$skipped page(s) already contained text and were left unchanged."
        notes += if (words == 0 && results.isNotEmpty()) "No text was recognised." else "$words words were added as searchable text. Check important details: text recognition can make mistakes."
        return count to notes
    }

    fun extract(source: File, pages: List<Int>?, codes: List<String>, ctx: JobContext): Pair<String, List<String>> {
        val checkpoint = OcrCheckpoint(ctx.checkpointDir)
        var recognised = 0
        var empty = 0
        val sb = StringBuilder()
        var ocr: TesseractOcr? = null
        try {
            PdfRenderSession.open(context, source).use { view ->
                val list = (pages ?: (0 until view.pageCount).toList()).filter { it in 0 until view.pageCount }
                list.forEachIndexed { n, i ->
                    ctx.checkCancelled()
                    var text = view.plainText(i).replace("\r\n", "\n").replace('\r', '\n').trim()
                    if (text.none { it.isLetterOrDigit() } && codes.isNotEmpty()) {
                        val engine = ocr ?: TesseractOcr(languages, codes).also { ocr = it }
                        text = (checkpoint.load(i) ?: run {
                            val (bmp, _) = view.renderDpi(i, 300, ocrPixels())
                            try {
                                engine.recognize(bmp).also { checkpoint.store(i, it) }
                            } finally {
                                bmp.recycle()
                            }
                        }).text
                        recognised++
                    }
                    if (text.isBlank()) empty++
                    if (list.size > 1) sb.append("--- Page ${i + 1} ---\n")
                    sb.append(text).append("\n\n")
                    ctx.progress(n + 1, list.size)
                }
            }
        } finally {
            ocr?.close()
        }
        val notes = ArrayList<String>()
        if (recognised > 0) notes += "$recognised page(s) were read with text recognition, which can make mistakes."
        if (empty > 0) notes += "$empty page(s) contain no readable text."
        return sb.toString().trim() + "\n" to notes
    }

    fun images(items: List<com.pdfmaster.core.domain.ImageItem>, codes: List<String>, ctx: JobContext): String {
        val checkpoint = OcrCheckpoint(ctx.checkpointDir)
        return TesseractOcr(languages, codes).use { ocr ->
            items.mapIndexed { i, item ->
                ctx.checkCancelled()
                val page = checkpoint.load(i) ?: run {
                    val b = ImagePipeline.render(item, ocrPixels())
                    try {
                        ocr.recognize(b).also { checkpoint.store(i, it) }
                    } finally {
                        b.recycle()
                    }
                }
                ctx.progress(i + 1, items.size)
                if (items.size > 1) "--- ${item.name} ---\n${page.text}" else page.text
            }.joinToString("\n\n").trim() + "\n"
        }
    }
}
