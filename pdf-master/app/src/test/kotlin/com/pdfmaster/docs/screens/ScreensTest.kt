package com.pdfmaster.docs.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pdfmaster.docs.MainActivity
import com.pdfmaster.docs.PdfMasterApp
import com.pdfmaster.docs.data.ColorTheme
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.Look
import com.pdfmaster.docs.data.ThemeMode
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.Tool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * Opens the real screens in several sizes without a device. Every screen is checked for controls that are too small to
 * tap or have no name for a screen reader. With -Pset=NAME -Ponly=HOME,CROP/Margins the screens are saved as pictures.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app: PdfMasterApp get() = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null
    private val problems = LinkedHashSet<String>()
    private var set = ""

    @After fun stop() { scenario?.close() }

    @Test fun smallPhone() = check("w320dp-h568dp-xhdpi", Tool.entries.map { it.name } + listOf("HOME", "TOOLS", "FILES", "SETTINGS", "STUDIO/Custom", "VIEWER", "RESULT/NUP", "RESULT/SPLIT"))
    @Test fun phoneWithLargeText() = check("w411dp-h891dp-xhdpi", listOf("HOME", "TOOLS", "FILES", "SETTINGS", "STUDIO/Custom", "VIEWER", "RESULT/NUP", "MERGE", "SPLIT", "COMPRESS", "NUP", "ANNOTATE", "ORGANIZE", "WATERMARK", "IMAGES"), 1.5f)
    @Test fun tablet() = check("w1280dp-h800dp-mdpi", Tool.entries.map { it.name } + listOf("HOME", "TOOLS", "FILES", "SETTINGS", "STUDIO/Custom", "VIEWER", "RESULT/NUP", "RESULT/SPLIT"))
    @Test fun foldableInTheDark() = check("w673dp-h841dp-night-mdpi", listOf("HOME", "TOOLS", "FILES", "SETTINGS", "STUDIO/Custom", "VIEWER", "RESULT/NUP", "NUP", "ANNOTATE", "ORGANIZE", "CROP", "SPLIT"))

    /** The running app changes to every theme, in light and dark, and its main screens keep working. */
    @Test fun everyTheme() = check("w411dp-h891dp-xhdpi", ColorTheme.entries.flatMap { t -> listOf("LIGHT", "DARK").flatMap { m -> listOf("LOOK/${t.name}-$m", "HOME", "VIEWER", "ANNOTATE", "COMPRESS", "FILES", "SETTINGS") } })

    /** Pictures for looking at the design. */
    @Test fun pictures() {
        set = System.getProperty("set").orEmpty()
        assumeTrue(set.isNotEmpty())
        val q = when {
            set.startsWith("tablet") -> "w1280dp-h800dp-mdpi"
            set.startsWith("fold") -> "w673dp-h841dp-mdpi"
            set.startsWith("small") -> "w320dp-h568dp-xhdpi"
            set.startsWith("land") -> "w891dp-h411dp-mdpi"
            else -> "w411dp-h891dp-hdpi"
        }
        check(if ("dark" in set) q.replace(Regex("(dp)-(\\w+dpi)"), "$1-night-$2") else q, System.getProperty("only").orEmpty().split(','), if ("large" in set) 1.5f else 1f)
    }

    private fun check(size: String, screens: List<String>, font: Float = 1f) {
        // Robolectric's native buffers must be set up on this thread, before a background thread of the app needs them.
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(java.nio.ByteBuffer.allocateDirect(4))
        RuntimeEnvironment.setQualifiers(size)
        RuntimeEnvironment.setFontScale(font)
        val docs = listOf("photos.pdf" to "Summer catalogue.pdf", "twelve.pdf" to "Project handbook.pdf", "mixed.pdf" to "Meeting notes.pdf", "forms.pdf" to "Membership form.pdf").map { (a, n) ->
            val f = File(app.cacheDir, "seed/$n").apply { parentFile!!.mkdirs() }
            // Pictures can show nicer documents of the same names from a folder of their own.
            (System.getenv("PICTURE_DOCUMENTS")?.takeIf { set.isNotEmpty() }?.let { File(it, n) } ?: File(System.getProperty("documents")!!, a)).copyTo(f, true)
            runBlocking { app.documents.importPdf(Uri.fromFile(f)) }
        }
        runBlocking { for (t in listOf(Tool.MERGE, Tool.ANNOTATE, Tool.COMPRESS)) if (t.name !in app.settings.favouriteTools.first()) app.settings.toggleFavourite(t.name); app.settings.setSolidSurfaces("solid" in set) }
        // A theme is chosen by its name in the name of the set.
        runBlocking { app.settings.setLook(Look(theme = ColorTheme.entries.firstOrNull { it.name.lowercase() in set } ?: ColorTheme.CLASSIC)) }
        launch()
        for (s in screens) try { visit(s, docs) } catch (e: Throwable) {
            problems += "$s: does not open, ${e.message?.lines()?.take(3)?.joinToString(" ")}"
            launch()
        }
        assertEquals("Screens with problems", "", problems.joinToString("\n"))
    }

    private fun launch() {
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        ui.waitUntilAtLeastOneExists(hasTestTag("home"), 60_000)
    }

    private fun visit(name: String, docs: List<DocumentEntity>) {
        if (ui.onAllNodesWithTag("home").fetchSemanticsNodes().isEmpty() && ui.onAllNodes(hasText("Settings")).fetchSemanticsNodes().isEmpty()) launch()
        val (id, tab) = name.split('/').let { it[0] to it.getOrNull(1) }
        when (id) {
            // LOOK/OCEAN-DARK changes the running app to that theme for the screens that follow.
            "LOOK" -> {
                val (theme, mode) = tab!!.split('-')
                runBlocking { app.settings.setLook(Look(ThemeMode.valueOf(mode), ColorTheme.valueOf(theme))) }
                shown = "_" + tab.lowercase()
                ui.waitForIdle()
            }
            "HOME" -> { nav("Home"); tab?.let { ui.onNodeWithTag("home").performScrollToNode(hasTestTag("tool_$it")) }; look(name) }
            "FIND" -> { nav("Home"); ui.onNodeWithTag("home").performScrollToIndex(0); ui.onNodeWithTag("toolsearch").performTextReplacement(tab ?: "sign"); look(name); ui.onNodeWithTag("toolsearch").performTextReplacement("") }
            "TOOLS", "FILES", "SETTINGS" -> { nav(id.lowercase().replaceFirstChar { it.uppercase() }); tab?.let { tap(it) }; look(name) }
            "STUDIO" -> { nav("Settings"); tap("Theme Studio"); wait(hasTestTag("themes")); tab?.split("+")?.forEach { tap(it) }; look(name); if (ui.onAllNodes(hasText("Cancel")).fetchSemanticsNodes().isNotEmpty()) tap("Cancel"); back() }
            "VIEWER" -> {
                nav("Files")
                ui.onNodeWithTag("files").performScrollToNode(hasText(docs[0].name))
                tap(docs[0].name)
                wait(hasTestTag("viewer"))
                tab?.let { tap(it) }
                look(name)
                if (tab == null) back()
            }
            // Runs a tool for real and shows its finished result.
            "RESULT" -> {
                val t = Tool.valueOf(tab ?: "COMPRESS")
                nav("Tools")
                ui.onNodeWithTag("tools").performScrollToNode(hasText(t.title) and hasClickAction())
                ui.onAllNodes(hasText(t.title) and hasClickAction()).onFirst().open()
                if (t.takesPdf) tap(docs[0].name)
                wait(hasTestTag("export") and isEnabled())
                ui.onNodeWithTag("export").performClick()
                // WorkManager does this on a phone.
                val worker = kotlin.concurrent.thread(isDaemon = true) { runCatching { while (true) { Thread.sleep(50); runBlocking { app.queue.drain() } } } }
                wait(hasText("Share") and hasClickAction())
                worker.interrupt()
                worker.join(5_000)
                look(name)
                back()
                repeat(2) { if (ui.onAllNodesWithTag("tools").fetchSemanticsNodes().isEmpty()) back() }
            }
            else -> {
                val t = Tool.valueOf(id)
                nav("Tools")
                val row = hasText(t.title) and hasClickAction()
                ui.onNodeWithTag("tools").performScrollToNode(row)
                ui.onAllNodes(row).onFirst().open()
                if (t.takesPdf && tab != "start") {
                    tap((if (t == Tool.FORM) docs[3] else if (t.category in setOf(Category.EDIT, Category.SECURE, Category.ENHANCE) || t == Tool.COMPRESS) docs[0] else docs[1]).name)
                    if (t == Tool.SIGN && set.isEmpty()) tap("Cancel")
                    wait(hasTestTag("editor") or hasTestTag("export") or hasTestTag("properties") or hasTestTag("nofields"))
                }
                if (tab != null && tab != "start") { if (ui.onAllNodesWithTag("tab_$tab").fetchSemanticsNodes().isNotEmpty()) ui.onNodeWithTag("tab_$tab").apply { runCatching { performScrollTo() } }.performClick() else tap(tab) }
                look(name)
                repeat(3) { if (ui.onAllNodesWithTag("tools").fetchSemanticsNodes().isEmpty()) back() }
            }
        }
    }

    /** A row can lie below the floating navigation, where a finger would first push it up. */
    private fun SemanticsNodeInteraction.open() = performSemanticsAction(SemanticsActions.OnClick)
    private fun wait(m: SemanticsMatcher) = ui.waitUntilAtLeastOneExists(m, 30_000)
    private fun tap(text: String) { val m = (hasText(text) or hasContentDescription(text)) and hasClickAction()
        // Lists fill a moment after the screen opens, and what is further down exists only after scrolling.
        runCatching { ui.waitUntil(5_000) {
            if (ui.onAllNodes(m).fetchSemanticsNodes().isEmpty()) ui.onAllNodes(hasScrollToNodeAction()).let { l -> if (l.fetchSemanticsNodes().size == 1) runCatching { l.onFirst().performScrollToNode(m) } }
            ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
        } }
        wait(m)
        ui.onAllNodes(m).onLast().apply { runCatching { performScrollTo() } }.let { if (text in NAV) it.performClick() else it.open() } }
    private val NAV = setOf("Home", "Tools", "Files", "Settings")
    private fun nav(tab: String) = tap(tab)
    private fun back() { ui.waitForIdle(); ui.onAllNodes(hasContentDescription("Back") or hasContentDescription("Close camera")).onFirst().performClick(); ui.waitForIdle() }

    private fun look(name: String) {
        // Page pictures come from background threads.
        repeat(if (set.isEmpty()) 2 else 12) { ui.waitForIdle(); Thread.sleep(150); ui.mainClock.advanceTimeBy(200) }
        for (root in ui.onAllNodes(isRoot()).fetchSemanticsNodes()) inspect(name, root)
        if (set.isEmpty()) return
        scenario!!.onActivity { a ->
            val v = a.window.decorView
            if ("gpu" in set) return@onActivity save(name, throughRenderer(v))
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            v.draw(c)
            // Dialogs and sheets are windows of their own.
            for (r in android.view.inspector.WindowInspector.getGlobalWindowViews()) if (r !== v && r.isAttachedToWindow) {
                c.drawColor(0x66000000)
                c.save()
                if (r.width < v.width || r.height < v.height) c.translate((v.width - r.width) / 2f, (v.height - r.height) / 2f)
                r.draw(c)
                c.restore()
            }
            save(name, b)
        }
    }

    private var shown = ""
    private fun save(name: String, b: Bitmap) {
        File(System.getProperty("screens")!!).apply { mkdirs() }.resolve("$set${shown}_${name.lowercase().replace('/', '_').replace(' ', '_')}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Draws the way a phone does, with Android's own renderer, so that live blur is part of the picture. */
    private fun throughRenderer(v: android.view.View): Bitmap {
        val node = android.graphics.RenderNode("screen").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(node.beginRecording(v.width, v.height)); node.endRecording()
        val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 1)
        val renderer = android.graphics.HardwareRenderer().apply { setSurface(reader.surface); setContentRoot(node) }
        try {
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            return reader.acquireNextImage().use { image ->
                val p = image.planes[0]
                Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(p.buffer) }
            }
        } finally { renderer.destroy(); reader.close() }
    }

    private fun inspect(screen: String, n: SemanticsNode) {
        val c = n.config
        if (c.getOrNull(SemanticsActions.OnClick) != null && !c.contains(SemanticsProperties.HideFromAccessibility)) {
            val label = (c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + listOfNotNull(c.getOrNull(SemanticsProperties.EditableText)?.text)).joinToString(" ")
            val d = n.layoutInfo.density.density
            val t = n.touchBoundsInRoot
            val whole = n.boundsInRoot.let { b -> b.width >= n.size.width - 1 && b.height >= n.size.height - 1 } // partly scrolled out of sight otherwise
            if (label.isBlank()) problems += "$screen: no name at ${n.boundsInRoot}"
            else if (whole && (t.width / d < 47.5f || t.height / d < 47.5f)) problems += "$screen: “${label.take(40)}” is ${(t.width / d).toInt()} x ${(t.height / d).toInt()} dp"
        }
        n.children.forEach { inspect(screen, it) }
    }
}
