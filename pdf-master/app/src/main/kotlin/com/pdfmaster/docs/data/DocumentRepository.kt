package com.pdfmaster.docs.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.pdfmaster.core.domain.DocumentInfo
import com.pdfmaster.core.domain.DocumentPermissions
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.OutputFile
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PermissionSettings
import com.pdfmaster.core.domain.Protection
import com.pdfmaster.core.domain.Secrets
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.core.engine.DocumentInspector
import com.pdfmaster.core.engine.PdfRenderSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** A document ready for tools: a readable, unencrypted, app-private file plus what its owner allows. */
data class WorkingDoc(
    val docId: String,
    val file: File,
    val name: String,
    val pageCount: Int,
    val permissions: DocumentPermissions,
    val wasEncrypted: Boolean,
    val encryption: String?,
    val ownerAccess: Boolean,
) {
    val baseName: String get() = FileNames.baseName(name)
    val source: SourceFile get() = SourceFile(file.path, name)
}

/** What could be found out about a file that may be broken. [pages] is zero when it can’t be opened at all. */
class DamagedFile(val file: File, val name: String, val pages: Int, val indexOk: Boolean)

@Singleton
class DocumentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: DocumentDao,
    private val storage: Storage,
    private val inspector: DocumentInspector,
) {
    private val resolver: ContentResolver get() = context.contentResolver
    /** Passwords typed during this app session. Never written to disk. */
    private val passwords = ConcurrentHashMap<String, String>()

    /** How an encrypted document is protected. [owner] is null when the user doesn't have the owner password. */
    private class Lock(val open: String, val owner: String?, val permissions: PermissionSettings, val password: String)
    private val locks = ConcurrentHashMap<String, Lock>()

    val all: Flow<List<DocumentEntity>> = dao.observeAll()
    fun recent(limit: Int): Flow<List<DocumentEntity>> = dao.observeRecent(limit)
    suspend fun get(id: String): DocumentEntity? = dao.get(id)

    private data class Meta(val name: String, val size: Long, val mime: String?)

    private fun query(uri: Uri): Meta {
        var name: String? = null
        var size = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        return Meta(name ?: uri.lastPathSegment ?: "Document", size, runCatching { resolver.getType(uri) }.getOrNull())
    }

    /** Registers a PDF picked by the user. The original stays where it is and is never written to. */
    suspend fun importPdf(uri: Uri): DocumentEntity = withContext(Dispatchers.IO) {
        val meta = query(uri)
        val persisted = runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.isSuccess
        val known = dao.byUri(uri.toString())
        val id = known?.id ?: UUID.randomUUID().toString()
        val target = File(if (persisted) storage.work else storage.imported, "$id.pdf")
        copy(uri, target, meta.size)
        try {
            requirePdf(target)
        } catch (e: PdfMasterException) {
            target.delete()
            throw e
        }
        val pages = pageCount(target)
        val now = System.currentTimeMillis()
        val doc = DocumentEntity(
            id, FileNames.withExtension(meta.name, "pdf"), PDF, if (persisted) null else target.path, uri.toString(), Origin.IMPORTED,
            target.length(), pages, null, known?.createdAt ?: now, now, known?.favourite ?: false,
        )
        dao.put(listOf(doc))
        doc
    }

    /** Private copy of a file to repair. It doesn’t appear in Files, because it may not open anywhere. */
    suspend fun importDamaged(uri: Uri): DamagedFile = withContext(Dispatchers.IO) {
        val meta = query(uri)
        val target = File(storage.work, "repair-${UUID.randomUUID()}.pdf")
        copy(uri, target, meta.size)
        try {
            requirePdf(target)
        } catch (e: PdfMasterException) {
            target.delete()
            throw e
        }
        condition(target, FileNames.withExtension(meta.name, "pdf"))
    }

    suspend fun examine(id: String): DamagedFile = withContext(Dispatchers.IO) {
        val doc = dao.get(id) ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)
        condition(localFile(doc), doc.name)
    }

    private fun condition(f: File, name: String) = DamagedFile(f, name, runCatching { pageCount(f) }.getOrDefault(0), inspector.indexIntact(f))

    private fun requirePdf(f: File) {
        if (f.length() == 0L) throw PdfMasterException(ErrorCode.EMPTY_FILE)
        // The header may be preceded by a little junk according to common practice.
        val head = ByteArray(1024)
        val n = f.inputStream().use { it.read(head) }
        if (n < 5 || !String(head, 0, n, Charsets.ISO_8859_1).contains("%PDF-")) throw PdfMasterException(ErrorCode.UNSUPPORTED_FORMAT)
    }

    /** Zero means unknown, for example while a document is still locked. */
    private fun pageCount(f: File): Int = try {
        PdfRenderSession.open(context, f).use { it.pageCount }
    } catch (e: PdfMasterException) {
        if (e.code == ErrorCode.PASSWORD_REQUIRED) 0 else throw e
    }

    suspend fun copy(uri: Uri, target: File, size: Long = -1) = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        if (size > 0 && target.parentFile!!.usableSpace < size + 20_000_000) throw PdfMasterException(ErrorCode.LOW_STORAGE)
        val part = File(target.parentFile, target.name + ".part")
        try {
            val input = try {
                resolver.openInputStream(uri)
            } catch (e: FileNotFoundException) {
                throw PdfMasterException(ErrorCode.SOURCE_MISSING, cause = e)
            } catch (e: SecurityException) {
                throw PdfMasterException(ErrorCode.ACCESS_DENIED, cause = e)
            } ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)
            input.use { i ->
                part.outputStream().use { o ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = i.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                    }
                }
            }
            if (!part.renameTo(target)) throw PdfMasterException(ErrorCode.PROCESSING_FAILED)
        } catch (e: IOException) {
            throw PdfMasterException(if (target.parentFile!!.usableSpace < 1_000_000) ErrorCode.LOW_STORAGE else ErrorCode.ACCESS_DENIED, cause = e)
        } finally {
            part.delete()
        }
    }

    /** The document's bytes as an app-private file, fetched again from the original location when needed. */
    suspend fun localFile(doc: DocumentEntity): File = withContext(Dispatchers.IO) {
        doc.path?.let { p ->
            val f = File(p)
            if (!f.isFile) throw PdfMasterException(ErrorCode.SOURCE_MISSING)
            return@withContext f
        }
        val cached = File(storage.work, "${doc.id}.pdf")
        if (!cached.isFile) copy(Uri.parse(doc.uri ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)), cached, doc.bytes)
        cached.setLastModified(System.currentTimeMillis())
        cached
    }

    /** Local copy for a thumbnail. Never fetches anything and never returns an encrypted file. */
    suspend fun peekFile(doc: DocumentEntity): File? = withContext(Dispatchers.IO) {
        (doc.path?.let { File(it) } ?: File(storage.work, "${doc.id}.pdf")).takeIf { it.isFile && !inspector.mayBeEncrypted(it) }
    }

    /**
     * Opens a document for a tool. Throws PASSWORD_REQUIRED or WRONG_PASSWORD when the user has to help. Encrypted
     * documents are decrypted into the private cache with the password the user typed.
     */
    suspend fun prepare(docId: String, password: String? = null): WorkingDoc = withContext(Dispatchers.IO) {
        val doc = dao.get(docId) ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)
        val file = localFile(doc)
        val pw = password ?: passwords[docId] ?: ""
        val encrypted = inspector.mayBeEncrypted(file)
        val result = if (!encrypted) {
            WorkingDoc(docId, file, doc.name, pageCount(file), DocumentPermissions.ALL, false, null, true)
        } else {
            val temp = storage.tempDir()
            try {
                val (info, open) = unlock(docId, file, temp, pw)
                if (!info.encrypted) WorkingDoc(docId, file, doc.name, info.pageCount, DocumentPermissions.ALL, false, null, true)
                else WorkingDoc(docId, open, doc.name, info.pageCount, info.permissions, true, info.encryption, info.ownerAccess)
            } finally {
                temp.deleteRecursively()
            }
        }
        if (password != null) passwords[docId] = password
        dao.touch(docId, System.currentTimeMillis())
        if (result.pageCount != doc.pages) dao.setPages(docId, result.pageCount)
        result
    }

    /** A readable version of [file]: itself when it isn't encrypted, otherwise a decrypted copy named after [id]. */
    private fun unlock(id: String, file: File, temp: File, pw: String): Pair<DocumentInfo, File> {
        val info = inspector.inspect(file, temp, pw)
        if (!info.encrypted) return info to file
        val open = File(storage.unlocked, "$id-${if (info.ownerAccess) "o" else "u"}.pdf")
        if (!open.isFile || open.lastModified() < file.lastModified()) inspector.decrypt(file, open, temp, pw)
        if (locks[id]?.password != pw) locks[id] = lock(file, temp, pw, info)
        return info to open
    }

    /** The encrypted file behind a decrypted working copy. Null for files that were never encrypted. */
    suspend fun protectedOriginal(working: File): File? = idOf(working)?.let { original(it) }

    /** Existing annotations as editable elements, with a copy of [working] that doesn't show them. Null when there are none. */
    suspend fun lift(working: File): Pair<File, Map<Int, List<OverlayElement>>>? = withContext(Dispatchers.IO) {
        val temp = storage.tempDir()
        val copy = File(storage.unlocked, "lifted-${UUID.randomUUID()}.pdf")
        try {
            inspector.lift(working, copy, temp).takeIf { it.isNotEmpty() }?.let { copy to it }
        } finally {
            temp.deleteRecursively()
        }
    }

    /** What the links of a document do. Left out for very large files, where reading them would take too long. */
    suspend fun links(working: File): Map<Int, List<com.pdfmaster.core.engine.PageLink>> = reading(working, emptyMap()) { temp, check -> if (working.length() > 40_000_000) emptyMap() else inspector.links(working, temp, check) }

    private suspend fun <T> reading(working: File, otherwise: T, block: (File, () -> Unit) -> T): T = withContext(Dispatchers.IO) {
        val me = currentCoroutineContext()
        val temp = storage.tempDir()
        try {
            block(temp) { me.ensureActive() }
        } catch (e: PdfMasterException) {
            otherwise
        } finally {
            temp.deleteRecursively()
        }
    }

    suspend fun form(working: File): com.pdfmaster.core.domain.FormInfo = withContext(Dispatchers.IO) {
        val temp = storage.tempDir()
        try { inspector.form(working, temp) } finally { temp.deleteRecursively() }
    }

    private fun idOf(f: File): String? = f.takeIf { it.parentFile == storage.unlocked }?.nameWithoutExtension?.dropLast(2)
    private suspend fun original(id: String): File = dao.get(id)?.let { localFile(it) }
        ?: storage.projects.listFiles().orEmpty().map { File(it, "$id.pdf") }.firstOrNull { it.isFile }
        ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)

    /**
     * Opens a document that an unfinished project keeps. Projects store protected documents as they are, so after a
     * restart the password is needed again. [like] is the working copy whose password this session already knows.
     */
    suspend fun openKept(file: File, password: String? = null, like: File? = null, need: (DocumentPermissions) -> Boolean = { true }): File = withContext(Dispatchers.IO) {
        if (!inspector.mayBeEncrypted(file)) return@withContext file
        val id = file.nameWithoutExtension
        val pw = password ?: passwords[id] ?: like?.let(::idOf)?.let { passwords[it] } ?: ""
        val temp = storage.tempDir()
        try {
            val (info, open) = unlock(id, file, temp, pw)
            if (info.encrypted && !need(info.permissions)) throw PdfMasterException(if (password != null) ErrorCode.WRONG_PASSWORD else ErrorCode.PERMISSION_RESTRICTED)
            passwords[id] = pw
            open
        } finally {
            temp.deleteRecursively()
        }
    }

    private fun lock(file: File, temp: File, pw: String, info: DocumentInfo): Lock {
        val free = pw.isEmpty() || runCatching { inspector.inspect(file, temp, "") }.isSuccess
        return Lock(if (free) "" else pw, pw.takeIf { info.ownerAccess }, info.declared, pw)
    }

    /**
     * Protection that results made from the files at [paths] must carry, or null when none of them is protected. Throws
     * SECRET_EXPIRED when a password is needed that is no longer in memory; an unprotected result is never an option.
     */
    suspend fun protectionFor(paths: List<String>): Protection? = withContext(Dispatchers.IO) {
        val ids = paths.mapNotNull { idOf(File(it)) }.distinct()
        merge(ids.map { id -> (locks[id] ?: recall(id)) to dao.get(id)?.name.orEmpty() })
    }

    /** The same for a file that is read directly, without a decrypted copy. */
    suspend fun protectionOf(file: File): Protection? = withContext(Dispatchers.IO) {
        if (!inspector.mayBeEncrypted(file)) return@withContext null
        val temp = storage.tempDir()
        try {
            val info = runCatching { inspector.inspect(file, temp, "") }.getOrNull()
            if (info == null || !info.encrypted) null else merge(listOf(lock(file, temp, "", info) to ""))
        } finally {
            temp.deleteRecursively()
        }
    }

    /** After a restart only documents that open without a password can be read again. */
    private suspend fun recall(id: String): Lock {
        val file = original(id)
        val temp = storage.tempDir()
        try {
            return lock(file, temp, "", inspector.inspect(file, temp, ""))
        } catch (e: PdfMasterException) {
            throw if (e.code == ErrorCode.PASSWORD_REQUIRED || e.code == ErrorCode.WRONG_PASSWORD) PdfMasterException(ErrorCode.SECRET_EXPIRED) else e
        } finally {
            temp.deleteRecursively()
        }
    }

    /** One result can come from several documents. It gets the first password and every restriction. */
    private fun merge(all: List<Pair<Lock, String>>): Protection? {
        if (all.isEmpty()) return null
        val first = all.firstOrNull { it.first.open.isNotEmpty() }
        val open = first?.first?.open.orEmpty()
        val p = all.map { it.first.permissions }.reduce { a, b -> PermissionSettings(a.print && b.print, a.copy && b.copy, a.modify && b.modify, a.annotate && b.annotate, (a.fill ?: a.annotate) && (b.fill ?: b.annotate)) }
        // Without the owner password the restrictions have to stay, so they get one that nobody knows.
        val foreign = all.any { it.first.owner == null && !it.first.permissions.isUnrestricted }
        val owner = if (foreign) UUID.randomUUID().toString() + UUID.randomUUID() else all.firstNotNullOfOrNull { it.first.owner?.ifEmpty { null } } ?: open
        // Opens for everybody and allows everything: there is nothing to keep.
        if (owner.isEmpty() || open.isEmpty() && p.isUnrestricted) return null
        val several = all.mapNotNull { it.first.open.ifEmpty { null } }.distinct().size > 1
        val note = when {
            several -> "This file opens with the password of “${first!!.second}”."
            open.isNotEmpty() -> "This file opens with the password you entered for the original. Use Remove Password if you need a copy without one."
            else -> "The restrictions of the original were kept."
        }
        return Protection(Secrets(open, owner), if (owner == open) PermissionSettings() else p, note, if (foreign) open else owner)
    }

    /** A file whose pages can be shown, or null while it is protected and its password isn't known. */
    suspend fun viewable(d: DocumentEntity): File? = withContext(Dispatchers.IO) {
        val f = d.path?.let(::File)?.takeIf { it.isFile } ?: return@withContext null
        if (!inspector.mayBeEncrypted(f)) f else if (passwords[d.id] == null) null else runCatching { prepare(d.id).file }.getOrNull()
    }

    suspend fun info(w: WorkingDoc): DocumentInfo = withContext(Dispatchers.IO) {
        val doc = dao.get(w.docId) ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)
        val temp = storage.tempDir()
        try {
            inspector.inspect(localFile(doc), temp, passwords[w.docId] ?: "")
        } finally {
            temp.deleteRecursively()
        }
    }

    /** File that may be handed to another app. Documents outside the library are copied for this one action. */
    suspend fun shareable(id: String): Pair<File, String> = withContext(Dispatchers.IO) {
        val doc = dao.get(id) ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)
        val file = localFile(doc)
        if (file.path.startsWith(storage.library.path + "/")) return@withContext file to doc.mime
        val dir = File(storage.share, UUID.randomUUID().toString()).apply { mkdirs() }
        if (dir.usableSpace < file.length() + 20_000_000) throw PdfMasterException(ErrorCode.LOW_STORAGE)
        file.copyTo(File(dir, FileNames.sanitize(FileNames.baseName(doc.name)) + "." + doc.name.substringAfterLast('.', "pdf"))) to doc.mime
    }

    suspend fun registerOutputs(outputs: List<OutputFile>, tool: String, protection: Protection? = null): List<DocumentEntity> {
        val now = System.currentTimeMillis()
        val items = outputs.map {
            DocumentEntity(UUID.randomUUID().toString(), it.name, it.mime, it.path, null, Origin.CREATED, it.bytes, it.pages, tool, now, null)
        }
        // The user has just entered this password for the original, so the copy doesn't ask for it again right away.
        if (protection != null) items.filter { it.isPdf }.forEach { passwords[it.id] = protection.session }
        dao.put(items)
        return items
    }

    suspend fun byPath(path: String): DocumentEntity? = dao.byPath(path)

    suspend fun setFavourite(id: String, value: Boolean) = dao.get(id)?.let { dao.update(it.copy(favourite = value)) }

    /** Renames the library file, or only the entry when the document lives outside the app. */
    suspend fun rename(id: String, newName: String) = withContext(Dispatchers.IO) {
        val doc = dao.get(id) ?: return@withContext
        val ext = doc.name.substringAfterLast('.', "pdf")
        val wanted = FileNames.withExtension(newName, ext)
        if (wanted == doc.name) return@withContext
        val path = doc.path
        if (path != null && doc.origin == Origin.CREATED) {
            val from = File(path)
            val to = File(from.parentFile, FileNames.unique(wanted) { File(from.parentFile, it).exists() })
            if (!from.renameTo(to)) throw PdfMasterException(ErrorCode.PROCESSING_FAILED)
            dao.update(doc.copy(name = to.name, path = to.path))
        } else {
            dao.update(doc.copy(name = wanted))
        }
    }

    suspend fun moveToTrash(id: String) = dao.get(id)?.let { dao.update(it.copy(trashedAt = System.currentTimeMillis())) }
    suspend fun restore(id: String) = dao.get(id)?.let { dao.update(it.copy(trashedAt = null)) }

    /** Deletes app-owned copies. Originals outside the app are only removed from the list. */
    suspend fun deleteForever(id: String) = withContext(Dispatchers.IO + NonCancellable) {
        val doc = dao.get(id) ?: return@withContext
        doc.path?.let { path ->
            val file = File(path)
            file.delete()
            // Results of one job can share a folder. It goes with its last file; a folder that is not empty stays.
            file.parentFile?.takeIf { it.parentFile == storage.library }?.delete()
        }
        File(storage.work, "$id.pdf").delete()
        storage.unlocked.listFiles()?.filter { it.name.startsWith(id) }?.forEach { it.delete() }
        if (doc.path == null && doc.uri != null) runCatching {
            resolver.releasePersistableUriPermission(Uri.parse(doc.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        passwords.remove(id)
        locks.remove(id)
        dao.delete(id)
    }

    suspend fun purgeTrash(before: Long) = dao.trashedBefore(before).forEach { deleteForever(it.id) }

    /** Copies [source] to a place chosen by the user and verifies its length. */
    suspend fun export(source: File, target: Uri) = withContext(Dispatchers.IO) {
        try {
            val out = resolver.openOutputStream(target, "wt") ?: throw PdfMasterException(ErrorCode.ACCESS_DENIED)
            val copied = source.inputStream().use { i -> out.use { o -> i.copyTo(o, 1 shl 16) } }
            if (copied != source.length()) throw PdfMasterException(ErrorCode.PROCESSING_FAILED)
        } catch (e: Exception) {
            withContext(NonCancellable) { runCatching { DocumentsContract.deleteDocument(resolver, target) } }
            throw when (e) {
                is PdfMasterException -> e
                is SecurityException -> PdfMasterException(ErrorCode.ACCESS_DENIED, cause = e)
                is IOException -> PdfMasterException(ErrorCode.ACCESS_DENIED, cause = e)
                else -> e
            }
        }
    }

    /** Saves several files into a folder picked by the user. Returns how many were written. */
    suspend fun exportAll(sources: List<Pair<File, String>>, tree: Uri, onProgress: (Int) -> Unit = {}): Int = withContext(Dispatchers.IO) {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        var n = 0
        for ((file, mime) in sources) {
            ensureActive()
            val target = try {
                DocumentsContract.createDocument(resolver, parent, mime, file.name)
            } catch (e: Exception) {
                throw PdfMasterException(ErrorCode.ACCESS_DENIED, cause = e)
            } ?: throw PdfMasterException(ErrorCode.ACCESS_DENIED)
            export(file, target)
            onProgress(++n)
        }
        n
    }

    companion object {
        const val PDF = "application/pdf"
    }
}
