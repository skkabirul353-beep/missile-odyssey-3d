package com.pdfmaster.docs

import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.core.content.FileProvider
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.engine.PdfRenderSession
import com.pdfmaster.docs.data.ColorTheme
import com.pdfmaster.docs.data.Look
import com.pdfmaster.docs.data.ThemeMode
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.Tool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@OptIn(ExperimentalTestApi::class)
/**
 * Some tests are skipped on a development machine: Robolectric has no Android PdfDocument, no text recognition and no camera,
 * and its simulated windows never come to rest while a dialog with a text field is open. Those run on a device only.
 */
@RunWith(AndroidJUnit4::class)
class AppTest : AppTestBase() {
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

    @Test fun toolsForPagesOpen() = open(Tool.entries.filter { it.category in setOf(Category.CREATE, Category.EDIT) })
    @Test fun otherToolsOpen() = open(Tool.entries.filter { it.category !in setOf(Category.CREATE, Category.EDIT) })

    private fun open(tools: List<Tool>) {
        val doc = seed("twelve.pdf")
        launch()
        for (t in tools) {
            if (t == Tool.SCAN && onHost) continue // there is no camera
            openTool(t)
            if (t.takesPdf) {
                tap(doc.name)
                if (t == Tool.SIGN) tap("Cancel") // the signature pad opens at once
                val edit = when (t) { Tool.ANNOTATE, Tool.SIGN -> "editor"; Tool.PROPERTIES -> "properties"; Tool.FORM -> "nofields"; else -> "export" }
                ui.waitUntil("${t.title} to open", 90_000) { ui.onAllNodesWithTag(edit).fetchSemanticsNodes().isNotEmpty() }
            } else wait(if (t == Tool.SCAN) "No pages" else t.title)
            backToTools()
        }
    }

    @Test fun organizesPages() {
        assumeFalse("Needs a device", onHost)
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
        icon("Back") // ends the selection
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
        assumeFalse("Needs a device", onHost)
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
        field("Watermark text", "SAMPLE COPY")
        export()
        assertTrue(result().any { f -> f.name.contains("watermark") && pages(f).all { it.contains("SAMPLE COPY") } })
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.HEADER, doc)
        field("Header text", "Quarterly report")
        export()
        assertTrue(result().any { f -> f.name.contains("header") && pages(f).all { it.contains("Quarterly report") } })
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.BOOKLET, doc)
        export()
        assertTrue(result().any { f -> f.name.contains("booklet", true) && pages(f).size == 6 })
    }

    @Test fun compressesPictures() {
        assumeFalse("Needs a device", onHost)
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

    @Test fun cropsAPicture() {
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("scan_en.jpg")))
        launch()
        openTool(Tool.IMAGES)
        tap("Choose photos")
        ui.waitUntilAtLeastOneExists(hasTestTag("pictures"), 60_000)
        tap("Crop & edit")
        wait(" pixels")
        fun size() = Regex("(\\d+) × (\\d+) pixels").find(texts())!!.destructured.let { (w, h) -> w.toInt() to h.toInt() }
        val (w, h) = size()
        val area = hasContentDescription("Picture with movable crop corners")
        ui.waitUntil("the picture", 60_000) {
            // All movements arrive at once, as on a busy phone. None of them may get lost.
            ui.onNode(area).performTouchInput {
                val pad = width * .06f
                val k = minOf((width - 2 * pad) / w, (height - 2 * pad) / h)
                down(Offset((width - w * k) / 2, (height - h * k) / 2))
                repeat(20) { moveBy(Offset(w * k * .02f, h * k * .02f), 0) }
                up()
            }
            size().first < w
        }
        val (w2, h2) = size()
        assertTrue("$w x $h became $w2 x $h2", w2 in (w * .5f).toInt()..(w * .7f).toInt() && h2 in (h * .5f).toInt()..(h * .7f).toInt())
        tap("Done")
        export()
        assertEquals(1, pages(result().single()).size)
    }

    @Test fun readsEnglishFromAScan() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("scan.pdf")
        launch()
        openTool(Tool.TEXT, doc)
        export()
        val t = result(600).single().readText()
        assertTrue(t, t.contains("Invoice number 48213") && t.contains("Northfield"))
    }

    @Test fun makesAScanSearchable() {
        assumeFalse("Needs a device", onHost)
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
        runBlocking { parts.documents.all.first().forEach { parts.documents.deleteForever(it.id) } }
        assertFalse("an empty folder stays behind", files[0].parentFile!!.exists())
    }

    @Test fun protectsAndUnlocks() {
        assumeFalse("Needs a device", onHost)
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
        wait("Wrong password")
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
        assumeFalse("Needs a device", onHost)
        val target = File(parts.storage.share, "test/saved.pdf").apply { parentFile!!.mkdirs(); delete(); createNewFile() }
        val uri = FileProvider.getUriForFile(app, app.packageName + ".files", target)
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))
        intending(hasAction(Intent.ACTION_CHOOSER)).respondWith(ActivityResult(Activity.RESULT_OK, null))
        val doc = seed("one.pdf")
        val original = bytes("one.pdf")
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
        assumeFalse("Needs a device", onHost)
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
        assumeFalse("Needs a device", onHost)
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(link("one.pdf"), link("twelve.pdf")))
        launch()
        openTool(Tool.BATCH)
        tap("Page numbers")
        tap("Add")
        wait("2 jobs")
        export()
        assertEquals(listOf(1, 12), result().map { pages(it).size }.sorted())
    }

    @Test fun drawsOnAPage() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("one.pdf")
        launch()
        openTool(Tool.ANNOTATE, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("editor"), 90_000)
        tap("Pen")
        ui.onNodeWithTag("editor").performTouchInput { swipe(Offset(width * .35f, height * .5f), Offset(width * .65f, height * .55f), 400) }
        export()
        tap("Save")
        val f = result().single()
        /** Columns with ink in the middle of the first page. */
        fun ink(file: File) = PdfRenderSession.open(app, file).use { v ->
            val b = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
            v.render(0, b, 0, 0, b.width, b.height)
            (0 until b.width).count { x -> (160 until 240).any { y -> b.getPixel(x, y) != Color.WHITE } }
        }
        val before = ink(File(parts.storage.share, "test/one.pdf"))
        assertTrue("the line must be part of the page: $before, ${ink(f)}", ink(f) > before + 30)
    }

    @Test fun laysOutIdCards() {
        intending(hasAction(MediaStore.ACTION_PICK_IMAGES)).respondWith(picked(link("scan_en.jpg")))
        launch()
        openTool(Tool.CARDS)
        tap("Choose photos")
        export()
        val f = result().single()
        PdfRenderSession.open(app, f).use { v ->
            assertEquals(1, v.pageCount)
            assertEquals(Region.current.paper.widthPt, v.pageSizes[0].width, 1f)
        }
    }

    /**
     * Uses the device's camera. On an emulator that is a simulated picture, so the paper detection is not checked here.
     * One photo only: a software emulator drops camera messages under load, and a second photo then never arrives.
     */
    @Test fun scansWithTheCamera() {
        assumeFalse("Needs a device", onHost)
        assumeTrue("This device has no camera", app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        launch()
        openTool(Tool.SCAN)
        wait("No pages")
        // When the camera doesn't answer, the app says so after 30 seconds and starts it again. A person would then try again.
        fun seen(text: String) = ui.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        for (attempt in 1..5) {
            icon("Take photo")
            ui.waitUntil("a photo or a message", 200_000) { seen("Done (1)") || seen("The photo wasn’t taken") }
            if (seen("Done (1)")) break
            android.util.Log.w("AppTest", "The simulated camera did not answer, attempt $attempt")
            tap("OK")
        }
        tap("Done (1)")
        export()
        val f = result().single()
        assertEquals(1, pages(f).size)
        assertTrue("the page must hold a picture", f.length() > 5_000)
    }

    @Test fun aCanceledJobLeavesNothing() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("scan.pdf")
        val before = parts.storage.library.list().orEmpty().toList()
        launch()
        openTool(Tool.SEARCHABLE, doc)
        export()
        tap("Cancel")
        wait("Canceled")
        Thread.sleep(5_000)
        val all = runBlocking { parts.documents.all.first() }
        assertEquals("only the imported file may exist", listOf(doc.id), all.map { it.id })
        assertEquals(before, parts.storage.library.list().orEmpty().toList())
    }

    @Test fun managesFiles() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("one.pdf")
        launch()
        tap("Files")
        icon("Actions for ${doc.name}")
        tap("Rename")
        field("File name", "Renamed report")
        tap("Rename")
        icon("Actions for Renamed report.pdf")
        tap("Move to trash")
        wait("Move to trash?")
        tap("Move to trash")
        ui.waitUntilDoesNotExist(hasContentDescription("Actions for Renamed report.pdf"), 30_000)
        tap("Trash")
        icon("Actions for Renamed report.pdf")
        tap("Restore")
        wait("Trash is empty")
        assertEquals(null, runBlocking { parts.documents.get(doc.id) }!!.trashedAt)
    }

    @Test fun homeFindsToolsAndKeepsFavorites() {
        launch()
        ui.waitUntilAtLeastOneExists(hasTestTag("home"), 120_000)
        // Every tool can be reached from here without another screen.
        for (t in Tool.entries) ui.onNodeWithTag("home").performScrollToNode(hasTestTag("tool_${t.name}"))
        ui.onNodeWithTag("home").performScrollToIndex(0)
        ui.onNodeWithTag("toolsearch").performTextReplacement("combine")
        wait(Tool.MERGE.title)
        ui.onNodeWithTag("toolsearch").performTextReplacement("qqqq")
        wait("No tool found")
        ui.onNodeWithTag("toolsearch").performTextReplacement("")
        ui.onAllNodes(hasText("Tools") and hasClickAction()).onFirst().performClick()
        ui.waitUntilAtLeastOneExists(hasTestTag("tools"), 60_000)
        val star = hasContentDescription("Add ${Tool.BOOKLET.title} to favorites")
        val starred = hasContentDescription("Remove ${Tool.BOOKLET.title} from favorites")
        ui.onNodeWithTag("tools").performScrollToNode(star or starred)
        if (ui.onAllNodes(star).fetchSemanticsNodes().isNotEmpty()) ui.onNode(star).open()
        ui.waitUntilAtLeastOneExists(starred, 30_000)
        scenario!!.close()
        launch()
        wait("Favorites")
        ui.onAllNodes(hasText("Tools") and hasClickAction()).onFirst().performClick()
        ui.waitUntilAtLeastOneExists(hasTestTag("tools"), 60_000)
        ui.onNodeWithTag("tools").performScrollToNode(starred)
        ui.onAllNodes(starred).onFirst().open()
    }

    @Test fun singlePurposePageTools() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("twelve.pdf")
        launch()
        openTool(Tool.ROTATE, doc)
        icon("Page 2")
        export(); tap("Create")
        PdfRenderSession.open(app, result().last()).use { v -> assertTrue(v.pageSizes[1].run { width > height } && v.pageSizes[0].run { width < height }) }
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.DELETE, doc)
        icon("Page 1")
        icon("Page 3")
        wait("Delete 2 pages")
        export(); tap("Create")
        assertTrue(newest().let { pages(it).size == 10 })
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.ADD_BLANK, doc)
        tap("At the start")
        icon("Page 2")
        wait("14 pages")
        export(); tap("Create")
        assertTrue(pages(newest()).let { it.size == 14 && it[0].isBlank() && it[1].isNotBlank() && it[2].isBlank() })
    }

    private fun newest(): File { result(); return runBlocking { parts.documents.all.first().filter { it.tool != null }.maxBy { it.createdAt } }.let { File(it.path!!) } }

    @Test fun cropsGraysAndCreatesBlankPages() {
        val doc = seed("photos.pdf")
        launch()
        openTool(Tool.CROP, doc)
        ui.waitUntilAtLeastOneExists(hasTestTag("crop"), 60_000)
        val d = ui.onNodeWithTag("crop")
        // All movements arrive at once, as on a busy phone. None of them may get lost.
        d.performTouchInput {
            down(Offset(20.dp.toPx(), 16.dp.toPx()))
            repeat(20) { moveBy(Offset(width * .02f, height * .02f), 0) }
            up()
        }
        wait("will be cropped")
        export()
        val sizes = PdfRenderSession.open(app, File(parts.storage.share, "test/photos.pdf")).use { it.pageSizes }
        PdfRenderSession.open(app, newest()).use { v -> v.pageSizes.forEachIndexed { i, s -> assertTrue("$s", s.width < sizes[i].width * .8f && s.height < sizes[i].height * .9f) } }
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.GRAYSCALE, doc)
        export()
        PdfRenderSession.open(app, newest()).use { v ->
            val b = Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
            v.render(0, b, 0, 0, b.width, b.height)
            for (x in 0 until 120 step 3) for (y in 0 until 160 step 3) b.getPixel(x, y).let { c -> assertTrue(maxOf(Color.red(c), Color.green(c), Color.blue(c)) - minOf(Color.red(c), Color.green(c), Color.blue(c)) < 8) }
        }
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.BLANK)
        icon("More pages")
        wait("2 pages")
        export()
        assertEquals(2, pages(newest()).size)
    }

    @Test fun repairsADamagedFile() {
        val bytes = bytes("twelve.pdf")
        // The end of the file with its index is gone, as after an interrupted copy.
        val cut = String(bytes, Charsets.ISO_8859_1).lastIndexOf("startxref")
        val bad = File(parts.storage.share, "test/damaged.pdf").apply { parentFile!!.mkdirs(); writeBytes(bytes.copyOf(cut)) }
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(picked(FileProvider.getUriForFile(app, app.packageName + ".files", bad)))
        launch()
        openTool(Tool.REPAIR)
        tap("Choose a PDF")
        wait("Damaged or missing")
        export()
        assertEquals(12, pages(result().single()).size)
    }

    @Test fun longDocumentsStayUsable() {
        assumeFalse("Needs a device", onHost)
        val doc = seed("thousand.pdf")
        launch()
        openTool(Tool.NUP, doc)
        tap("16")
        wait("63 sheets")
        backToTools()
        openTool(Tool.ORGANIZE, doc)
        wait("1000 pages")
        ui.onNodeWithTag("pages").performScrollToIndex(989)
        icon("Page 990")
        tap("Delete")
        wait("999 pages")
        backToTools()
        ui.onAllNodes(hasText("Files") and hasClickAction()).onFirst().performClick()
        tap(doc.name)
        ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 90_000)
        icon("More")
        tap("Go to page")
        field("Page", "900")
        tap("Go")
        ui.waitUntilAtLeastOneExists(hasContentDescription("Page 900 of 1000"), 60_000)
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

    @Test fun solidSurfacesAreRemembered() {
        fun switch(on: Boolean) = hasText("Reduce transparency") and if (on) isOn() else isOff()
        fun settings() { launch(); tap("Settings"); wait("Reduce transparency") }
        settings()
        ui.waitUntilAtLeastOneExists(switch(false), 30_000)
        ui.onNode(switch(false)).performClick()
        ui.waitUntilAtLeastOneExists(switch(true), 30_000)
        scenario!!.close()
        settings()
        ui.waitUntilAtLeastOneExists(switch(true), 30_000)
        // The app stays usable without glass, and the switch leads back.
        tap("Tools")
        ui.waitUntilAtLeastOneExists(hasTestTag("tools"), 60_000)
        tap("Settings")
        ui.onNode(switch(true)).performClick()
        ui.waitUntilAtLeastOneExists(switch(false), 30_000)
    }

    private fun look() = runBlocking { parts.settings.look.first() }
    private fun saved(check: () -> Boolean) = ui.waitUntil(30_000) { ui.waitForIdle(); check() }
    private fun studio() { launch(); tap("Settings"); ui.waitUntilAtLeastOneExists(hasText("Theme Studio"), 60_000); ui.onNode(hasText("Theme Studio") and hasClickAction()).open(); ui.waitUntilAtLeastOneExists(hasTestTag("themes"), 60_000) }
    private fun choose(t: ColorTheme) = ui.onNodeWithTag("theme_${t.name}").open()
    private fun preview(what: String) = ui.waitUntilAtLeastOneExists(hasContentDescription(what), 30_000)

    /** A theme is shown first, changes the app only with Apply, and is there again after a restart. */
    @Test fun everyThemeIsPreviewedAppliedAndRemembered() {
        runBlocking { parts.settings.setLook(Look(ThemeMode.LIGHT)) }
        studio()
        for (t in ColorTheme.entries.filter { it != look().theme }) {
            val before = look()
            choose(t)
            preview("Preview of ${t.title}, light")
            assertEquals("A preview must not change the app", before, look())
            ui.onNodeWithTag("export").performClick()
            saved { look().theme == t }
            ui.waitUntilAtLeastOneExists(hasText("${t.title} is in use"), 30_000)
            ui.waitUntilAtLeastOneExists(hasTestTag("export") and isNotEnabled(), 30_000)
        }
        // Light and dark belong to every theme and don't change which one is chosen.
        choose(ColorTheme.OCEAN)
        ui.onNode(hasText("Dark") and hasClickAction()).open()
        preview("Preview of Ocean Blue, dark")
        ui.onNodeWithTag("export").performClick()
        saved { look().let { it.theme == ColorTheme.OCEAN && it.mode == ThemeMode.DARK } }
        scenario!!.close()
        studio()
        ui.waitUntilAtLeastOneExists(hasText("Ocean Blue is in use"), 30_000)
        preview("Preview of Ocean Blue, dark")
        // A look that was only tried out is gone after leaving.
        choose(ColorTheme.SUNSET)
        preview("Preview of Sunset Rose, dark")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.waitUntilAtLeastOneExists(hasText("Ocean Blue", substring = true), 30_000)
        assertEquals(ColorTheme.OCEAN, look().theme)
        // The quick choice in the settings keeps the color theme.
        ui.onNode(hasText("Light") and hasClickAction()).open()
        saved { look().let { it.theme == ColorTheme.OCEAN && it.mode == ThemeMode.LIGHT } }
        runBlocking { parts.settings.setLook(Look()) }
    }

    @Test fun customThemeIsMixedAndRemembered() {
        runBlocking { parts.settings.setLook(Look(ThemeMode.LIGHT)) }
        studio()
        choose(ColorTheme.CUSTOM)
        ui.waitUntilAtLeastOneExists(hasText("Your colors"), 30_000)
        for (d in listOf("Main color: Teal", "Background: Green", "Glass tint: Sky")) ui.onNodeWithContentDescription(d).open()
        ui.onNode(hasText("Lagoon") and hasClickAction()).open()
        ui.onNodeWithContentDescription("Second color: mix your own").open()
        ui.waitUntilAtLeastOneExists(hasText("Use color"), 30_000)
        ui.onNode(hasContentDescription("Hue")).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(20f) }
        ui.onNode(hasText("Use color") and hasClickAction()).performClick()
        ui.waitUntilDoesNotExist(hasText("Use color"), 30_000)
        ui.onNode(hasContentDescription("Glass transparency")).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(1f) }
        assertEquals("Nothing is saved before Apply", ColorTheme.CLASSIC, look().theme)
        ui.onNodeWithTag("export").performClick()
        saved { look().theme == ColorTheme.CUSTOM }
        val saved = look().custom
        val standard = com.pdfmaster.docs.data.CustomColors()
        for ((a, b) in listOf(saved.primary to standard.primary, saved.secondary to standard.secondary, saved.background to standard.background, saved.tint to standard.tint, saved.glowA to standard.glowA)) assertNotEquals(b, a)
        assertEquals(1f, saved.clear, 0.01f)
        scenario!!.close()
        studio()
        ui.waitUntilAtLeastOneExists(hasText("Custom is in use"), 30_000)
        assertEquals(saved, look().custom)
        // “Start over” leads back to the standard colors, again only in the preview.
        ui.onNode(hasText("Start over") and hasClickAction()).open()
        ui.waitUntilAtLeastOneExists(hasTestTag("export") and isEnabled(), 30_000)
        assertEquals(saved, look().custom)
        runBlocking { parts.settings.setLook(Look()) }
    }

    @Test fun mergeOffersRecentDocuments() {
        val a = seed("one.pdf")
        launch()
        openTool(Tool.MERGE)
        wait("Add from recent documents")
        tap(a.name)
        wait("1 file")
        wait("Add at least one more file")
        assertEquals("A document in the list is no longer offered", 0, ui.onAllNodes(hasText("Add from recent documents")).fetchSemanticsNodes().size)
    }
}
