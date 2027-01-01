package com.pdfmaster.docs.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.pdfmaster.core.domain.AppJson
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.ProjectKind
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.core.engine.ImagePipeline
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saves unfinished editing sessions. Each project owns a folder with its state and private copies of its sources, so a
 * session can be resumed even when the original was moved or its permission was revoked.
 */
@Singleton
class ProjectStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ProjectDao,
    private val storage: Storage,
) {
    private val lock = Mutex()
    val projects: Flow<List<ProjectEntity>> = dao.observe()

    fun newId(): String = UUID.randomUUID().toString()
    suspend fun get(id: String): ProjectEntity? = dao.get(id)

    suspend fun <T> save(id: String, kind: ProjectKind, title: String, pageCount: Int, serializer: KSerializer<T>, state: T) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val dir = storage.project(id).apply { mkdirs() }
                val part = File(dir, "state.part")
                part.outputStream().use { o ->
                    o.write(AppJson.encodeToString(serializer, state).toByteArray())
                    o.fd.sync()
                }
                val current = File(dir, STATE)
                // The previous version stays as a fallback in case the device loses power right now.
                if (current.exists()) current.copyTo(File(dir, BACKUP), overwrite = true)
                if (!part.renameTo(current)) throw PdfMasterException(ErrorCode.LOW_STORAGE)
                val now = System.currentTimeMillis()
                val old = dao.get(id)
                dao.put(ProjectEntity(id, kind.name, title, pageCount, old?.createdAt ?: now, now, null))
            }
        }

    suspend fun <T> load(id: String, serializer: KSerializer<T>): T = withContext(Dispatchers.IO) {
        val dir = storage.project(id)
        for (n in listOf(STATE, BACKUP)) {
            runCatching { return@withContext AppJson.decodeFromString(serializer, File(dir, n).readText()) }
        }
        throw PdfMasterException(ErrorCode.SOURCE_MISSING)
    }

    suspend fun markExported(id: String) = dao.setExported(id, System.currentTimeMillis())

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        dao.delete(id)
        storage.project(id).deleteRecursively()
    }

    /** Private copy of a document inside the project folder. */
    suspend fun adopt(id: String, file: File, name: String): SourceFile = withContext(Dispatchers.IO) {
        val dir = storage.project(id).apply { mkdirs() }
        if (dir.usableSpace < file.length() + 20_000_000) throw PdfMasterException(ErrorCode.LOW_STORAGE)
        val target = File(dir, "src_${UUID.randomUUID()}.pdf")
        file.copyTo(target)
        SourceFile(target.path, name)
    }

    /** Copies a picture into the project. Throws IMAGE_FAILED when Android cannot decode it. */
    suspend fun addImage(id: String, uri: Uri): ImageItem = withContext(Dispatchers.IO) {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Picture"
        val target = newImageFile(id)
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw PdfMasterException(ErrorCode.IMAGE_FAILED, name)
            input.use { i -> target.outputStream().use { i.copyTo(it) } }
            describe(target, name)
        } catch (e: Exception) {
            target.delete()
            throw e as? PdfMasterException ?: PdfMasterException(ErrorCode.IMAGE_FAILED, name, e)
        }
    }

    fun newImageFile(id: String): File = File(storage.project(id).apply { mkdirs() }, "img_${UUID.randomUUID()}")

    fun describe(file: File, name: String): ImageItem {
        val (w, h) = ImagePipeline.inspect(file) ?: throw PdfMasterException(ErrorCode.IMAGE_FAILED, name)
        return ImageItem(UUID.randomUUID().toString(), file.path, name, w, h, file.length())
    }

    /** Deletes what was never saved as a project: editors left without changes, watermark and batch pictures. */
    suspend fun removeOrphans() = withContext(Dispatchers.IO) {
        val known = dao.ids().toSet()
        val old = System.currentTimeMillis() - 24L * 3600 * 1000
        for (dir in storage.projects.listFiles().orEmpty()) {
            if (dir.name in known) continue
            // Recent files may belong to a screen that Android is about to restore.
            dir.listFiles()?.filter { it.lastModified() < old }?.forEach { it.delete() }
            if (dir.list().isNullOrEmpty()) dir.delete()
        }
    }

    private companion object {
        const val STATE = "state.json"
        const val BACKUP = "state.bak"
    }
}

@Singleton
class SignatureStore @Inject constructor(private val storage: Storage) {
    fun list(): List<File> = storage.signatures.listFiles { f -> f.extension == "png" }.orEmpty().sortedByDescending { it.lastModified() }

    fun keep(source: File): File = File(storage.signatures, "${UUID.randomUUID()}.png").also { source.copyTo(it) }
    fun delete(file: File) {
        if (file.parentFile == storage.signatures) file.delete()
    }
}
