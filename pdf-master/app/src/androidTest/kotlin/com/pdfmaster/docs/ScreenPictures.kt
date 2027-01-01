package com.pdfmaster.docs

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pdfmaster.docs.ui.Tool
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Draws the real screens into PNG files for a visual check. Runs only when asked for with "-e pictures NAME", because it
 * checks nothing by itself. Files: Android/data/com.pdfmaster.docs/files/screens.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ScreenPictures : AppTestBase() {
    private val set = InstrumentationRegistry.getArguments().getString("pictures")
    private val dir get() = File(app.getExternalFilesDir(null), "screens").apply { mkdirs() }

    private fun shoot(name: String) {
        ui.waitForIdle()
        Thread.sleep(2500) // page pictures arrive from background threads
        ui.waitForIdle()
        scenario!!.onActivity { a ->
            val v = a.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            File(dir, "${set}_$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun main() {
        assumeTrue(set != null)
        val doc = seed("photos.pdf")
        val book = seed("twelve.pdf")
        seed("mixed.pdf")
        launch()
        ui.waitUntilAtLeastOneExists(hasTestTag("home"), 120_000)
        shoot("home")
        tap("Settings")
        shoot("settings")
        tap("Files")
        shoot("files")
        openTool(Tool.NUP, book)
        shoot("nup")
        export()
        result()
        shoot("result")
        ui.onNodeWithTag("done").performClick()
        openTool(Tool.ORGANIZE, book)
        icon("Page 2")
        shoot("organize")
        icon("Back")
        icon("Back")
        icon("Back")
        openTool(Tool.ANNOTATE, doc)
        ui.waitUntil("the editor", 90_000) { ui.onAllNodesWithTag("editor").fetchSemanticsNodes().isNotEmpty() }
        shoot("editor")
    }

    @Test fun tools() {
        assumeTrue(set != null)
        val doc = seed("photos.pdf")
        val book = seed("twelve.pdf")
        launch()
        for ((t, d) in listOf(Tool.COMPRESS to doc, Tool.WATERMARK to doc, Tool.BOOKLET to book, Tool.PROTECT to book)) {
            openTool(t, d)
            ui.waitUntilAtLeastOneExists(hasTestTag("export"), 90_000)
            shoot(t.name.lowercase())
            icon("Back")
            if (ui.onAllNodesWithTag("tools").fetchSemanticsNodes().isEmpty()) icon("Back")
        }
        shoot("tools")
    }
}
