package com.pdfmaster.core.engine

import android.content.Context
import com.pdfmaster.core.domain.DocumentInfo
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FormInfo
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.MetadataValues
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PermissionSettings
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File
import java.io.RandomAccessFile
import java.text.DateFormat
import java.util.Calendar

/** Reads document properties and prepares decrypted working copies for users who know the password. */
class DocumentInspector(private val context: Context) {
    private val files = PdfFiles(context)

    /** Cheap test for the /Encrypt marker, which is never compressed. False positives only cost time. */
    fun mayBeEncrypted(file: File): Boolean {
        val needle = "/Encrypt".toByteArray()
        val buf = ByteArray(1 shl 16)
        var keep = 0
        file.inputStream().use { s ->
            while (true) {
                val n = s.read(buf, keep, buf.size - keep)
                if (n < 0) return false
                val end = keep + n
                outer@ for (i in 0..end - needle.size) {
                    for (j in needle.indices) if (buf[i + j] != needle[j]) continue@outer
                    return true
                }
                keep = minOf(needle.size - 1, end)
                System.arraycopy(buf, end - keep, buf, 0, keep)
            }
        }
    }

    /** Whether the pointer at the end of the file leads to a cross-reference table or stream, as the format requires. */
    fun indexIntact(file: File): Boolean = runCatching {
        RandomAccessFile(file, "r").use { f ->
            val tail = ByteArray(minOf(1024L, f.length()).toInt())
            f.seek(f.length() - tail.size)
            f.readFully(tail)
            val text = String(tail, Charsets.ISO_8859_1)
            if (!text.contains("%%EOF")) return@use false
            val at = Regex("startxref\\s+(\\d+)").findAll(text).lastOrNull()?.groupValues?.get(1)?.toLong() ?: return@use false
            if (at !in 1 until f.length()) return@use false
            val head = ByteArray(minOf(32L, f.length() - at).toInt())
            f.seek(at)
            f.readFully(head)
            String(head, Charsets.ISO_8859_1).trimStart().let { it.startsWith("xref") || Regex("^\\d+ \\d+ obj").containsMatchIn(it) }
        }
    }.getOrDefault(false)

    fun inspect(file: File, temp: File, password: String = ""): DocumentInfo = files.open(file, temp, password).use { info(it) }

    /** Writes a decrypted copy to [target]. Requires a password that opens the document. */
    fun decrypt(file: File, target: File, temp: File, password: String): DocumentInfo = files.open(file, temp, password).use { doc ->
        val info = info(doc)
        doc.isAllSecurityToBeRemoved = true
        files.requireSpace(target.parentFile!!, file.length())
        files.save(doc, target, JobContext(target.parentFile!!, temp, temp))
        info
    }

    /**
     * Takes the annotations that the editor can change out of a document. [target] becomes a copy without them, to be
     * shown below the editable elements. Returns an empty map, and writes nothing, when there are none.
     */
    fun lift(file: File, target: File, temp: File): Map<Int, List<OverlayElement>> = files.open(file, temp).use { doc ->
        PdfFiles.guard {
            val found = LinkedHashMap<Int, List<OverlayElement>>()
            doc.pages.forEachIndexed { p, page ->
                val known = Annotations.read(page, p)
                if (known.isNotEmpty()) {
                    found[p] = known.map { it.element }
                    page.annotations = Annotations.without(page.annotations, known.map { it.dict })
                }
            }
            if (found.isNotEmpty()) {
                files.requireSpace(target.parentFile!!, file.length())
                files.save(doc, target, JobContext(target.parentFile!!, temp, temp))
            }
            found
        }
    }

    /** What the links of a document do, by page. Nothing is followed or run. */
    fun links(file: File, temp: File, checkCancelled: () -> Unit = {}): Map<Int, List<PageLink>> = files.open(file, temp).use { doc -> PdfFiles.guard { LinkReader(doc).read(checkCancelled) } }

    /** The form of a document. Its scripts are noticed but never run. */
    fun form(file: File, temp: File): FormInfo = files.open(file, temp).use { doc -> PdfFiles.guard { FormReader(doc).info() } }

    private fun info(doc: PDDocument): DocumentInfo {
        val meta = doc.documentInformation
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        fun date(read: () -> Calendar?) = runCatching { read()?.let { format.format(it.time) } }.getOrNull()
        val access = doc.currentAccessPermission
        val enc = if (doc.isEncrypted) doc.encryption else null
        return DocumentInfo(
            pageCount = doc.numberOfPages,
            encrypted = doc.isEncrypted,
            encryption = enc?.let {
                when {
                    it.version >= 5 -> "AES, 256-bit"
                    it.version == 4 -> {
                        val cf = it.stdCryptFilterDictionary?.cryptFilterMethod?.name
                        if (cf == "AESV2") "AES, 128-bit" else "RC4, 128-bit"
                    }
                    else -> "RC4, ${it.length}-bit"
                }
            },
            ownerAccess = !doc.isEncrypted || access.isOwnerPermission,
            permissions = PdfFiles.permissions(access),
            signed = runCatching { doc.signatureDictionaries.isNotEmpty() }.getOrDefault(false),
            version = doc.version.toString(),
            metadata = MetadataValues(
                meta.title.orEmpty(), meta.author.orEmpty(), meta.subject.orEmpty(), meta.keywords.orEmpty(),
                meta.creator.orEmpty(), meta.producer.orEmpty(),
            ),
            created = date { meta.creationDate },
            modified = date { meta.modificationDate },
            declared = enc?.let { e -> AccessPermission(e.permissions).let { PermissionSettings(it.canPrint(), it.canExtractContent(), it.canModify(), it.canModifyAnnotations(), it.canFillInForm()) } } ?: PermissionSettings(),
        )
    }
}

internal class SecurityOps(private val context: Context, private val files: PdfFiles) {
    fun protect(spec: JobSpec.Protect, target: File, ctx: JobContext): Int {
        val secrets = ctx.secrets ?: throw PdfMasterException(ErrorCode.SECRET_EXPIRED)
        if (secrets.openPassword.isEmpty() && secrets.ownerPassword.isEmpty()) {
            throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Enter a password")
        }
        if (!spec.permissions.isUnrestricted && (secrets.ownerPassword.isEmpty() || secrets.ownerPassword == secrets.openPassword)) {
            throw PdfMasterException(ErrorCode.INVALID_SETTINGS, "Restrictions need an owner password that differs from the opening password")
        }
        val count = files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
            val p = AccessPermission().apply {
                setCanPrint(spec.permissions.print)
                setCanPrintDegraded(spec.permissions.print)
                setCanPrintFaithful(spec.permissions.print)
                setCanExtractContent(spec.permissions.copy)
                setCanModify(spec.permissions.modify)
                setCanAssembleDocument(spec.permissions.modify)
                setCanModifyAnnotations(spec.permissions.annotate)
                setCanFillInForm(spec.permissions.fill ?: spec.permissions.annotate)
                // Screen readers must keep working even when copying is restricted.
                setCanExtractForAccessibility(true)
            }
            val owner = secrets.ownerPassword.ifEmpty { secrets.openPassword }
            val policy = StandardProtectionPolicy(owner, secrets.openPassword, p).apply {
                encryptionKeyLength = 256
                isPreferAES = true
            }
            // Strong encryption is a PDF 1.7 extension.
            if (doc.version < 1.7f) doc.version = 1.7f
            PdfFiles.guard { doc.protect(policy) }
            files.save(doc, target, ctx)
            ctx.progress(1, 2)
            doc.numberOfPages
        }
        verify(target, secrets.openPassword, spec, ctx)
        ctx.progress(2, 2)
        return count
    }

    /** Proves the protection by reopening the written file, with two independent engines. */
    private fun verify(file: File, openPassword: String, spec: JobSpec.Protect, ctx: JobContext) {
        fun fail(): Nothing {
            file.delete()
            throw PdfMasterException(ErrorCode.VALIDATION_FAILED)
        }
        if (openPassword.isNotEmpty()) {
            val opened = try {
                PdfRenderSession.open(context, file).close()
                true
            } catch (e: PdfMasterException) {
                if (e.code != ErrorCode.PASSWORD_REQUIRED) fail()
                false
            }
            if (opened) fail()
        }
        runCatching { PdfRenderSession.open(context, file, openPassword.ifEmpty { null }).close() }.onFailure { fail() }
        files.open(file, ctx.tempDir, openPassword).use { doc ->
            if (!doc.isEncrypted) fail()
            val a = doc.currentAccessPermission
            val w = spec.permissions
            if (!w.isUnrestricted && (a.isOwnerPermission || a.canPrint() != w.print || a.canExtractContent() != w.copy || a.canModify() != w.modify)) fail()
        }
    }

    fun unlock(spec: JobSpec.Unlock, target: File, ctx: JobContext): Int =
        files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            files.save(doc, target, ctx)
            val n = doc.numberOfPages
            files.open(target, ctx.tempDir).use {
                if (it.isEncrypted) {
                    target.delete()
                    throw PdfMasterException(ErrorCode.VALIDATION_FAILED)
                }
            }
            ctx.progress(1, 1)
            n
        }

    fun metadata(spec: JobSpec.Metadata, target: File, ctx: JobContext): Int =
        files.openForEditing(File(spec.source.path), ctx.tempDir).use { doc ->
            PdfFiles.guard {
                val i = doc.documentInformation
                val v = spec.values
                fun set(key: COSName, value: String) {
                    if (value.isBlank()) i.cosObject.removeItem(key) else i.cosObject.setString(key, value.trim())
                }
                set(COSName.TITLE, v.title)
                set(COSName.AUTHOR, v.author)
                set(COSName.SUBJECT, v.subject)
                set(COSName.KEYWORDS, v.keywords)
                set(COSName.CREATOR, v.creator)
                set(COSName.PRODUCER, v.producer)
                i.modificationDate = Calendar.getInstance()
                doc.documentInformation = i
                // An old XMP packet would contradict the new values in viewers that prefer it.
                doc.documentCatalog.cosObject.removeItem(COSName.METADATA)
            }
            files.save(doc, target, ctx)
            ctx.progress(1, 1)
            doc.numberOfPages
        }
}
