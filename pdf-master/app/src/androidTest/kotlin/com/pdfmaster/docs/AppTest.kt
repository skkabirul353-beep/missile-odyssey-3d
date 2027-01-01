package com.pdfmaster.docs

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pdfmaster.core.engine.PdfRenderSession
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.ui.Tool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile

/**
 * Uses the real app like a person would: real screens, real database, real job queue and real documents. Only the
 * system's own file dialogs are answered by the test, because they belong to another app.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app: Context = inst.targetContext.applicationContext
    private val parts get() = app as PdfMasterApp
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun start() {
        Intents.init()
        runBlocking {
            parts.documents.all.first().forEach { parts.documents.deleteForever(it.id) }
            parts.projects.projects.first().forEach { parts.projects.delete(it.id) }
        }
    }

    @After fun stop() {
        scenario?.close()
        Intents.release()
    }

    // ---------------------------------------------------------------- helpers

    /** A content link as another app would hand it over. */
    private fun link(asset: String): Uri {
        val f = File(parts.storage.share, "test/$asset").apply { parentFile!!.mkdirs() }
        inst.context.assets.open(asset).use { i -> f.outputStream().use { i.copyTo(it) } }
        return FileProvider.getUriForFile(app, app.packageName + ".files", f)
    }

    private fun seed(asset: String): DocumentEntity = runBlocking { parts.documents.importPdf(link(asset)) }
    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)) { scenario = ActivityScenario.launch(intent) }
    private fun wait(text: String, seconds: Int = 60) = ui.waitUntil("“$text” on screen", seconds * 1000L) { ui.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(text: String) { wait(text); ui.onAllNodes(hasText(text)).onLast().show().performClick() }
    /** Scrolls to a control where it is part of a scrolling area; dialogs and bars are not. */
    private fun SemanticsNodeInteraction.show() = apply { try { performScrollTo() } catch (_: AssertionError) { } }
    private fun icon(name: String) { ui.waitUntilAtLeastOneExists(hasContentDescription(name), 60_000); ui.onAllNodes(hasContentDescription(name)).onFirst().performClick() }

    private fun openTool(t: Tool) {
        ui.waitUntilAtLeastOneExists(hasText("Tools"), 120_000)
        ui.onAllNodes(hasText("Tools")).onLast().performClick()
        ui.waitUntilAtLeastOneExists(hasTestTag("tools"), 60_000)
        ui.onNodeWithTag("tools").performScrollToNode(hasText(t.title))
        ui.onAllNodes(hasText(t.title)).onLast().performClick()
    }

    private fun openTool(t: Tool, doc: DocumentEntity) {
        openTool(t)
        tap(doc.name)
    }

    private fun field(label: String, value: String) {
        val m = hasSetTextAction() and hasText(label)
        ui.waitUntilAtLeastOneExists(m, 60_000)
        ui.onAllNodes(m).onFirst().show().performTextReplacement(value)
    }

    private fun export() {
        val m = hasTestTag("export") and isEnabled()
        ui.waitUntilAtLeastOneExists(m, 60_000)
        ui.onAllNodes(m).onFirst().performClick()
    }

    /** Waits for the result screen and returns the files that were really created. */
    private fun result(seconds: Int = 240): List<File> {
        ui.waitUntil("the job to finish", seconds * 1000L) { ui.onAllNodesWithTag("done").fetchSemanticsNodes().isNotEmpty() }
        ui.waitUntil("the result to be shown", 30_000) {
            listOf("ready", "No new file needed", "Try again", "finished").any { ui.onAllNodes(hasText(it, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
        val shown = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString(" | ") { it.text }
        assertTrue("The app reported: $shown", "ready" in shown || "finished" in shown)
        return runBlocking { parts.documents.all.first().filter { it.tool != null }.sortedBy { it.path }.map { File(it.path!!) } }.onEach { assertTrue("$it", it.length() > 0) }
    }

    private fun pages(f: File): List<String> = PdfRenderSession.open(app, f).use { v -> List(v.pageCount) { v.plainText(it) } }

    // ------------------------------------------------------------------ tests

    @Test fun opensADocumentFromAnotherAppAndSearchesIt() {
        val uri = link("twelve.pdf")
        launch(Intent(Intent.ACTION_VIEW).setClass(app, MainActivity::class.java).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 120_000)
        wait("twelve")
        icon("Search")
        ui.waitUntilAtLeastOneExists(hasTestTag("search"), 30_000)
        ui.onNodeWithTag("search").performTextReplacement("7")
        wait("1 of ")
    }

    @Test fun everyToolOpens() {
        val doc = seed("twelve.pdf")
        launch()
        for (t in Tool.entries) {
            openTool(t)
            if (t.takesPdf) {
                tap(doc.name)
                val edit = if (t == Tool.ANNOTATE) "editor" else "export"
                ui.waitUntil("${t.title} to open", 90_000) { ui.onAllNodesWithTag(edit).fetchSemanticsNodes().isNotEmpty() }
            } else wait(t.title)
            icon("Back")
            // Tools with a document return to their own list first, or to the tools.
            ui.waitUntil("return from ${t.title}", 30_000) { ui.onAllNodesWithTag("tools").fetchSemanticsNodes().isNotEmpty() || ui.onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().isNotEmpty() }
            if (ui.onAllNodesWithTag("tools").fetchSemanticsNodes().isEmpty()) icon("Back")
        }
    }

    @Test fun organizesPages() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.ORGANIZE, doc)
        icon("Page 1")
        tap("Delete")
        wait("11 pages")
        icon("Undo")
        wait("12 pages")
        icon("Redo")
        icon("Page 1")
        tap("Move to")
        field("New position of the first page", "3")
        tap("Move")
        icon("Close")
        export()
        tap("Create")
        val t = pages(result().single())
        assertEquals(11, t.size)
        assertEquals(listOf(3, 4, 2, 5), t.take(4).map { s -> Regex("\\d+").findAll(s).last().value.toInt() })
    }

    @Test fun putsSeveralPagesOnOneSheet() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.NUP, doc)
        tap("6")
        wait("2 sheets")
        export()
        assertEquals(2, pages(result().single()).size)
    }

    @Test fun mergesPickedDocuments() {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(link("one.pdf"), link("mixed.pdf")))
        launch()
        openTool(Tool.MERGE)
        tap("Choose PDFs")
        wait("6 pages in total")
        export()
        assertEquals(6, pages(result().single()).size)
    }

    @Test fun splitsCompressesAndStamps() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.SPLIT, doc)
        export()
        assertEquals(12, result().sumOf { pages(it).size })
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.NUMBERS, doc)
        export()
        result()
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.WATERMARK, doc)
        field("Text", "SAMPLE COPY")
        export()
        assertTrue(result().any { f -> f.name.contains("watermark") && pages(f).all { it.contains("SAMPLE COPY") } })
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.HEADER, doc)
        field("Text", "Quarterly report")
        export()
        assertTrue(result().any { f -> f.name.contains("header") && pages(f).all { it.contains("Quarterly report") } })
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.BOOKLET, doc)
        export()
        assertTrue(result().any { f -> f.name.contains("booklet", true) && pages(f).size == 6 })
    }

    @Test fun compressesPictures() {
        val doc = seed("photos.pdf")
        launch()
        openTool(Tool.COMPRESS, doc)
        export()
        assertTrue(result().single().length() < doc.bytes)
        wait("Saved")
    }

    @Test fun picturesBecomeAPdf() {
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("scan_en.jpg"), link("scan_photo.jpg")))
        launch()
        openTool(Tool.IMAGES)
        tap("Choose photos")
        ui.waitUntilAtLeastOneExists(hasTestTag("pictures"), 60_000)
        export()
        assertEquals(2, pages(result().single()).size)
    }

    @Test fun readsEnglishFromAScan() {
        val doc = seed("scan.pdf")
        launch()
        openTool(Tool.TEXT, doc)
        export()
        val t = result(600).single().readText()
        assertTrue(t, t.contains("Invoice number 48213") && t.contains("Northfield"))
    }

    @Test fun makesAScanSearchable() {
        val doc = seed("scan.pdf")
        launch()
        openTool(Tool.SEARCHABLE, doc)
        export()
        assertTrue(pages(result(600).single())[0].contains("Invoice"))
    }

    @Test fun savesPagesAsPictures() {
        val doc = seed("mixed.pdf")
        launch()
        openTool(Tool.TO_IMAGES, doc)
        export()
        val files = result()
        assertEquals(5, files.size)
        for (f in files) assertTrue("$f", BitmapFactory.decodeFile(f.path) != null)
    }

    @Test fun protectsAndUnlocks() {
        val doc = seed("one.pdf")
        launch()
        openTool(Tool.PROTECT, doc)
        field("Password", "open sesame")
        field("Repeat password", "open sesame")
        export()
        val f = result().single()
        assertTrue("must not open without the password", runCatching { PdfRenderSession.open(app, f).close() }.isFailure)
        PdfRenderSession.open(app, f, "open sesame").use { assertEquals(1, it.pageCount) }
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.UNLOCK)
        tap(f.name)
        wait("is protected")
        field("Password", "wrong")
        tap("Open")
        wait("wrong", 60)
        field("Password", "open sesame")
        tap("Open")
        export()
        assertTrue(result().any { it.name.contains("unlocked") && pages(it).size == 1 })
    }

    @Test fun editsDocumentProperties() {
        val doc = seed("one.pdf")
        launch()
        openTool(Tool.METADATA, doc)
        field("Title", "Annual Report 2027")
        export()
        val f = result().single()
        val w = runBlocking { parts.documents.run { info(prepare(byPath(f.path)!!.id)) } }
        assertEquals("Annual Report 2027", w.metadata.title)
    }

    @Test fun savesAndSharesTheResult() {
        val target = File(parts.storage.share, "test/saved.pdf").apply { parentFile!!.mkdirs(); delete(); createNewFile() }
        val uri = FileProvider.getUriForFile(app, app.packageName + ".files", target)
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))
        intending(hasAction(Intent.ACTION_CHOOSER)).respondWith(ActivityResult(Activity.RESULT_OK, null))
        val doc = seed("one.pdf")
        val original = link("one.pdf").let { inst.context.assets.open("one.pdf").readBytes() }
        launch()
        openTool(Tool.NUMBERS, doc)
        export()
        val f = result().single()
        ui.onNodeWithTag("save").performScrollTo().performClick()
        wait("Saved to your device")
        assertTrue(f.readBytes().contentEquals(target.readBytes()))
        ui.onNodeWithTag("share").performScrollTo().performClick()
        ui.waitUntil("the share sheet", 30_000) { runCatching { intended(hasAction(Intent.ACTION_CHOOSER)) }.isSuccess }
        assertTrue("the original must not change", original.contentEquals(File(parts.storage.share, "test/one.pdf").readBytes()))
    }

    @Test fun unfinishedWorkSurvives() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.ORGANIZE, doc)
        tap("Reverse")
        icon("Page 1")
        tap("Delete")
        wait("11 pages")
        scenario!!.recreate()
        wait("11 pages")
        scenario!!.close()
        launch()
        tap("Continue where you stopped")
        wait("11 pages")
        export()
        tap("Create")
        assertEquals(11, pages(result().single()).size)
    }

    @Test fun brokenFilesAreExplained() {
        val bad = File(parts.storage.share, "test/broken.pdf").apply { parentFile!!.mkdirs(); writeText("this is not a pdf") }
        launch(Intent(Intent.ACTION_VIEW).setClass(app, MainActivity::class.java).setDataAndType(FileProvider.getUriForFile(app, app.packageName + ".files", bad), "application/pdf"))
        wait("OK", 120)
        tap("OK")
        wait("Search tools")
    }

    @Test fun batchWorksOnSeveralFiles() {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(link("one.pdf"), link("twelve.pdf")))
        launch()
        openTool(Tool.BATCH)
        tap("Page numbers")
        tap("Add")
        wait("2 jobs")
        export()
        assertEquals(listOf(1, 12), result().map { pages(it).size }.sorted())
    }

    @Test fun informationScreensHaveContent() {
        launch()
        tap("Settings")
        tap("Privacy policy")
        wait("Your documents stay on your device")
        icon("Back")
        tap("Open-source licenses")
        tap("PDFium")
        wait("Copyright 2014 The PDFium Authors")
        icon("Back")
        icon("Back")
        tap("Text recognition languages")
        wait("English")
        wait("Included")
    }

    private fun picked(vararg uris: Uri) = ActivityResult(Activity.RESULT_OK, Intent().apply {
        data = uris.singleOrNull()
        clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    })
}
