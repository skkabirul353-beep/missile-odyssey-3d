package com.pdfmaster.docs.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** All app-private folders in one place. */
@Singleton
class Storage @Inject constructor(@ApplicationContext context: Context) {
    /** Finished results. The only folder that can be shared with other apps. */
    val library = File(context.filesDir, "library")
    /** Copies of documents that arrived without a lasting permission, e.g. shared from a mail app. */
    val imported = File(context.filesDir, "imported")
    val projects = File(context.filesDir, "projects")
    val signatures = File(context.filesDir, "signatures")
    val jobs = File(context.filesDir, "jobs")
    /** Working copies of external documents; rebuilt from the original whenever they are missing. */
    val work = File(context.cacheDir, "work")
    /** Decrypted working copies. Removed at the next start at the latest. */
    val unlocked = File(context.cacheDir, "unlocked")
    val temp = File(context.cacheDir, "tmp")
    /** Copies handed to other apps when a document that lives elsewhere is shared. */
    val share = File(context.cacheDir, "share")

    init {
        listOf(library, imported, projects, signatures, jobs, work, unlocked, temp, share).forEach { it.mkdirs() }
    }

    fun job(id: String) = File(jobs, id)
    fun project(id: String) = File(projects, id)
    fun tempFile(ext: String): File = File.createTempFile("temp", ".$ext", temp.apply { mkdirs() })
    fun tempDir(): File = File(temp, java.util.UUID.randomUUID().toString()).apply { mkdirs() }

    /** Removes working data that no queued job still needs. */
    fun cleanUp(jobsActive: Boolean) {
        // A half-written result can only remain after the process was killed.
        val day = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        share.listFiles()?.filter { it.lastModified() < day }?.forEach { it.deleteRecursively() }
        library.walk().filter { it.isFile && it.name.endsWith(".part") }.forEach { if (!jobsActive) it.delete() }
        if (jobsActive) return
        temp.deleteRecursively()
        temp.mkdirs()
        unlocked.deleteRecursively()
        unlocked.mkdirs()
        val old = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(3)
        work.listFiles()?.filter { it.lastModified() < old }?.forEach { it.delete() }
    }
}
