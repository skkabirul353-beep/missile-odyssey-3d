package com.pdfmaster.docs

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
import com.pdfmaster.docs.ui.Tool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@OptIn(ExperimentalTestApi::class)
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

    @Test fun everyToolOpens() {
        val doc = seed("twelve.pdf")
        launch()
        for (t in Tool.entries) {
            openTool(t)
            if (t.takesPdf) {
                tap(doc.name)
                val edit = if (t == Tool.ANNOTATE) "editor" else "export"
                ui.waitUntil("${t.title} to open", 90_000) { ui.onAllNodesWithTag(edit).fetchSemanticsNodes().isNotEmpty() }
            } else wait(if (t == Tool.SCAN) "No pages" else t.title)
            backToTools()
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
        runBlocking { parts.documents.all.first().forEach { parts.documents.deleteForever(it.id) } }
        assertFalse("an empty folder stays behind", files[0].parentFile!!.exists())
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

    @Test fun drawsOnAPage() {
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
        assumeTrue("This device has no camera", app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        launch()
        openTool(Tool.SCAN)
        wait("No pages")
        icon("Take photo")
        wait("Done (1)", 400)
        tap("Done (1)")
        export()
        val f = result().single()
        assertEquals(1, pages(f).size)
        assertTrue("the page must hold a picture", f.length() > 5_000)
    }

    @Test fun aCanceledJobLeavesNothing() {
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
        val doc = seed("one.pdf")
        launch()
        tap("Files")
        icon("Actions for ${doc.name}")
        tap("Rename")
        field("File name", "Renamed report")
        tap("Rename")
        icon("Actions for Renamed report.pdf")
        tap("Move to trash")
        tap("Trash")
        icon("Actions for Renamed report.pdf")
        tap("Restore")
        wait("Trash is empty")
        assertEquals(null, runBlocking { parts.documents.get(doc.id) }!!.trashedAt)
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
}
