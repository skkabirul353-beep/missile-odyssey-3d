package android.print

import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** Asks an adapter for pages the way Android's print window does. The callbacks can only be made inside this package. */
class PrintWindow(private val adapter: PrintDocumentAdapter) {
    fun layout(a: PrintAttributes): Pair<PrintDocumentInfo, Boolean> = CompletableFuture<Pair<PrintDocumentInfo, Boolean>>().also { f ->
        adapter.onLayout(null, a, CancellationSignal(), object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(info: PrintDocumentInfo, changed: Boolean) { f.complete(info to changed) }
            override fun onLayoutFailed(error: CharSequence?) { f.completeExceptionally(IllegalStateException("$error")) }
        }, null)
    }.get(10, TimeUnit.SECONDS)

    /** "finished", "failed" or "cancelled". */
    fun write(target: File, pages: Array<PageRange>, signal: CancellationSignal = CancellationSignal()): CompletableFuture<String> = CompletableFuture<String>().also { f ->
        adapter.onWrite(pages, ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_TRUNCATE), signal, object : PrintDocumentAdapter.WriteResultCallback() {
            override fun onWriteFinished(pages: Array<out PageRange>) { f.complete("finished") }
            override fun onWriteFailed(error: CharSequence?) { f.complete("failed") }
            override fun onWriteCancelled() { f.complete("cancelled") }
        })
    }
}
