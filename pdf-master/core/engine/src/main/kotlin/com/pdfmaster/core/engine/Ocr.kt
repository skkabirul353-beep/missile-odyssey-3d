package com.pdfmaster.core.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.googlecode.tesseract.android.TessBaseAPI
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.PdfMasterException
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

/** A recognised word; the box is given as fractions of the page. */
data class OcrWord(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float)
data class OcrPage(val text: String, val words: List<OcrWord>)

/** Language models on this device. English ships with the app; every other language is an optional pack. */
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
        // Tested in a folder of its own, so that a broken file cannot replace a pack that works.
        val trial = File(dir, "trial").apply { deleteRecursively() }
        try {
            val file = File(File(trial, "tessdata").apply { mkdirs() }, name)
            source.copyTo(file)
            val api = TessBaseAPI()
            val ok = runCatching { api.init(trial.path, code, TessBaseAPI.OEM_LSTM_ONLY) }.getOrDefault(false)
            api.recycle()
            if (!ok) throw PdfMasterException(ErrorCode.UNSUPPORTED_FORMAT, "This file is not a usable language model")
            Files.move(file.toPath(), File(dir, name).toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            trial.deleteRecursively()
        }
        return code
    }

    fun remove(code: String) {
        if (code !in BUNDLED) File(dir, "$code.traineddata").delete()
    }

    companion object {
        val BUNDLED = listOf("eng")
        fun displayName(code: String): String = when (code) {
            "eng" -> "English"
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
        // The first language leads. English goes last, because it otherwise claims parts of words in other scripts.
        if (!api.init(languages.dataPath, codes.sortedBy { it == "eng" }.joinToString("+"), TessBaseAPI.OEM_LSTM_ONLY)) {
            api.recycle()
            throw PdfMasterException(ErrorCode.OCR_FAILED)
        }
        api.pageSegMode = 3 // fully automatic layout analysis
    }

    /** Reads a page. The bitmap's background is evened out in place first, which photos taken by hand depend on. */
    fun recognize(bitmap: Bitmap): OcrPage = PdfFiles.guard {
        if (bitmap.isMutable) ImagePipeline.evenOut(bitmap)
        api.setImage(bitmap)
        api.setVariable("user_defined_dpi", OCR_DPI.toString())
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

/** Reads 6 pt print as well as 300 dpi does, and is faster. See PDF_ENGINE_EVALUATION.md. */
private const val OCR_DPI = 250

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
                            val (bmp, _) = view.renderDpi(i, OCR_DPI, ocrPixels())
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
        if (skipped > 0) notes += if (skipped == 1) "1 page already contained text and was left unchanged." else "$skipped pages already contained text and were left unchanged."
        notes += if (words == 0 && results.isNotEmpty()) "No text was recognized." else "$words words were added as searchable text. Check important details: text recognition can make mistakes."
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
                            val (bmp, _) = view.renderDpi(i, OCR_DPI, ocrPixels())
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
        if (recognised > 0) notes += (if (recognised == 1) "1 page was" else "$recognised pages were") + " read with text recognition, which can make mistakes."
        if (empty > 0) notes += if (empty == 1) "1 page contains no readable text." else "$empty pages contain no readable text."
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
