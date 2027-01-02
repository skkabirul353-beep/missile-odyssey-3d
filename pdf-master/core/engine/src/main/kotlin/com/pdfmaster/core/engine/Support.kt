package com.pdfmaster.core.engine

import android.app.ActivityManager
import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import com.pdfmaster.core.domain.DocumentPermissions
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.PageBox
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PdfMatrix
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.util.Matrix
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.cancellation.CancellationException

/** Picks how much memory image work may use on this device. */
class MemoryBudget(private val context: Context) {
    /** Largest ARGB bitmap, in pixels, that leaves room for a second copy and the rest of the app. */
    fun maxPixels(): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val free = (info.availMem - info.threshold).coerceAtLeast(0)
        val cap = if (am.isLowRamDevice) 9_000_000L else 36_000_000L
        return (free / 5 / 4).coerceIn(3_000_000L, cap).toInt()
    }
}

/** Opens and writes PDFBox documents; every technical failure becomes a [PdfMasterException]. */
internal class PdfFiles(context: Context) {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun memory(temp: File): MemoryUsageSetting {
        temp.mkdirs()
        return MemoryUsageSetting.setupMixed(24L * 1024 * 1024).setTempDir(temp)
    }

    fun open(file: File, temp: File, password: String = ""): PDDocument {
        if (!file.isFile) throw PdfMasterException(ErrorCode.SOURCE_MISSING)
        if (file.length() == 0L) throw PdfMasterException(ErrorCode.EMPTY_FILE)
        return guard {
            try {
                PDDocument.load(file, password, memory(temp))
            } catch (e: InvalidPasswordException) {
                throw PdfMasterException(if (password.isEmpty()) ErrorCode.PASSWORD_REQUIRED else ErrorCode.WRONG_PASSWORD, cause = e)
            } catch (e: IOException) {
                if (isNoSpace(e)) throw e
                throw PdfMasterException(ErrorCode.CORRUPTED, cause = e)
            }
        }
    }

    /** Opens a working copy for editing. Working copies are decrypted beforehand, so restrictions still present are real. */
    fun openForEditing(file: File, temp: File): PDDocument {
        val doc = open(file, temp)
        if (doc.numberOfPages == 0) {
            doc.close()
            throw PdfMasterException(ErrorCode.EMPTY_FILE)
        }
        if (doc.isEncrypted) {
            val p = permissions(doc.currentAccessPermission)
            if (!p.modify && !p.assemble && !p.annotate) {
                doc.close()
                throw PdfMasterException(ErrorCode.PERMISSION_RESTRICTED)
            }
            doc.isAllSecurityToBeRemoved = true
        }
        return doc
    }

    fun newDocument(temp: File): PDDocument = PDDocument(memory(temp))

    /** Writes next to [target] first and renames at the end, so a half-written file never carries the final name. */
    fun save(doc: PDDocument, target: File, ctx: JobContext) =
        writeAtomically(target, ctx) { out -> doc.save(out) }

    fun writeAtomically(target: File, ctx: JobContext, block: (OutputStream) -> Unit) {
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        var done = false
        try {
            guard {
                FileOutputStream(part).use { raw ->
                    val out = BufferedOutputStream(CancellableOutput(raw, ctx.checkCancelled), 1 shl 16)
                    block(out)
                    out.flush()
                    raw.fd.sync()
                }
            }
            ctx.checkCancelled()
            if (!part.renameTo(target)) throw PdfMasterException(ErrorCode.PROCESSING_FAILED)
            done = true
        } finally {
            if (!done) part.delete()
        }
    }

    fun requireSpace(dir: File, needed: Long) {
        dir.mkdirs()
        if (dir.usableSpace < needed + RESERVE) throw PdfMasterException(ErrorCode.LOW_STORAGE)
    }

    private class CancellableOutput(out: OutputStream, private val check: () -> Unit) : FilterOutputStream(out) {
        override fun write(b: ByteArray, off: Int, len: Int) {
            check()
            out.write(b, off, len)
        }

        /** PDFBox closes the stream it writes to, but the file must stay open until it has reached the disk. */
        override fun close() = flush()
    }

    companion object {
        private const val RESERVE = 20L * 1024 * 1024

        fun permissions(p: AccessPermission): DocumentPermissions =
            if (p.isOwnerPermission) DocumentPermissions.ALL else DocumentPermissions(
                modify = p.canModify(),
                assemble = p.canAssembleDocument() || p.canModify(),
                extract = p.canExtractContent(),
                annotate = p.canModifyAnnotations() || p.canModify(),
                print = p.canPrint(),
                fill = p.canFillInForm() || p.canModifyAnnotations() || p.canModify(),
            )

        private fun isNoSpace(e: Throwable?): Boolean = generateSequence(e) { it.cause }.take(8)
            .any { (it as? ErrnoException)?.errno == OsConstants.ENOSPC || it.message?.contains("ENOSPC") == true }

        /** Translates low-level failures. Cancellation and already translated errors pass through untouched. */
        fun <T> guard(block: () -> T): T = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: PdfMasterException) {
            throw e
        } catch (e: OutOfMemoryError) {
            throw PdfMasterException(ErrorCode.OUT_OF_MEMORY, cause = e)
        } catch (e: Exception) {
            // PDFBox wraps exceptions thrown by our output stream, so look for a cancellation underneath.
            generateSequence<Throwable>(e) { it.cause }.take(8).firstOrNull { it is CancellationException }?.let { throw it }
            throw PdfMasterException(if (isNoSpace(e)) ErrorCode.LOW_STORAGE else ErrorCode.PROCESSING_FAILED, cause = e)
        } catch (e: StackOverflowError) {
            // Maliciously nested documents can exhaust the stack of a recursive parser.
            throw PdfMasterException(ErrorCode.CORRUPTED, cause = e)
        }
    }
}

internal fun PdfMatrix.toBox(): Matrix =
    Matrix(a.toFloat(), b.toFloat(), c.toFloat(), d.toFloat(), e.toFloat(), f.toFloat())

internal val PDPage.box: PageBox
    get() {
        val c: PDRectangle = cropBox
        return PageBox(c.lowerLeftX, c.lowerLeftY, c.width, c.height, rotation)
    }
