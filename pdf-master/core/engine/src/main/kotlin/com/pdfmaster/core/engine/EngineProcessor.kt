package com.pdfmaster.core.engine

import android.content.Context
import android.graphics.Bitmap
import com.pdfmaster.core.domain.CompressionSettings
import com.pdfmaster.core.domain.DocumentProcessor
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.ImageFormat
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobResult
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.OutputFile
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PrintScale
import com.pdfmaster.core.domain.Protection
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.SourceFile
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Runs every job type. Outputs appear under their final name only after they were written and reopened successfully. */
class EngineProcessor(private val context: Context, private val languages: OcrLanguages) : DocumentProcessor {
    private val files = PdfFiles(context)
    private val budget = MemoryBudget(context)
    private val sheets = SheetComposer(context, files, budget)
    private val stamper = Stamper(context, files)
    private val security = SecurityOps(context, files)
    private val looks = PageLookOps(context, files)
    private val forms = FormOps(context, files)
    private val text = TextOps(context, files, languages, budget)

    override fun run(spec: JobSpec, ctx: JobContext): JobResult {
        val produced = ArrayList<File>()
        try {
            ctx.outputDir.mkdirs()
            ctx.tempDir.mkdirs()
            files.requireSpace(ctx.outputDir, inputBytes(spec))
            val result = dispatch(spec, ctx, produced)
            return ctx.protection?.let { protectAgain(result, it, ctx) } ?: result
        } catch (e: Throwable) {
            // Multi-file jobs must not leave a confusing partial set behind.
            produced.forEach { it.delete() }
            throw e
        } finally {
            ctx.tempDir.deleteRecursively()
        }
    }

    /** Copies of a protected document get its protection back. If that fails, the whole job fails and nothing is left. */
    private fun protectAgain(result: JobResult, p: Protection, ctx: JobContext): JobResult {
        val quiet = JobContext(ctx.outputDir, File(ctx.tempDir, "lock"), ctx.checkpointDir, p.secrets, ctx.checkCancelled)
        val outputs = result.outputs.mapIndexed { i, o ->
            if (o.mime != PDF) return@mapIndexed o
            ctx.checkCancelled()
            val f = File(o.path)
            val open = File(ctx.tempDir, "open-$i.pdf")
            if (!f.renameTo(open)) {
                f.copyTo(open, overwrite = true)
                f.delete()
            }
            try {
                security.protect(JobSpec.Protect(SourceFile(open.path, o.name), "", p.permissions, ""), f, quiet)
            } finally {
                open.delete()
            }
            o.copy(bytes = f.length())
        }
        val notes = buildList {
            if (outputs.any { it.mime == PDF }) add(p.note)
            if (outputs.any { it.mime != PDF } && p.secrets.openPassword.isNotEmpty()) add(UNPROTECTED)
        }
        return result.copy(outputs = outputs, notes = notes + result.notes)
    }

    fun estimateCompressed(source: File, settings: CompressionSettings, ctx: JobContext): Long = try {
        Compressor(files, budget).estimate(source, settings, ctx)
    } finally {
        ctx.tempDir.deleteRecursively()
    }

    /** Writes the document for a print window: every page on a sheet of [paper], annotations and filled fields included. */
    fun printSheets(source: File, pages: Int, paper: SizePt, margins: Margins, scale: PrintScale, target: File, ctx: JobContext) {
        files.requireSpace(target.parentFile!!, source.length())
        sheets.print(source, List(pages) { it }, paper, margins, scale, target, ctx)
        validated(target, pages)
    }

    private fun inputBytes(spec: JobSpec): Long = sourcesOf(spec).sumOf { File(it).length() }

    private fun dispatch(spec: JobSpec, ctx: JobContext, produced: MutableList<File>): JobResult {
        fun target(ext: String = "pdf") = free(ctx, FileNames.sanitize(spec.outputName) + ".$ext").also { produced += it }
        fun pdf(notes: List<String> = emptyList(), write: (File) -> Int): JobResult {
            val f = target()
            val pages = write(f)
            return JobResult(listOf(validated(f, pages)), notes, inputBytes(spec))
        }
        return when (spec) {
            is JobSpec.Assemble -> pdf { Assembler(files).run(spec, it, ctx); spec.pages.size }
            is JobSpec.Split -> {
                val out = ArrayList<OutputFile>()
                Splitter(files).run(spec, ctx, { free(ctx, FileNames.withExtension(it, "pdf")).also(produced::add) }) { f, n ->
                    out += validated(f, n)
                }
                JobResult(out, originalBytes = inputBytes(spec))
            }
            is JobSpec.Nup -> pdf { sheets.nup(spec, it, ctx) }
            is JobSpec.Booklet -> pdf { sheets.booklet(spec, it, ctx) }
            is JobSpec.Cards -> pdf { sheets.cards(spec, it, ctx) }
            is JobSpec.ImagesToPdf -> imagesToPdf(spec, ctx, ::target)
            is JobSpec.Annotate -> pdf { stamper.annotate(spec, it, ctx) }
            is JobSpec.Stamp -> pdf { stamper.stamp(spec, it, ctx) }
            is JobSpec.Compress -> compress(spec, ctx, ::target)
            is JobSpec.PdfToImages -> pdfToImages(spec, ctx, produced)
            is JobSpec.SearchablePdf -> {
                val f = target()
                val (n, notes) = text.searchable(File(spec.source.path), spec.languages, spec.skipPagesWithText, f, ctx)
                JobResult(listOf(validated(f, n)), notes, inputBytes(spec))
            }
            is JobSpec.ExtractText -> {
                val (t, notes) = text.extract(File(spec.source.path), spec.pages, spec.languages, ctx)
                JobResult(listOf(writeText(target("txt"), t, ctx)), notes, inputBytes(spec))
            }
            is JobSpec.ImagesToText -> {
                val t = text.images(spec.images, spec.languages, ctx)
                JobResult(listOf(writeText(target("txt"), t, ctx)), listOf("Text recognition can make mistakes. Check important details."))
            }
            is JobSpec.Protect -> {
                val f = target()
                val n = security.protect(spec, f, ctx)
                // The protected file was already reopened with its password inside protect().
                JobResult(listOf(OutputFile(f.path, f.name, PDF, f.length(), n)), originalBytes = inputBytes(spec))
            }
            is JobSpec.Unlock -> pdf { security.unlock(spec, it, ctx) }
            is JobSpec.Metadata -> pdf { security.metadata(spec, it, ctx) }
            is JobSpec.FillForm -> pdf(FormOps.notes(spec)) { forms.fill(spec, it, ctx) }
            is JobSpec.Crop -> pdf { looks.crop(spec, it, ctx) }
            is JobSpec.Grayscale -> {
                val f = target()
                // The neutral layer lies on the page, below the annotations, so those need gray colours of their own.
                val marked = File(ctx.tempDir, "gray.pdf")
                val quiet = JobContext(ctx.outputDir, File(ctx.tempDir, "marks"), ctx.checkpointDir, null, ctx.checkCancelled)
                val input = if (stamper.grayAnnotations(spec.source, marked, quiet)) spec.copy(source = SourceFile(marked.path, spec.source.name)) else spec
                val (n, notes) = looks.grayscale(input, f, ctx)
                JobResult(listOf(validated(f, n)), notes, inputBytes(spec), spec.source.path)
            }
            is JobSpec.Repair -> {
                val f = target()
                val (n, notes) = looks.repair(spec, f, ctx)
                JobResult(listOf(validated(f, n)), notes, inputBytes(spec))
            }
        }
    }

    private fun free(ctx: JobContext, name: String) = File(ctx.outputDir, FileNames.unique(name) { File(ctx.outputDir, it).exists() })

    /** Reopens a finished PDF with a different engine than the one that wrote it and draws its first page. */
    private fun validated(f: File, expectedPages: Int): OutputFile {
        try {
            PdfRenderSession.open(context, f).use { s ->
                if (s.pageCount != expectedPages) throw PdfMasterException(ErrorCode.VALIDATION_FAILED)
                s.renderPage(0, 48).recycle()
            }
        } catch (e: PdfMasterException) {
            f.delete()
            throw PdfMasterException(ErrorCode.VALIDATION_FAILED, cause = e)
        }
        return OutputFile(f.path, f.name, PDF, f.length(), expectedPages)
    }

    private fun writeText(f: File, text: String, ctx: JobContext): OutputFile {
        files.writeAtomically(f, ctx) { it.write(text.toByteArray(Charsets.UTF_8)) }
        return OutputFile(f.path, f.name, "text/plain", f.length())
    }

    private fun imagesToPdf(spec: JobSpec.ImagesToPdf, ctx: JobContext, target: () -> File): JobResult {
        val writer = ImagePdfWriter(files, budget)
        val size = spec.images.sumOf { it.bytes }
        if (spec.ocrLanguages.isEmpty()) {
            val f = target()
            val n = writer.run(spec, f, ctx)
            return JobResult(listOf(validated(f, n)), originalBytes = size)
        }
        val plain = File(ctx.tempDir, "plain.pdf")
        val quiet = JobContext(ctx.outputDir, File(ctx.tempDir, "a"), ctx.checkpointDir, null, ctx.checkCancelled)
        writer.run(spec, plain, quiet)
        val f = target()
        val (n, notes) = text.searchable(plain, spec.ocrLanguages, false, f, ctx)
        return JobResult(listOf(validated(f, n)), notes, size)
    }

    private fun compress(spec: JobSpec.Compress, ctx: JobContext, target: () -> File): JobResult {
        val f = target()
        val outcome = Compressor(files, budget).run(spec, f, ctx)
        val original = File(spec.source.path).length()
        if (!outcome.smaller) {
            f.delete()
            return JobResult(emptyList(), listOfNotNull(outcome.note), original)
        }
        val pages = PdfRenderSession.open(context, File(spec.source.path)).use { it.pageCount }
        return JobResult(listOf(validated(f, pages)), listOfNotNull(outcome.note), original, spec.source.path)
    }

    private fun pdfToImages(spec: JobSpec.PdfToImages, ctx: JobContext, produced: MutableList<File>): JobResult {
        val out = ArrayList<OutputFile>()
        val notes = ArrayList<String>()
        PdfRenderSession.open(context, File(spec.source.path)).use { s ->
            val pages = (spec.pages ?: (0 until s.pageCount).toList()).filter { it in 0 until s.pageCount }
            if (pages.isEmpty()) throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Select at least one page")
            var limited = 0
            fun encode(page: Int, to: java.io.OutputStream) {
                val (bmp, dpi) = s.renderDpi(page, spec.dpi, budget.maxPixels())
                if (dpi < spec.dpi) limited = if (limited == 0) dpi else minOf(limited, dpi)
                try {
                    val ok = if (spec.format == ImageFormat.PNG) bmp.compress(Bitmap.CompressFormat.PNG, 100, to)
                    else bmp.compress(Bitmap.CompressFormat.JPEG, spec.quality.coerceIn(10, 100), to)
                    if (!ok) throw PdfMasterException(ErrorCode.PROCESSING_FAILED)
                } finally {
                    bmp.recycle()
                }
            }
            val base = FileNames.sanitize(spec.outputName)
            if (spec.zip) {
                val f = free(ctx, "$base.zip").also { produced += it }
                files.writeAtomically(f, ctx) { os ->
                    val zip = ZipOutputStream(os)
                    // Pictures are already compressed.
                    zip.setLevel(Deflater.NO_COMPRESSION)
                    pages.forEachIndexed { n, p ->
                        ctx.checkCancelled()
                        zip.putNextEntry(ZipEntry(FileNames.pageImageName(base, p, s.pageCount, spec.format.ext)))
                        encode(p, zip)
                        zip.closeEntry()
                        ctx.progress(n + 1, pages.size)
                    }
                    zip.finish()
                }
                java.util.zip.ZipFile(f).use { if (it.size() != pages.size) throw PdfMasterException(ErrorCode.VALIDATION_FAILED) }
                out += OutputFile(f.path, f.name, "application/zip", f.length(), pages.size)
            } else {
                pages.forEachIndexed { n, p ->
                    ctx.checkCancelled()
                    val f = free(ctx, FileNames.pageImageName(base, p, s.pageCount, spec.format.ext)).also { produced += it }
                    files.writeAtomically(f, ctx) { encode(p, it) }
                    if (ImagePipeline.inspect(f) == null) throw PdfMasterException(ErrorCode.VALIDATION_FAILED)
                    out += OutputFile(f.path, f.name, spec.format.mime, f.length(), 1)
                    ctx.progress(n + 1, pages.size)
                }
            }
            if (limited > 0) notes += "Some pages were exported at $limited dpi instead of ${spec.dpi} dpi because of this device's memory."
        }
        return JobResult(out, notes, File(spec.source.path).length())
    }

    companion object {
        const val PDF = "application/pdf"
        const val UNPROTECTED = "Pictures and text files can’t carry a password. Anyone who gets these files can read them."

        fun sourcesOf(spec: JobSpec): List<String> = when (spec) {
            is JobSpec.Assemble -> spec.sources.map { it.path }
            is JobSpec.Split -> listOf(spec.source.path)
            is JobSpec.Nup -> listOf(spec.source.path)
            is JobSpec.Booklet -> listOf(spec.source.path)
            is JobSpec.ImagesToPdf -> spec.images.map { it.path }
            is JobSpec.Cards -> spec.images.map { it.path }
            is JobSpec.Annotate -> listOf(spec.source.path)
            is JobSpec.Stamp -> listOf(spec.source.path)
            is JobSpec.Compress -> listOf(spec.source.path)
            is JobSpec.PdfToImages -> listOf(spec.source.path)
            is JobSpec.SearchablePdf -> listOf(spec.source.path)
            is JobSpec.ExtractText -> listOf(spec.source.path)
            is JobSpec.ImagesToText -> spec.images.map { it.path }
            is JobSpec.Protect -> listOf(spec.source.path)
            is JobSpec.Unlock -> listOf(spec.source.path)
            is JobSpec.Metadata -> listOf(spec.source.path)
            is JobSpec.FillForm -> listOf(spec.source.path)
            is JobSpec.Crop -> listOf(spec.source.path)
            is JobSpec.Grayscale -> listOf(spec.source.path)
            is JobSpec.Repair -> listOf(spec.source.path)
        }
    }
}
