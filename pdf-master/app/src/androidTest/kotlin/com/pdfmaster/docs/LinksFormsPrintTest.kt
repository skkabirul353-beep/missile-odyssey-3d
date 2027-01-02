package com.pdfmaster.docs

import android.content.ClipboardManager
import android.content.Intent
import android.os.CancellationSignal
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintManager
import android.print.PrintWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.test.espresso.intent.Intents.getIntents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.PermissionSettings
import com.pdfmaster.core.domain.PrintScale
import com.pdfmaster.core.domain.Secrets
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.core.engine.DocumentInspector
import com.pdfmaster.core.engine.EngineProcessor
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.core.engine.PdfRenderSession
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.work.PagesAdapter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit

/** Links in the viewer, filling in forms and printing, used through the real screens. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LinksFormsPrintTest : AppTestBase() {
    private fun gone(text: String) = ui.waitUntil("“$text” to close", 20_000) { ui.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isEmpty() }
    private fun read() {
        ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 60_000)
        ui.waitUntil("the links to be read", 60_000) { ui.waitForIdle(); actions().isNotEmpty() }
    }
    private fun actions() = ui.onNodeWithTag("viewer").fetchSemanticsNode().config[SemanticsActions.CustomActions].filter { "link" in it.label.lowercase() }
    private fun follow(label: String) { ui.runOnIdle { actions().first { label in it.label }.action() } }
    private fun view(asset: String) { val d = seed(asset); launch(); ui.waitUntilAtLeastOneExists(hasText("Files"), 120_000); ui.onAllNodes(hasText("Files") and hasClickAction()).onFirst().performClick(); tap(d.name); read() }

    /** Touches a place of the first page, given in points, right after the document opened. The last page lies on its side and is the widest. */
    private fun touch(x: Float, y: Float) {
        var inset = 0
        scenario!!.onActivity { a -> inset = a.window.decorView.rootWindowInsets?.let { androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(it).getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout()).top } ?: 0 }
        ui.onNodeWithTag("viewer").performTouchInput { val k = width / 841.89f; click(Offset((x + (841.89f - 595.276f) / 2) * k, inset + 62.dp.toPx() + (y + 8) * k)) }
    }

    @Test fun linksAskBeforeTheyLeaveTheApp() {
        view("links.pdf")
        intending(hasAction(Intent.ACTION_VIEW)).respondWith(picked(link("one.pdf")))
        intending(hasAction(Intent.ACTION_SENDTO)).respondWith(picked(link("one.pdf")))
        touch(160f, 841.89f - 765)
        wait("Open this website?")
        wait("https://example.com/start?a=1")
        assertTrue("nothing opens by itself", getIntents().none { it.data?.host == "example.com" })
        tap("Open")
        gone("Open this website?")
        assertEquals(1, getIntents().count { it.action == Intent.ACTION_VIEW && it.data.toString() == "https://example.com/start?a=1" && Intent.CATEGORY_BROWSABLE in it.categories })
        touch(160f, 841.89f - 725)
        wait("Write an email?")
        tap("Cancel")
        gone("Write an email?")
        assertTrue(getIntents().none { it.action == Intent.ACTION_SENDTO })
        follow("evil.example")
        wait("may imitate another website")
        tap("Copy")
        gone("may imitate")
        scenario!!.onActivity { a -> assertEquals("https://evil.example/login", a.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString()) }
    }

    @Test fun linksInsideTheDocumentLeadThereAndBack() {
        view("links.pdf")
        touch(160f, 841.89f - 685)
        wait("3 / 4")
        wait("Back to page 1")
        tap("Back to page 1")
        wait("1 / 4")
        gone("Back to page 1")
        touch(160f, 841.89f - 445)
        wait("Back to page 1")
        wait("4 / 4")
    }

    @Test fun unsafeLinksAreRefused() {
        view("links.pdf")
        for ((y, why) in listOf(605 to "would run a script", 565 to "would start another program", 525 to "another file", 365 to "never sends anything")) {
            touch(160f, 841.89f - y)
            wait(why)
            tap("OK")
            gone(why)
        }
        assertTrue(getIntents().none { it.action == Intent.ACTION_VIEW })
        // Beside the links a tap still does what it always did.
        touch(450f, 400f)
        ui.waitUntil("the bars to leave", 20_000) { ui.onAllNodes(hasText("All tools")).fetchSemanticsNodes().isEmpty() }
    }

    private fun form(f: File) = DocumentInspector(app).form(f, parts.storage.tempDir()).fields.associate { it.name to it.values }

    @Test fun fillsAForm() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("forms.pdf")
        launch()
        openTool(Tool.FORM, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("export"), 180_000)
        ui.onNodeWithTag("export").assertIsNotEnabled()
        tap("Full name")
        field("Your answer", "Ada Lovelace")
        tap("Done")
        wait("Ada Lovelace")
        tap("Code")
        field("Your answer", "1234567")
        wait("At most 6 characters")
        field("Your answer", "নাম")
        tap("Done")
        ui.onAllNodes(hasText("News") and hasClickAction()).onLast().show().performClick()
        tap("Country")
        tap("France")
        tap("Done")
        wait("France")
        // The second button of the group, touched on the page itself.
        ui.onNodeWithTag("formpage1").performTouchInput { val k = width / 595.276f; click(Offset(268f * k, (841.89f - 522) * k)) }
        wait("Cash")
        export()
        val out = result().single()
        val v = form(out)
        assertEquals(listOf("Ada Lovelace"), v["person.name"])
        assertEquals(listOf("নাম"), v["code"])
        assertEquals(listOf("Yes"), v["news"])
        assertEquals(listOf("fr"), v["country"])
        assertEquals(listOf("Cash"), v["pay"])
        assertEquals("the original keeps its values", listOf("Old Name"), form(File(doc.path ?: File(parts.storage.work, "${doc.id}.pdf").path))["person.name"])
    }

    @Test fun makesAnswersPermanent() {
        val doc = seed("forms.pdf")
        launch()
        openTool(Tool.FORM, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("tab_Save as"), 180_000)
        ui.onNodeWithTag("tab_Save as").show().performClick()
        tap("Make answers permanent")
        export()
        val out = result().single()
        assertTrue(form(out).isEmpty())
        assertTrue("Old Name" in pages(out)[0])
    }

    @Test fun explainsFormsItCannotFill() {
        val xfa = seed("xfa.pdf")
        val none = seed("one.pdf")
        launch()
        openTool(Tool.FORM, xfa)
        wait("It is an XFA form", 180)
        backToTools()
        openTool(Tool.FORM, none)
        wait("This PDF has no form fields", 180)
        tap("Write with Annotate")
        ui.waitUntilAtLeastOneExists(hasTestTag("editor"), 60_000)
    }

    @Test fun printsWithTheAndroidWindow() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("forms.pdf")
        launch()
        openTool(Tool.PRINT, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("export") and isEnabled(), 180_000)
        ui.onNodeWithTag("export").performClick()
        var jobs = emptyList<String>()
        val end = System.currentTimeMillis() + 60_000
        while (jobs.isEmpty() && System.currentTimeMillis() < end) { scenario!!.onActivity { a -> jobs = a.getSystemService(PrintManager::class.java).printJobs.map { it.info.label } }; Thread.sleep(500) }
        assertEquals(listOf("PDF Master: forms"), jobs.takeLast(1))
        var top = ""
        while ("printspooler" !in top && System.currentTimeMillis() < end) { top = shell("dumpsys activity activities").lines().filter { "ResumedActivity" in it }.joinToString(); Thread.sleep(500) }
        assertTrue("Android's print window is open: $top", "printspooler" in top)
        // The window counts the pages and draws them only after it got them from the app.
        val seen = LinkedHashSet<String>()
        fun walk(n: android.view.accessibility.AccessibilityNodeInfo?) { if (n == null) return; listOfNotNull(n.text, n.contentDescription).forEach { seen += it.toString() }; for (i in 0 until n.childCount) walk(n.getChild(i)) }
        val until = System.currentTimeMillis() + 120_000
        while (seen.none { Regex("Page 1 of 2").containsMatchIn(it) } && System.currentTimeMillis() < until) { walk(inst.uiAutomation.rootInActiveWindow); Thread.sleep(1_000) }
        android.util.Log.i("AppTest", "print window: $seen")
        assertTrue("The window shows the pages: $seen", seen.any { "Page 1 of 2" in it })
        shell("input keyevent 4")
    }

    private fun shell(c: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).use { String(it.readBytes()) }

    @Test fun laysPagesOutForThePrinter() {
        val doc = seed("mixed.pdf")
        launch()
        val file = File(doc.path ?: File(parts.storage.work, "${doc.id}.pdf").path)
        val sizes = PdfRenderSession.open(app, file).use { it.pageSizes }
        val temp = parts.storage.tempDir()
        val problems = ArrayList<Throwable>()
        val adapter = PagesAdapter(EngineProcessor(app, OcrLanguages(app)), temp, file, "mixed", sizes, PrintScale.FIT) { problems += it }
        val window = PrintWindow(adapter)
        fun attributes(m: PrintAttributes.MediaSize) = PrintAttributes.Builder().setMediaSize(m).setResolution(PrintAttributes.Resolution("r", "300", 300, 300)).setMinMargins(PrintAttributes.Margins(250, 250, 250, 250)).build()
        val out = File(app.cacheDir, "printed.pdf")
        // Writing ends on the main thread, which mustn't be blocked while waiting here.
        window.layout(attributes(PrintAttributes.MediaSize.ISO_A4)).let { (i, changed) -> assertEquals(5, i.pageCount); assertEquals("mixed.pdf", i.name); assertTrue(changed) }
        assertFalse("the same paper needs no new pages", window.layout(attributes(PrintAttributes.MediaSize.ISO_A4)).second)
        assertEquals("finished", window.write(out, arrayOf(PageRange(0, 1))).done())
        PdfRenderSession.open(app, out).use { v -> assertEquals(5, v.pageCount); assertEquals(SizePt(595f, 842f).width, v.pageSizes[0].width, 1f); assertTrue("PAGE 5" in v.plainText(4)) }
        assertTrue(window.layout(attributes(PrintAttributes.MediaSize.NA_LETTER.asLandscape())).second)
        assertEquals("finished", window.write(out, arrayOf(PageRange.ALL_PAGES)).done())
        PdfRenderSession.open(app, out).use { v -> assertTrue(v.pageSizes.all { kotlin.math.abs(it.width - 792f) < 1 && kotlin.math.abs(it.height - 612f) < 1 }) }
        window.layout(attributes(PrintAttributes.MediaSize.ISO_A5))
        val stop = CancellationSignal()
        val last = window.write(out, arrayOf(PageRange.ALL_PAGES), stop)
        stop.cancel()
        assertTrue(last.done() in setOf("cancelled", "finished"))
        adapter.onFinish()
        assertFalse("private copies are removed", temp.exists())
        assertEquals(emptyList<Throwable>(), problems)
    }

    private fun java.util.concurrent.CompletableFuture<String>.done(): String {
        ui.waitUntil("the pages to be written", 60_000) { ui.waitForIdle(); isDone }
        return get(1, TimeUnit.SECONDS)
    }

    @Test fun printingRespectsTheAuthor() {
        assumeFalse("Dialogs with a text field never come to rest on a development machine", onHost)
        val open = seed("one.pdf")
        val folder = File(parts.storage.share, "test").apply { mkdirs() }
        val temp = parts.storage.tempDir()
        val spec = JobSpec.Protect(SourceFile(File(open.path ?: File(parts.storage.work, "${open.id}.pdf").path).path, "one"), "", PermissionSettings(print = false, copy = true, modify = true, annotate = true), "noprint")
        val locked = File(EngineProcessor(app, OcrLanguages(app)).run(spec, JobContext(folder, temp, temp, Secrets("", "owner"))).outputs.single().path)
        val doc = runBlocking { parts.documents.importPdf(FileProvider.getUriForFile(app, app.packageName + ".files", locked)) }
        assertFalse(runBlocking { parts.documents.prepare(doc.id) }.permissions.print)
        launch()
        openTool(Tool.PRINT, doc)
        wait("Owner password required")
    }
}
