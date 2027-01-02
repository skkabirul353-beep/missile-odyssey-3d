package com.pdfmaster.docs.work

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.PaperSize
import com.pdfmaster.core.domain.PrintPlanner
import com.pdfmaster.core.domain.PrintScale
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.engine.EngineProcessor
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Hands a document to Android's own print window, which offers the printers of the device and what they can do: copies,
 * pages, paper, orientation, colour and quality. This side only lays the pages out on the paper chosen there.
 */
object Printing {
    fun available(context: Context) = context.packageManager.hasSystemFeature(PackageManager.FEATURE_PRINTING)

    fun start(activity: Activity, engine: EngineProcessor, temp: File, file: File, name: String, sizes: List<SizePt>, scale: PrintScale, onProblem: (Throwable) -> Unit) {
        val adapter = PagesAdapter(engine, temp, file, name, sizes, scale, onProblem)
        try {
            activity.getSystemService(PrintManager::class.java).print("PDF Master: $name", adapter, suggested(sizes))
        } catch (e: RuntimeException) {
            adapter.onFinish()
            throw e
        }
    }

    /** The paper usual in this region, lying the way most of the pages do. */
    fun suggested(sizes: List<SizePt>): PrintAttributes {
        val paper = when (Region.current.paper.id) {
            PaperSize.A3.id -> PrintAttributes.MediaSize.ISO_A3
            PaperSize.A5.id -> PrintAttributes.MediaSize.ISO_A5
            PaperSize.LETTER.id -> PrintAttributes.MediaSize.NA_LETTER
            PaperSize.LEGAL.id -> PrintAttributes.MediaSize.NA_LEGAL
            else -> PrintAttributes.MediaSize.ISO_A4
        }
        return PrintAttributes.Builder().setMediaSize(if (PrintPlanner.isLandscape(sizes)) paper.asLandscape() else paper.asPortrait()).build()
    }
}

class PagesAdapter(
    private val engine: EngineProcessor, private val temp: File, private val file: File, private val name: String, private val sizes: List<SizePt>,
    private val scale: PrintScale, private val onProblem: (Throwable) -> Unit,
) : PrintDocumentAdapter() {
    private data class Sheet(val paper: SizePt, val margins: Margins)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private var sheet: Sheet? = null
    private var written: Pair<Sheet, File>? = null

    override fun onLayout(old: PrintAttributes?, new: PrintAttributes, signal: CancellationSignal?, callback: LayoutResultCallback, extras: Bundle?) {
        if (signal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        // Thousandths of an inch.
        fun pt(mils: Int) = mils * 72f / 1000f
        val media = new.mediaSize ?: PrintAttributes.MediaSize.ISO_A4
        val m = new.minMargins ?: PrintAttributes.Margins.NO_MARGINS
        val next = Sheet(SizePt(pt(media.widthMils), pt(media.heightMils)), Margins(pt(m.leftMils), pt(m.topMils), pt(m.rightMils), pt(m.bottomMils)))
        val changed = next != sheet
        sheet = next
        callback.onLayoutFinished(
            PrintDocumentInfo.Builder("$name.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(sizes.size).build(), changed,
        )
    }

    override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor, signal: CancellationSignal?, callback: WriteResultCallback) {
        val s = sheet ?: return callback.onWriteFailed(null)
        // Started in any case, so that the window gets its answer even if it takes the question back at once.
        @OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
        val job = scope.launch(start = CoroutineStart.ATOMIC) {
            try {
                withContext(Dispatchers.IO) {
                    val f = lock.withLock { written?.takeIf { it.first == s }?.second ?: write(s).also { written = s to it } }
                    ParcelFileDescriptor.AutoCloseOutputStream(destination).use { o -> f.inputStream().use { i -> i.copyTo(o); o.flush() } }
                }
                // The window takes the pages it asked for from the whole document.
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: CancellationException) {
                runCatching { destination.close() }
                callback.onWriteCancelled()
                throw e
            } catch (e: Exception) {
                callback.onWriteFailed("The pages couldn’t be prepared")
                onProblem(e)
            }
        }
        signal?.setOnCancelListener { job.cancel() }
    }

    private suspend fun write(s: Sheet): File {
        val me = kotlinx.coroutines.currentCoroutineContext()
        temp.mkdirs()
        written?.second?.delete()
        written = null
        val target = File.createTempFile("print", ".pdf", temp)
        engine.printSheets(file, sizes.size, s.paper, s.margins, scale, target, JobContext(temp, File(temp, "work"), temp, checkCancelled = { me.ensureActive() }))
        return target
    }

    override fun onFinish() {
        scope.cancel()
        temp.deleteRecursively()
    }
}
