package com.pdfmaster.docs.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.engine.DocumentInspector
import com.pdfmaster.core.engine.OutlineEntry
import com.pdfmaster.core.engine.PageLink
import com.pdfmaster.core.engine.PageText
import com.pdfmaster.core.engine.PdfRenderSession
import io.legere.pdfiumandroid.PdfDocument
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * PDFium exists for Android only, so these tests let Poppler's command line tools draw the pages. Only the drawing of pages
 * is replaced. Everything else on the screens is the app's own code. PDFium itself is tested on a device.
 */
@Implements(PdfRenderSession::class)
class DesktopPdf {
    lateinit var file: File
    var password = ""

    @Implementation fun __constructor__(descriptor: ParcelFileDescriptor?, doc: PdfDocument?) = Unit
    @Implementation fun getPageCount(): Int = getPageSizes().size
    @Implementation fun getPageSizes(): List<SizePt> = sizes.getOrPut("${file.path}@${file.lastModified()}") {
        val n = Regex("Pages:\\s+(\\d+)").find(run("pdfinfo", "-upw", password, file.path))!!.groupValues[1]
        val info = run("pdfinfo", "-upw", password, "-f", "1", "-l", n, file.path)
        val turned = Regex("Page\\s+\\d+ rot:\\s+(\\d+)").findAll(info).map { it.groupValues[1].toInt() % 180 != 0 }.toList()
        Regex("Page\\s+\\d+ size:\\s+([\\d.]+) x ([\\d.]+)").findAll(info).mapIndexed { i, m ->
            val (w, h) = m.destructured
            if (turned[i]) SizePt(h.toFloat(), w.toFloat()) else SizePt(w.toFloat(), h.toFloat())
        }.toList()
    }

    @Implementation fun render(page: Int, bitmap: Bitmap, left: Int, top: Int, width: Int, height: Int) {
        val out = File.createTempFile("page", "")
        run("pdftoppm", "-upw", password, "-png", "-singlefile", "-f", "${page + 1}", "-l", "${page + 1}", "-scale-to-x", "$width", "-scale-to-y", "$height", file.path, out.path)
        val png = File(out.path + ".png")
        bitmap.eraseColor(android.graphics.Color.WHITE)
        BitmapFactory.decodeFile(png.path)?.let { Canvas(bitmap).drawBitmap(it, left.toFloat(), top.toFloat(), null) }
        png.delete()
        out.delete()
    }

    @Implementation fun plainText(page: Int): String = run("pdftotext", "-upw", password, "-f", "${page + 1}", "-l", "${page + 1}", file.path, "-")
    @Implementation fun characters(page: Int): String = plainText(page)
    @Implementation fun text(page: Int): PageText = plainText(page).let { PageText(it, arrayOfNulls(it.length)) }
    @Implementation fun outline(): List<OutlineEntry> = List(3) { OutlineEntry("Chapter ${it + 1}", it, 0) }.take(getPageCount())
    @Implementation fun links(page: Int): List<PageLink> = File.createTempFile("links", "").let { t -> t.delete(); try { DocumentInspector(ApplicationProvider.getApplicationContext()).links(file, t)[page].orEmpty() } finally { t.deleteRecursively() } }
    @Implementation fun close() = Unit

    @Implements(PdfRenderSession.Companion::class)
    class Opener {
        @Implementation fun open(context: Context, file: File, password: String?): PdfRenderSession {
            if (!file.isFile) throw PdfMasterException(ErrorCode.SOURCE_MISSING)
            val info = run("pdfinfo", "-upw", password.orEmpty(), file.path)
            if ("Incorrect password" in info) throw PdfMasterException(if (password.isNullOrEmpty()) ErrorCode.PASSWORD_REQUIRED else ErrorCode.WRONG_PASSWORD)
            if ("Pages:" !in info) throw PdfMasterException(ErrorCode.CORRUPTED)
            val s = Shadow.newInstance(PdfRenderSession::class.java, arrayOf<Class<*>>(ParcelFileDescriptor::class.java, PdfDocument::class.java), arrayOfNulls<Any>(2))
            Shadow.extract<DesktopPdf>(s).let { it.file = file; it.password = password.orEmpty() }
            return s
        }
    }

    private companion object {
        val sizes = ConcurrentHashMap<String, List<SizePt>>()
        fun run(vararg c: String): String = ProcessBuilder(*c).redirectErrorStream(true).start().let { p -> p.inputStream.bufferedReader().readText().also { p.waitFor() } }
    }
}
