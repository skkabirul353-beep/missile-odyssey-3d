package com.pdfmaster.docs

import androidx.compose.ui.test.*
import com.pdfmaster.docs.ui.Category
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

    private val names = InstrumentationRegistry.getArguments().getString("tools").orEmpty().split(',').filter { it.isNotEmpty() }

    /** -e tools HOME,VIEWER,RESULT,CROP,NUP/Paper … : a screen, or a tool with one of its tabs. */
    @Test fun chosen() {
        assumeTrue(set != null)
        val doc = seed("photos.pdf")
        val book = seed("twelve.pdf")
        seed("mixed.pdf")
        runBlocking { for (t in listOf(Tool.MERGE, Tool.ANNOTATE, Tool.COMPRESS)) if (t.name !in parts.settings.favouriteTools.first()) parts.settings.toggleFavourite(t.name) }
        launch()
        ui.waitUntilAtLeastOneExists(hasTestTag("home"), 120_000)
        for (n in names) {
            val (id, tab) = n.split('/').let { it[0] to it.getOrNull(1) }
            val file = n.lowercase().replace('/', '_').replace(' ', '_')
            when (id) {
                "HOME" -> { tap("Home"); ui.waitUntilAtLeastOneExists(hasTestTag("home"), 60_000); tab?.let { ui.onNodeWithTag("home").performScrollToNode(hasTestTag("tool_$it")) }; shoot(file) }
                "FIND" -> { tap("Home"); ui.onNodeWithTag("toolsearch").performTextReplacement(tab ?: "sign"); shoot(file); ui.onNodeWithTag("toolsearch").performTextReplacement("") }
                "TOOLS", "FILES", "SETTINGS" -> { tap(id.lowercase().replaceFirstChar { it.uppercase() }); shoot(file) }
                "VIEWER" -> {
                    tap("Files")
                    tap(doc.name)
                    ui.waitUntilAtLeastOneExists(hasTestTag("viewer"), 90_000)
                    shoot(file)
                    if (tab != null) { tap(tab); shoot("${file}_open") } else icon("Back")
                }
                "RESULT" -> {
                    openTool(Tool.valueOf(tab ?: "COMPRESS"), doc)
                    export()
                    result()
                    shoot(file)
                    ui.onNodeWithTag("done").performClick()
                }
                else -> {
                    val t = Tool.valueOf(id)
                    if (t.takesPdf) openTool(t, if (t.category in setOf(Category.EDIT, Category.SECURE, Category.ENHANCE) || t == Tool.COMPRESS) doc else book) else openTool(t)
                    if (t.takesPdf && tab != "start") ui.waitUntil("$t", 90_000) { listOf("editor", "export", "properties").any { ui.onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty() } }
                    if (tab != null && tab != "start") { if (ui.onAllNodesWithTag("tab_$tab").fetchSemanticsNodes().isNotEmpty()) ui.onNodeWithTag("tab_$tab").performScrollTo().performClick() else tap(tab) }
                    shoot(file)
                    backToTools()
                }
            }
        }
    }
}
