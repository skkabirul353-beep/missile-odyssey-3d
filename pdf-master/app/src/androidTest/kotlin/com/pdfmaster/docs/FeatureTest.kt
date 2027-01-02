package com.pdfmaster.docs

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pdfmaster.core.domain.ImageElement
import com.pdfmaster.core.domain.InkElement
import com.pdfmaster.core.domain.MarkupElement
import com.pdfmaster.core.domain.MarkupKind
import com.pdfmaster.core.domain.NoteElement
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.ShapeElement
import com.pdfmaster.core.domain.ShapeKind
import com.pdfmaster.core.domain.TextElement
import com.pdfmaster.core.engine.DocumentInspector
import com.pdfmaster.core.engine.PdfRenderSession
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.JobStatus
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.viewer.Viewport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile

/** Operates the controls that the other tests only open, and checks the files that come out. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FeatureTest : AppTestBase() {
    private fun tab(name: String) { ui.waitUntilAtLeastOneExists(hasTestTag("tab_$name"), 60_000); ui.onNodeWithTag("tab_$name").show().performClick() }
    private fun slide(name: String, value: Float) {
        val m = hasContentDescription(name) and SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)
        ui.waitUntilAtLeastOneExists(m, 30_000)
        ui.onAllNodes(m).onFirst().show().performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        ui.waitForIdle()
    }
    /** A line of a menu from below. The simulated sheet of a development machine doesn't take touches. */
    private fun line(text: String) {
        wait(text)
        val n = ui.onAllNodes(hasText(text) and hasClickAction()).onLast()
        if (onHost) n.open() else n.performClick()
    }
    private fun done() = ui.onNodeWithTag("done").performClick()
    private fun created() = runBlocking { parts.documents.all.first() }.filter { it.tool != null }
    /** Result of the newest job only. */
    private fun fresh(before: Set<String>): List<File> { result(); return created().filter { it.id !in before }.sortedBy { it.path }.map { File(it.path!!) } }
    private fun ids() = created().map { it.id }.toSet()
    private fun numbers(f: File) = pages(f).map { s -> Regex("PAGE (\\d+)").find(s)?.groupValues?.get(1)?.toInt() ?: 0 }
    private fun shot(f: File, page: Int = 0, width: Int = 400): Bitmap = PdfRenderSession.open(app, f).use { it.renderPage(page, width) }
    private fun Bitmap.count(test: (Int) -> Boolean) = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }.count(test)
    private fun inspect(f: File, password: String = "") = DocumentInspector(app).inspect(f, parts.storage.tempDir(), password)
    private fun marks(f: File): Map<Int, List<OverlayElement>> = DocumentInspector(app).lift(f, File(parts.storage.temp, "marks-${System.nanoTime()}.pdf"), parts.storage.tempDir())

    @Test fun splitsInEveryWay() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.SPLIT, doc)
        tap("Page ranges")
        field("Ranges", "1-3, 7, 10-")
        wait("Creates 3 files")
        export()
        assertEquals(listOf(listOf(1, 2, 3), listOf(7), listOf(10, 11, 12)), fresh(emptySet()).map(::numbers).sortedBy { it[0] })
        done()
        var old = ids()
        openTool(Tool.SPLIT, doc)
        tap("Every N pages")
        field("Pages per file", "5")
        wait("Creates 3 files")
        export()
        assertEquals(listOf(5, 5, 2), fresh(old).map(::numbers).sortedBy { it[0] }.map { it.size })
        done()
        old = ids()
        openTool(Tool.SPLIT, doc)
        tap("Equal parts")
        field("Number of files", "4")
        wait("Creates 4 files")
        export()
        assertEquals((1..12).toList(), fresh(old).also { assertEquals(4, it.size) }.map(::numbers).sortedBy { it[0] }.flatten())
    }

    @Test fun extractsPages() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.EXTRACT, doc)
        field("Pages to extract", "2, 20")
        ui.onNodeWithTag("export").assertIsNotEnabled()
        field("Pages to extract", "2, 5-6")
        wait("3 pages")
        export()
        assertEquals(listOf(2, 5, 6), numbers(fresh(emptySet()).single()))
        done()
        val old = ids()
        openTool(Tool.EXTRACT, doc)
        field("Pages to extract", "9, 4")
        tap("Save as one PDF")
        export()
        assertEquals(listOf(4, 9), fresh(old).flatMap(::numbers).sorted())
    }

    @Test fun duplicatesInsertsAndReplacesPages() {
        assumeFalse("Needs a device", onHost)
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(link("mixed.pdf")))
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.DUPLICATE, doc)
        icon("Page 2")
        wait("13 pages")
        export(); tap("Create")
        assertEquals(listOf(1, 2, 2, 3), numbers(fresh(emptySet()).single()).take(4))
        done()
        val old = ids()
        openTool(Tool.ORGANIZE, doc)
        icon("Page 1")
        tap("From PDF")
        field("Pages", "2-3")
        tap("Insert 2 pages")
        wait("1 selected")
        icon("Back")
        wait("14 pages")
        icon("Page 5") // page 3 of the document
        tap("Replace")
        field("Pages", "1")
        tap("Insert 1 page")
        ui.waitUntil("the page to be replaced", 60_000) { ui.onAllNodes(hasText("Insert from", substring = true)).fetchSemanticsNodes().isEmpty() }
        export(); tap("Create")
        val f = fresh(old).single()
        val from = pages(File(parts.storage.share, "test/mixed.pdf"))
        val all = pages(f)
        assertEquals(14, all.size)
        assertEquals(listOf(from[1], from[2]), all.subList(1, 3))
        assertEquals(from[0], all[4])
        assertEquals(listOf(1, 2, 4), listOf(0, 3, 5).map { numbers(f)[it] })
    }

    @Test fun movesAPageWithTheFinger() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.REORDER, doc)
        ui.waitUntilAtLeastOneExists(hasContentDescription("Page 2"), 60_000)
        val a = ui.onNodeWithContentDescription("Page 1").fetchSemanticsNode().boundsInRoot
        val b = ui.onNodeWithContentDescription("Page 2").fetchSemanticsNode().boundsInRoot
        ui.onNodeWithTag("pages").performTouchInput {
            val o = ui.onNodeWithTag("pages").fetchSemanticsNode().boundsInRoot.topLeft
            down(a.center - o)
            advanceEventTime(1_000)
            move()
            repeat(20) { moveBy((b.center - a.center) / 20f, 40) }
            repeat(10) { moveBy(Offset(.5f, 0f), 50) }
            up()
        }
        ui.waitUntilAtLeastOneExists(hasContentDescription("Undo") and isEnabled(), 10_000)
        export(); tap("Create")
        assertEquals(listOf(2, 1, 3), numbers(fresh(emptySet()).single()).take(3))
    }

    private fun editor() = ui.onNodeWithTag("editor")
    private fun pen(name: String) {
        tap(if (ui.onAllNodes(hasText("All tools")).fetchSemanticsNodes().isNotEmpty()) "All tools" else lastPen)
        tap(name)
        lastPen = name
    }
    private var lastPen = ""
    private fun drag(x1: Float, y1: Float, x2: Float, y2: Float) = editor().performTouchInput { swipe(Offset(width * x1, height * y1), Offset(width * x2, height * y2), 400) }

    /** The editor gets smaller when a tool has settings, which moves the page. This follows it, so that touches are given in parts of the page. */
    private lateinit var paper: Viewport
    private fun openPaper(f: File) {
        ui.waitUntilAtLeastOneExists(hasTestTag("editor"), 90_000)
        paper = Viewport(listOf(PdfRenderSession.open(app, f).use { it.pageSizes[0] }), true)
        spot(0f, 0f)
    }
    private fun spot(x: Float, y: Float): Offset {
        ui.waitForIdle()
        paper.resize(editor().fetchSemanticsNode().size, ui.density, 0f, with(ui.density) { 64.dp.toPx() })
        return paper.rect(0).let { Offset(it.left + it.width * x, it.top + it.height * y) }
    }
    private fun draw(x1: Float, y1: Float, x2: Float, y2: Float) { val a = spot(x1, y1); val b = spot(x2, y2); editor().performTouchInput { swipe(a, b, 400) } }
    private fun touch(x: Float, y: Float) { val a = spot(x, y); editor().performTouchInput { click(a) } }

    @Test fun everyAnnotationToolWorksAndCanBeChangedLater() {
        assumeFalse("Needs a device", onHost)
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("photo.jpg")))
        val doc = seed("scan.pdf")
        launch()
        openTool(Tool.ANNOTATE, doc)
        openPaper(File(parts.storage.share, "test/scan.pdf"))
        pen("Highlight"); tap("OK") // this is a scan, which is said once
        draw(.2f, .25f, .6f, .28f)
        pen("Underline"); draw(.2f, .32f, .6f, .33f)
        pen("Strike"); draw(.2f, .36f, .6f, .37f)
        pen("Rectangle"); draw(.2f, .42f, .35f, .48f)
        pen("Circle"); draw(.4f, .42f, .55f, .48f)
        pen("Arrow"); draw(.6f, .42f, .75f, .48f)
        pen("Line"); draw(.2f, .52f, .5f, .54f)
        pen("Pen"); draw(.55f, .52f, .75f, .54f)
        pen("Note"); touch(.3f, .6f)
        field("Note", "Check this"); tap("Add")
        tap("Done")
        pen("Text"); touch(.5f, .6f)
        field("Text", "Added words"); tap("Add")
        tap("Bold")
        tap("Done")
        fun count(n: Int) = ui.waitUntilAtLeastOneExists(hasContentDescription("Page 1, $n annotations"), 30_000)
        count(10)
        pen("Pen"); draw(.2f, .7f, .4f, .7f)
        count(11)
        icon("Undo"); count(10)
        icon("Redo"); count(11)
        pen("Eraser"); draw(.3f, .66f, .3f, .74f)
        count(10)
        pen("Picture")
        count(11)
        tap("Duplicate"); count(12)
        tap("Delete"); count(11)
        export()
        wait("Can be changed later")
        tap("Save")
        val f = fresh(emptySet()).single()
        val m = marks(f).getValue(0)
        assertEquals(setOf(MarkupKind.HIGHLIGHT, MarkupKind.UNDERLINE, MarkupKind.STRIKE), m.filterIsInstance<MarkupElement>().map { it.kind }.toSet())
        assertEquals(ShapeKind.entries.toSet(), m.filterIsInstance<ShapeElement>().map { it.kind }.toSet())
        assertEquals(1, m.filterIsInstance<InkElement>().size)
        // What was drawn is exactly where the finger was.
        m.filterIsInstance<ShapeElement>().single { it.kind == ShapeKind.RECTANGLE }.let {
            val s = paper.sizes[0]
            assertEquals(.2f * s.width, it.start.x, 3f)
            assertEquals(.42f * s.height, it.start.y, 3f)
            assertEquals(.35f * s.width, it.end.x, 3f)
            assertEquals(.48f * s.height, it.end.y, 3f)
        }
        assertEquals("Check this", m.filterIsInstance<NoteElement>().single().text)
        m.filterIsInstance<TextElement>().single().let { assertEquals("Added words", it.text); assertTrue(it.bold) }
        assertTrue("pictures are a fixed part of the page", m.none { it is ImageElement })
        done()

        // Open the result again, move the rectangle, erase the line, and make everything fixed.
        val old = ids()
        val again = created().single()
        openTool(Tool.ANNOTATE, again)
        openPaper(File(again.path!!))
        count(10)
        lastPen = ""
        tap("Eraser"); lastPen = "Eraser"
        draw(.35f, .5f, .35f, .56f)
        count(9)
        tap("Move"); lastPen = "Move"
        touch(.2f, .45f)
        ui.waitUntilAtLeastOneExists(hasText("Duplicate"), 30_000)
        draw(.275f, .45f, .275f, .8f)
        export(); tap("Save")
        val g = fresh(old).single()
        val n = marks(g).getValue(0)
        assertEquals(9, n.size)
        val before = m.filterIsInstance<ShapeElement>().single { it.kind == ShapeKind.RECTANGLE }
        val after = n.filterIsInstance<ShapeElement>().single { it.kind == ShapeKind.RECTANGLE }
        assertTrue("moved down: ${before.start} ${after.start}", after.start.y > before.start.y + 100)
        assertEquals(m.filterIsInstance<TextElement>().single().text, n.filterIsInstance<TextElement>().single().text)
        done()

        val newest = created().single { it.id !in old }
        openTool(Tool.ANNOTATE, newest)
        count(9)
        export()
        tap("Can be changed later")
        tap("Save")
        val flat = fresh(old + newest.id).single()
        assertTrue("only the note is left", marks(flat).values.flatten().all { it is NoteElement })
        assertTrue("added text can be found now", pages(flat)[0].contains("Added words"))
    }

    @Test fun signsAndKeepsTheSignature() {
        assumeFalse("Needs a device", onHost)
        parts.storage.signatures.listFiles()?.forEach { it.delete() }
        val doc = seed("one.pdf")
        launch()
        openTool(Tool.SIGN, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("signature"), 90_000)
        ui.onNodeWithTag("signature").performTouchInput { swipe(Offset(width * .1f, height * .7f), Offset(width * .9f, height * .3f), 400) }
        tap("Keep for next time")
        tap("Insert")
        ui.waitUntilAtLeastOneExists(hasContentDescription("Page 1, 1 annotations"), 60_000)
        assertEquals(1, parts.storage.signatures.listFiles()!!.size)
        // Move it to a free place.
        drag(.5f, .5f, .5f, .75f)
        export(); tap("Save")
        val f = fresh(emptySet()).single()
        fun blue(b: Bitmap) = b.count { Color.blue(it) > Color.red(it) + 60 }
        assertTrue("the signature is on the page", blue(shot(f)) > blue(shot(File(parts.storage.share, "test/one.pdf"))) + 100)
        assertTrue("and can't be taken off", marks(f).isEmpty())
        done()
        openTool(Tool.SIGN, doc)
        wait("Saved signatures")
        icon("Delete saved signature")
        ui.waitUntilDoesNotExist(hasText("Saved signatures"), 30_000)
        assertEquals(0, parts.storage.signatures.listFiles()!!.size)
    }

    @Test fun stampsAPicture() {
        assumeFalse("Needs a device", onHost)
        val red = File(parts.storage.share, "test/red.png").apply { parentFile!!.mkdirs() }
        red.outputStream().use { o -> Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }.compress(Bitmap.CompressFormat.PNG, 100, o) }
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(FileProvider.getUriForFile(app, app.packageName + ".files", red)))
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.WATERMARK, doc)
        tap("Picture")
        wait("Choose another picture")
        tab("Style"); slide("Opacity", 1f)
        tab("Position"); tap("Place behind the page content")
        export()
        val f = fresh(emptySet()).single()
        for (p in listOf(0, 11)) assertTrue("page ${p + 1}", shot(f, p).count { Color.red(it) > 200 && Color.green(it) < 60 } > 2_000)
        assertEquals((1..12).toList(), numbers(f))
    }

    @Test fun laysOutAnOwnGrid() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.LAYOUT, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("tab_Grid"), 60_000)
        runCatching { ui.onAllNodes(hasText("Custom") and hasClickAction()).onFirst().show().performClick() }
        // From any start to 3 rows and 2 columns.
        fun set(what: String, value: Int) {
            repeat(8) { val m = hasContentDescription("Fewer $what") and isEnabled(); if (ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()) ui.onAllNodes(m).onFirst().show().performClick() }
            repeat(value - 1) { ui.onAllNodes(hasContentDescription("More $what")).onFirst().show().performClick() }
        }
        set("rows", 3); set("columns", 2)
        wait("2 sheets")
        tab("Order"); tap("Right to left")
        tab("Border"); if (ui.onAllNodes(hasText("Thickness")).fetchSemanticsNodes().isEmpty()) tap("Border around each page")
        slide("Thickness", 4f)
        if (!onHost) { tab("Text"); field("Header", "Own sheet") }
        export()
        val f = fresh(emptySet()).single()
        PdfRenderSession.open(app, f).use { v ->
            assertEquals(2, v.pageCount)
            val t = v.text(0)
            val (one, two) = listOf(1, 2).map { Regex("PAGE $it(?!\\d)").find(t.text)!!.range.first }
            if (onHost) assertTrue("right to left", two < one) // positions of letters are only known on a device
            else assertTrue("right to left", t.rect(one)!!.left > t.rect(two)!!.left && kotlin.math.abs(t.rect(one)!!.top - t.rect(two)!!.top) < 3)
            if (!onHost) assertTrue(t.text.contains("Own sheet"))
        }
    }

    @Test fun showsAndClearsProperties() {
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.PROPERTIES, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("properties"), 60_000)
        val i = inspect(File(parts.storage.share, "test/twelve.pdf"))
        fun fact(text: String) { ui.onNodeWithTag("properties").performScrollToNode(hasText(text, substring = true)); wait(text) }
        fact("Number"); fact("12")
        fact(i.version)
        for (v in listOf(i.metadata.title, i.metadata.author, i.metadata.producer).filter { it.isNotBlank() }) fact(v)
        ui.onNodeWithTag("properties").performScrollToNode(hasText("Edit details"))
        tap("Edit details")
        field("Title", "New title")
        field("Keywords", "one, two")
        export()
        val m = inspect(fresh(emptySet()).single()).metadata
        assertEquals("New title" to "one, two", m.title to m.keywords)
        assertEquals("the rest stays", i.metadata.author, m.author)
    }

    @Test fun sortsFiltersAndFindsFiles() {
        val a = seed("twelve.pdf"); val b = seed("one.pdf"); val c = seed("mixed.pdf")
        launch()
        tap("Files")
        ui.waitUntilAtLeastOneExists(hasTestTag("tab_x") or hasText("All files"), 60_000)
        tap("All files")
        // As it is seen: line by line. Names of different length move the buttons of one line by a pixel.
        fun order(): List<String> = ui.onAllNodes(hasContentDescription("Actions for", substring = true)).fetchSemanticsNodes()
            .map { it to it.boundsInRoot }.sortedWith { (_, x), (_, y) -> if (kotlin.math.abs(x.top - y.top) > 20) x.top.compareTo(y.top) else x.left.compareTo(y.left) }.map { it.first }
            .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].single().removePrefix("Actions for ") }
        fun sort(by: String, expected: List<DocumentEntity>) {
            icon("Sort"); tap(by)
            ui.waitUntil(by, 30_000) { order() == expected.map { it.name } }
        }
        ui.waitUntil("all files", 30_000) { order().size == 3 }
        sort("Name", listOf(c, b, a))
        val bySize = listOf(a, b, c).sortedByDescending { bytes(it.name).size }
        sort("Largest first", bySize)
        sort("Smallest first", bySize.reversed())
        sort("Oldest first", listOf(a, b, c))
        sort("Newest first", listOf(c, b, a))
        val toGrid = hasContentDescription("Show as grid"); val toList = hasContentDescription("Show as list")
        ui.waitUntilAtLeastOneExists(toGrid or toList, 30_000)
        val grid = ui.onAllNodes(toList).fetchSemanticsNodes().isNotEmpty()
        for (m in if (grid) listOf(toList, toGrid) else listOf(toGrid, toList)) {
            ui.waitUntilAtLeastOneExists(m, 30_000)
            ui.onNode(m).performClick()
            ui.waitUntilDoesNotExist(m, 30_000)
            ui.waitUntil("other view", 30_000) { order().size == 3 }
        }
        icon("Actions for ${b.name}"); line("Add to favorites")
        ui.waitUntil("the star", 30_000) { ui.waitForIdle(); runBlocking { parts.documents.get(b.id) }!!.favourite }
        tap("Favorites")
        ui.waitUntil("only the favorite: ${order()}", 30_000) { order() == listOf(b.name) }
        tap("Created"); wait("Nothing created yet")
        tap("Imported"); ui.waitUntil("imported", 30_000) { order().size == 3 }
        tap("Pictures"); wait("Nothing found")
        tap("PDF"); ui.waitUntil("PDF", 30_000) { order().size == 3 }
        tap("All types")
        if (!onHost) {
            icon("Search files")
            ui.waitUntilAtLeastOneExists(hasSetTextAction(), 30_000)
            ui.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("TWEL")
            ui.waitUntil("found", 30_000) { order() == listOf(a.name) }
        }
    }

    @Test fun emptiesTheTrash() {
        val a = seed("one.pdf"); val b = seed("mixed.pdf")
        runBlocking { parts.documents.moveToTrash(a.id) }
        launch()
        tap("Files"); tap("Trash")
        tap("Empty trash"); wait("Empty trash?"); tap("Delete all")
        wait("Trash is empty")
        assertEquals(listOf(b.id), runBlocking { parts.documents.all.first() }.map { it.id })
    }

    private fun batch(op: String, settings: () -> Unit = {}): List<File> {
        val old = ids()
        openTool(Tool.BATCH)
        ui.onAllNodes(hasText(op) and hasClickAction()).onFirst().show().performClick()
        settings()
        tap("Add")
        wait("2 jobs")
        export()
        ui.waitUntil("two results", 240_000) { ui.onAllNodesWithTag("done").fetchSemanticsNodes().isNotEmpty() }
        return fresh(old).also { done() }
    }

    @Test fun batchRunsEveryOperation() {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(link("one.pdf"), link("photos.pdf")))
        launch()
        val n = pages(File(parts.storage.share, "test/photos.pdf")).size
        assertEquals(2, batch("Grayscale").onEach { f -> assertEquals(0, shot(f).count { maxOf(Color.red(it), Color.green(it), Color.blue(it)) - minOf(Color.red(it), Color.green(it), Color.blue(it)) > 12 }) }.size)
        if (!onHost) assertEquals(2, batch("Watermark") { field("Watermark text", "BATCH") }.count { f -> pages(f).all { "BATCH" in it } })
        assertEquals(n + 1, batch("To pictures").onEach { assertTrue(BitmapFactory.decodeFile(it.path) != null) }.size)
        assertEquals(n + 1, batch("Extract pages") { tap("Every page") }.size)
        val small = batch("Compress") { tap("High") }
        assertTrue("$small", small.isNotEmpty() && small.minOf { it.length() } < bytes("photos.pdf").size)
    }

    @Test fun eachPictureBecomesItsOwnPdf() {
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("photo.jpg"), link("exif6.jpg")))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(link("photo.jpg"), link("exif6.jpg")))
        launch()
        openTool(Tool.BATCH)
        ui.onAllNodes(hasText("Pictures to PDF") and hasClickAction()).onFirst().show().performClick()
        tap("Add")
        wait("2 jobs")
        export()
        assertEquals(listOf(1, 1), fresh(emptySet()).map { pages(it).size })
    }

    @Test fun restrictionsAreWritten() {
        val doc = seed("one.pdf")
        launch()
        openTool(Tool.PROTECT, doc)
        field("Password", "first"); field("Repeat password", "first")
        for (t in listOf("Allow printing", "Allow copying text and pictures", "Allow changes")) tap(t)
        ui.onNodeWithTag("export").assertIsNotEnabled()
        field("Owner password", "first"); wait("Must differ")
        field("Owner password", "second")
        export()
        val f = fresh(emptySet()).single()
        val p = inspect(f, "first").declared
        assertEquals(listOf(false, false, false, true), listOf(p.print, p.copy, p.modify, p.annotate))
        assertTrue(inspect(f, "second").ownerAccess)
    }

    @Test fun compressesWithOwnValues() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("photos.pdf")
        launch()
        openTool(Tool.COMPRESS, doc)
        tap("Custom")
        slide("Picture resolution", 60f); slide("Picture quality", 30f)
        tab("Size")
        wait("≈ ", 120)
        export()
        val f = fresh(emptySet()).single()
        assertTrue("${f.length()}", f.length() < bytes("photos.pdf").size / 2)
        tap("Compare with original")
        val line = hasContentDescription("Comparison line")
        ui.waitUntilAtLeastOneExists(line, 60_000)
        fun state() = ui.onNode(line).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
        val before = state()
        ui.onNode(line).show().performTouchInput { swipe(Offset(width * .5f, height * .5f), Offset(width * .9f, height * .5f), 300) }
        assertTrue("the line must follow the finger: $before ${state()}", before != state())
    }

    @Test fun trimsWhiteMargins() {
        val doc = seed("one.pdf")
        launch()
        openTool(Tool.CROP, doc)
        tap("Trim white margins")
        wait("will be cropped")
        export()
        val size = PdfRenderSession.open(app, File(parts.storage.share, "test/one.pdf")).use { it.pageSizes[0] }
        val f = fresh(emptySet()).single()
        PdfRenderSession.open(app, f).use { v -> assertTrue("${v.pageSizes[0]}", v.pageSizes[0].width < size.width && v.pageSizes[0].height < size.height) }
        assertTrue("the content stays", pages(f)[0].contains("PAGE 1"))
    }

    @Test fun pagesBecomeOneZip() {
        val doc = seed("mixed.pdf")
        launch()
        openTool(Tool.TO_IMAGES, doc)
        tap("PNG")
        tap("Pack into one ZIP file")
        export()
        val f = fresh(emptySet()).single()
        assertEquals("zip", f.extension)
        ZipFile(f).use { z -> assertEquals(5, z.entries().toList().onEach { e -> assertTrue(e.name.endsWith(".png") && z.getInputStream(e).use(BitmapFactory::decodeStream) != null) }.size) }
    }

    @Test fun picturePagesFollowTheSettings() {
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("photo.jpg")))
        launch()
        openTool(Tool.IMAGES)
        tap("Choose photos")
        ui.waitUntilAtLeastOneExists(hasTestTag("tab_Paper"), 120_000)
        tab("Paper"); tap("A5"); tap("Landscape")
        tab("Layout"); slide("Margins", 72f)
        tab("Quality"); slide("Picture quality", 40f)
        export()
        PdfRenderSession.open(app, fresh(emptySet()).single()).use { v ->
            val s = v.pageSizes[0]
            assertTrue("$s", kotlin.math.abs(s.width - 595.3f) < 2 && kotlin.math.abs(s.height - 419.5f) < 2)
            val b = v.renderPage(0, 595)
            assertEquals("margin", Color.WHITE, b.getPixel(20, 210))
        }
    }

    @Test fun editsAPicture() {
        assumeFalse("Needs a device", onHost)
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("quad.png")))
        launch()
        openTool(Tool.IMAGES)
        tap("Choose photos")
        tap("Crop & edit")
        tap("Straighten")
        tap("Find the paper")
        tap("Colors"); tap("Grayscale")
        ui.onNodeWithTag("export").performClick()
        wait("1 page")
        export()
        val f = fresh(emptySet()).single()
        assertEquals(0, shot(f).count { maxOf(Color.red(it), Color.green(it), Color.blue(it)) - minOf(Color.red(it), Color.green(it), Color.blue(it)) > 12 })
    }

    @Test fun readsTextFromAPhoto() {
        assumeFalse("Needs a device", onHost)
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("scan_en.jpg")))
        launch()
        openTool(Tool.OCR)
        tap("Choose photos")
        export()
        val t = fresh(emptySet()).single().readText()
        assertTrue(t, t.contains("48213"))
    }

    @Test fun addsALanguageFile() {
        assumeFalse("Needs a device", onHost)
        File(app.filesDir, "ocr/tessdata/fra.traineddata").delete() // left over from a canceled run
        val file = File(parts.storage.share, "test/fra.traineddata").apply { parentFile!!.mkdirs() }
        val assets = app.assets
        val dir = listOf("tessdata", "ocr", "").first { d -> assets.list(d).orEmpty().any { it.endsWith("eng.traineddata") } }
        assets.open((if (dir.isEmpty()) "" else "$dir/") + "eng.traineddata").use { i -> file.outputStream().use { i.copyTo(it) } }
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(FileProvider.getUriForFile(app, app.packageName + ".files", file)))
        launch()
        tap("Settings")
        ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText("Text recognition languages"))
        ui.onAllNodes(hasText("Text recognition languages")).onLast().open()
        wait("Add a language")
        ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText("Choose file"))
        tap("Choose file")
        ui.waitUntilAtLeastOneExists(hasText("French (fra)"), 60_000)
        wait("Added by you")
        icon("Remove French (fra)")
        ui.waitUntilDoesNotExist(hasText("Added by you"), 30_000)
    }

    @Test fun readsWithAllViewerControls() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("inherited.pdf")
        launch()
        tap("Files"); tap("All files"); tap(doc.name)
        ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 120_000)
        val v = ui.onNodeWithTag("viewer")
        fun page(n: Int) = ui.waitUntilAtLeastOneExists(hasContentDescription("Page $n of", substring = true), 30_000)
        icon("More"); tap("Contents"); tap("Chapter 2"); page(2)
        icon("More"); tap("Go to page"); field("Page", "1"); tap("Go"); page(1)
        tap("Pages"); icon("Go to page 2"); page(2)
        tap("View"); tap("Read page by page")
        v.performTouchInput { swipeRight(durationMillis = 300) }; page(1)
        tap("View"); tap("Scroll vertically")
        for (f in listOf("Actual size", "Fit page", "Fit width")) { tap("View"); tap(f) }
        icon("More"); tap("Full screen")
        ui.waitUntilDoesNotExist(hasContentDescription("Share"), 30_000)
        v.performTouchInput { click(center) }
        ui.waitUntilAtLeastOneExists(hasContentDescription("Share"), 30_000)
        v.performTouchInput { doubleClick(center) }
        v.performTouchInput { pinch(center - Offset(40f, 0f), center - Offset(200f, 0f), center + Offset(40f, 0f), center + Offset(200f, 0f), 300) }
        ui.waitForIdle()
        intending(hasAction(Intent.ACTION_CHOOSER)).respondWith(android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_OK, null))
        icon("Share")
        ui.waitUntil("the share sheet", 30_000) { runCatching { intended(hasAction(Intent.ACTION_CHOOSER)) }.isSuccess }
    }

    @Test fun selectsAndCopiesText() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("one.pdf")
        val word = PdfRenderSession.open(app, File(parts.storage.share, "test/one.pdf")).use { v ->
            val t = v.text(0)
            val m = Regex("[A-Za-z]{4,}").find(t.text)!!
            Triple(m.value, t.lineRects(m.range).single(), v.pageSizes[0])
        }
        launch()
        tap("Files"); tap("All files"); tap(doc.name)
        ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 120_000)
        tap("View"); tap("Fit width")
        Thread.sleep(3_000)
        // The position on screen follows from the search mark, so look for the word with long presses down the page.
        val (text, r, size) = word
        var found = false
        for (y in 0..40) {
            ui.onNodeWithTag("viewer").performTouchInput { longClick(Offset(width * r.centerX / size.width, height * (.05f + y * .015f)), 700) }
            ui.waitForIdle()
            if (ui.onAllNodes(hasText("${text.length} characters")).fetchSemanticsNodes().isNotEmpty()) { found = true; break }
            if (ui.onAllNodes(hasContentDescription("End selection")).fetchSemanticsNodes().isNotEmpty()) icon("End selection")
        }
        assertTrue("no word of ${text.length} letters was selected", found)
        icon("Copy text")
        var copied: String? = null
        scenario!!.onActivity { copied = it.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString() }
        assertEquals(text, copied)
    }

    @Test fun receivesSharedFiles() {
        fun send(type: String, vararg uris: Uri) = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setClass(app, MainActivity::class.java).setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply {
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0]) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris.toList()))
        }
        launch(send("image/*", link("photo.jpg"), link("exif6.jpg")))
        wait("2 pages", 120)
        export()
        assertEquals(2, pages(fresh(emptySet()).single()).size)
        scenario!!.close()
        launch(send("application/pdf", link("twelve.pdf")))
        ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 120_000)
        wait("/ 12")
    }

    @Test fun opensWithAnotherApp() {
        intending(hasAction(Intent.ACTION_VIEW)).respondWith(android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_OK, null))
        val doc = seed("one.pdf")
        launch()
        tap("Files"); tap("All files")
        icon("Actions for ${doc.name}")
        ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText("Open with another app"))
        line("Open with another app")
        ui.waitUntil("another app", 30_000) { runCatching { intended(hasAction(Intent.ACTION_VIEW)) }.isSuccess }
    }

    /** What is left after Android ended the app in the middle of a job. */
    @Test fun workContinuesAfterTheAppWasEnded() {
        val doc = seed("twelve.pdf")
        runBlocking {
            val w = parts.documents.prepare(doc.id)
            val spec = com.pdfmaster.core.domain.JobSpec.Grayscale(w.source, "after")
            val batch = parts.queue.submit(Tool.GRAYSCALE.name, listOf(com.pdfmaster.docs.work.NewJob("after", spec)))
            val id = parts.jobs.batch(batch).single().id
            // Either the worker was faster, or the job is now marked as running without anybody working on it.
            parts.jobs.start(id)
            parts.queue.recover()
            val end = System.currentTimeMillis() + 120_000
            while (parts.jobs.get(id)!!.status != JobStatus.SUCCEEDED && System.currentTimeMillis() < end) Thread.sleep(200)
            assertEquals(JobStatus.SUCCEEDED, parts.jobs.get(id)!!.status)
        }
        assertEquals(12, pages(File(created().single().path!!)).size)
        assertFalse(parts.storage.jobs.walk().any { it.name.endsWith(".part") })
    }
}
