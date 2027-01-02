package com.pdfmaster.docs

import android.app.Notification
import android.app.NotificationManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.PageNumberSettings
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.PageRef
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.core.engine.PdfRenderSession
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.JobStatus
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.work.NewJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Protected documents stay protected, and long work is neither lost nor endless. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class SafetyTest : AppTestBase() {
    private fun code(block: suspend () -> Unit): ErrorCode? = try {
        runBlocking { block() }
        null
    } catch (e: PdfMasterException) {
        e.code
    }

    private fun locked(f: File) = code { PdfRenderSession.open(app, f).close() } == ErrorCode.PASSWORD_REQUIRED

    private fun created(batch: String): List<DocumentEntity> = runBlocking {
        val jobs = parts.queue.observe(batch).first { l -> l.all { it.status !in setOf(JobStatus.QUEUED, JobStatus.RUNNING) } }
        assertEquals(jobs.map { it.errorDetail }.toString(), List(jobs.size) { JobStatus.SUCCEEDED }, jobs.map { it.status })
        parts.documents.all.first().filter { it.tool != null }
    }

    private fun unlocked() = seed("locked.pdf").also { runBlocking { parts.documents.prepare(it.id, "open123") } }

    private fun keepsPassword(f: File) {
        wait("opens with the password you entered")
        // The pages are shown, because the password was entered in this session.
        wait("Page 1 of 12")
        assertTrue("the copy must ask for the password", locked(f))
    }

    @Test fun anEditedCopyKeepsItsPassword() {
        val doc = unlocked()
        launch()
        openTool(Tool.GRAYSCALE, doc)
        export()
        val f = result().single()
        keepsPassword(f)
        PdfRenderSession.open(app, f, "open123").use { assertEquals(12, it.pageCount) }
    }

    @Test fun resultsCarryTheNameOfTheirTool() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("locked.pdf")
        launch()
        openTool(Tool.ROTATE, doc)
        field("Password", "open123")
        tap("Open")
        icon("Page 1")
        export(); tap("Create")
        val f = result().single()
        wait(Tool.ROTATE.title)
        keepsPassword(f)
        PdfRenderSession.open(app, f, "open123").use { v -> assertTrue(v.pageSizes[0].run { width > height } && v.pageSizes[1].run { width < height }) }
        assertEquals(Tool.ROTATE.name, runBlocking { parts.documents.byPath(f.path) }!!.tool)
    }

    @Test fun unfinishedWorkOnAProtectedDocumentStaysLocked() = runBlocking {
        val doc = unlocked()
        val work = File(parts.documents.prepare(doc.id).source.path)
        val original = parts.documents.protectedOriginal(work)!!
        val own = File(parts.projects.adopt("p1", original, doc.name).path)
        assertTrue("the project must not hold an open copy", locked(own))
        val open = parts.documents.openKept(own, like = work)
        assertEquals(12, pages(open).size)
        assertEquals("open123", parts.documents.protectionFor(listOf(open.path))!!.secrets.openPassword)
        // Another document's work, whose password this session doesn't know.
        val other = File(parts.projects.adopt("p2", original, doc.name).path)
        assertEquals(ErrorCode.PASSWORD_REQUIRED, code { parts.documents.openKept(other) })
        assertEquals(ErrorCode.WRONG_PASSWORD, code { parts.documents.openKept(other, "no") })
        assertEquals(12, pages(parts.documents.openKept(other, "open123")).size)
        val restricted = File(parts.projects.adopt("p3", parts.documents.localFile(seed("restricted.pdf")), "r.pdf").path)
        assertEquals(ErrorCode.PERMISSION_RESTRICTED, code { parts.documents.openKept(restricted) { it.modify } })
        assertEquals(12, pages(parts.documents.openKept(restricted, "owner123") { it.modify }).size)
    }

    @Test fun joinedFilesAreProtectedLikeTheirParts() = runBlocking {
        val locked = seed("locked.pdf")
        val restricted = seed("restricted.pdf")
        val plain = seed("one.pdf")
        val docs = listOf(parts.documents.prepare(plain.id), parts.documents.prepare(restricted.id), parts.documents.prepare(locked.id, "open123"))
        val p = parts.documents.protectionFor(docs.map { it.source.path })!!
        assertEquals("open123", p.secrets.openPassword)
        assertTrue("nobody knows the new owner password", p.secrets.ownerPassword.length > 60 && p.session == "open123")
        assertTrue(!p.permissions.modify && !p.permissions.copy)
        assertNull("a plain document needs nothing", parts.documents.protectionFor(listOf(docs[0].source.path)))
        val only = parts.documents.protectionFor(listOf(docs[1].source.path))!!
        assertEquals("", only.secrets.openPassword)
        assertNotNull("a file that is repaired keeps its restrictions too", parts.documents.protectionOf(parts.documents.localFile(restricted)))
    }

    @Test fun aForgottenPasswordNeverGivesAnOpenCopy() {
        val doc = seed("locked.pdf")
        // As after a restart: the decrypted working copy is still needed, but the password is gone.
        val copy = File(parts.storage.unlocked, "${doc.id}-u.pdf").apply { writeBytes(bytes("twelve.pdf")) }
        val spec = JobSpec.Assemble(listOf(SourceFile(copy.path, doc.name)), listOf(PageRef.Source(0, 0)), "never")
        val batch = runBlocking { parts.queue.submit(Tool.ORGANIZE.name, listOf(NewJob("never", spec))) }
        val job = runBlocking { parts.queue.observe(batch).first { l -> l.all { it.status !in setOf(JobStatus.QUEUED, JobStatus.RUNNING) } } }.single()
        assertEquals(ErrorCode.SECRET_EXPIRED.name, job.error)
        assertTrue(parts.storage.library.list().orEmpty().none { it.startsWith("never") })
    }

    @Test fun picturesOfAProtectedDocumentComeWithAWarning() {
        val doc = unlocked()
        launch()
        openTool(Tool.TO_IMAGES, doc)
        tap("Save as")
        wait("the new files won’t be")
    }

    @Test fun longWorkIsAnnouncedAndCanBeStopped() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("thousand.pdf")
        launch()
        val batch = runBlocking {
            val w = parts.documents.prepare(doc.id)
            parts.queue.submit(Tool.NUMBERS.name, listOf(NewJob("long", JobSpec.Stamp(w.source, null, numbers = PageNumberSettings(), outputName = "long"))))
        }
        val manager = app.getSystemService(NotificationManager::class.java)
        fun running() = manager.activeNotifications.firstOrNull { it.notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0 }?.notification
        ui.waitUntil("the notification", 90_000) { running() != null }
        val text = running()!!.extras.let { "${it.getCharSequence(Notification.EXTRA_TITLE)} ${it.getCharSequence(Notification.EXTRA_TEXT)}" }
        assertTrue(text, Tool.NUMBERS.title in text && "thousand" !in text)
        runBlocking { parts.queue.cancelBatch(batch) }
        ui.waitUntil("the notification to go", 60_000) { running() == null }
        assertTrue(created(runBlocking { parts.queue.submit(Tool.BLANK.name, listOf(NewJob("after", JobSpec.Assemble(emptyList(), listOf(PageRef.Blank(SizePt(595f, 842f))), "after")))) }).single().name.startsWith("after"))
    }
}
