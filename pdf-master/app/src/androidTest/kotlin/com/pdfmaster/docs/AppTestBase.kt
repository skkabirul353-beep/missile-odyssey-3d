package com.pdfmaster.docs

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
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
import androidx.test.platform.app.InstrumentationRegistry
import com.pdfmaster.core.engine.PdfRenderSession
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.ui.Tool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.File

/**
 * Uses the real app like a person would: real screens, real database, real job queue and real documents. Only the
 * system's own file dialogs are answered by the test, because they belong to another app.
 */
@OptIn(ExperimentalTestApi::class)
abstract class AppTestBase {
    @get:Rule val ui = createEmptyComposeRule()
    protected val inst = InstrumentationRegistry.getInstrumentation()
    protected val app: Context = inst.targetContext.applicationContext
    protected val parts get() = app as PdfMasterApp
    private var worker: Thread? = null
    protected var scenario: ActivityScenario<MainActivity>? = null

    @Before fun start() {
        Intents.init()
        if (onHost) {
            // Every test gets a new data folder there, but FileProvider remembers the first one.
            FileProvider::class.java.declaredFields.filter { java.lang.reflect.Modifier.isStatic(it.modifiers) && Map::class.java.isAssignableFrom(it.type) }.forEach { it.isAccessible = true; (it.get(null) as MutableMap<*, *>).clear() }
            // Robolectric's buffers must be set up on this thread, before a background thread of the app needs them.
            android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888).copyPixelsToBuffer(java.nio.ByteBuffer.allocateDirect(4))
            worker = kotlin.concurrent.thread(isDaemon = true) { runCatching { while (true) { Thread.sleep(100); runBlocking { parts.queue.drain() } } } }
        }
        runBlocking {
            parts.documents.all.first().forEach { parts.documents.deleteForever(it.id) }
            parts.projects.projects.first().forEach { parts.projects.delete(it.id) }
        }
    }

    @After fun stop() {
        lastScreen = runCatching { texts() }.getOrElse { "unknown" }
        scenario?.close()
        worker?.interrupt()
        worker?.join(5_000)
        Intents.release()
    }

    // ---------------------------------------------------------------- helpers

    /** True when the tests run on a development machine, where the documents lie in a folder and WorkManager does not start work. */
    protected val onHost = android.os.Build.FINGERPRINT == "robolectric"
    protected fun bytes(asset: String): ByteArray = if (onHost) File(System.getProperty("documents")!!, asset).readBytes() else inst.context.assets.open(asset).use { it.readBytes() }

    /** A content link as another app would hand it over. */
    protected fun link(asset: String): Uri {
        val f = File(parts.storage.share, "test/$asset").apply { parentFile!!.mkdirs() }
        f.writeBytes(bytes(asset))
        return FileProvider.getUriForFile(app, app.packageName + ".files", f)
    }

    protected fun seed(asset: String): DocumentEntity = runBlocking { parts.documents.importPdf(link(asset)) }
    protected fun launch(intent: Intent = Intent(app, MainActivity::class.java)) { scenario = ActivityScenario.launch(intent) }
    protected fun wait(text: String, seconds: Int = 60) = ui.waitUntil("“$text” on screen", seconds * 1000L) { ui.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    protected fun texts() = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.joinToString(" | ") { it.text }

    /** Shows what was on screen when a test fails. */
    @get:Rule val report = object : TestWatcher() {
        override fun failed(e: Throwable, description: Description) { android.util.Log.e("AppTest", "${description.methodName} saw: ${runCatching { lastScreen }.getOrNull()}") }
    }
    protected var lastScreen = ""
    protected fun tap(text: String) { wait(text); ui.onAllNodes(hasText(text)).onLast().show().performClick() }
    /** Scrolls to a control where it is part of a scrolling area; dialogs and bars are not. */
    /** A row can lie below the floating navigation, where a finger would first push it up. */
    protected fun SemanticsNodeInteraction.open() = performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    protected fun SemanticsNodeInteraction.show() = apply { try { performScrollTo() } catch (_: AssertionError) { } }
    protected fun icon(name: String) { ui.waitUntilAtLeastOneExists(hasContentDescription(name), 60_000); ui.onAllNodes(hasContentDescription(name)).onFirst().performClick() }

    protected fun openTool(t: Tool) {
        ui.waitUntilAtLeastOneExists(hasText("Tools"), 120_000)
        ui.onAllNodes(hasText("Tools") and hasClickAction()).onFirst().performClick()
        ui.waitUntilAtLeastOneExists(hasTestTag("tools"), 60_000)
        // Some sections have the same name as the tool in them, so the match must be something to tap.
        val row = hasText(t.title) and hasClickAction()
        ui.onNodeWithTag("tools").performScrollToNode(row)
        ui.onAllNodes(row).onFirst().open()
    }

    /** Goes back as often as needed. Each step waits until the previous one has settled. */
    protected fun backToTools() {
        fun there() = ui.onAllNodesWithTag("tools").fetchSemanticsNodes().isNotEmpty()
        repeat(4) {
            ui.waitForIdle()
            if (there()) return
            val back = ui.onAllNodes(hasContentDescription("Back") or hasContentDescription("Close camera"))
            if (back.fetchSemanticsNodes().isNotEmpty()) back.onFirst().performClick()
            runCatching { ui.waitUntil(5_000) { there() } }
        }
        assertTrue("Back does not lead to the tools. On screen: ${texts()}", there())
    }

    protected fun openTool(t: Tool, doc: DocumentEntity) {
        openTool(t)
        wait("Recent documents")
        ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText(doc.name))
        tap(doc.name)
    }

    protected fun field(label: String, value: String) {
        val m = hasSetTextAction() and hasText(label)
        ui.waitUntilAtLeastOneExists(m, 60_000)
        ui.onAllNodes(m).onFirst().show().performTextReplacement(value)
    }

    protected fun export() {
        val m = hasTestTag("export") and isEnabled()
        ui.waitUntilAtLeastOneExists(m, 60_000)
        ui.onAllNodes(m).onFirst().performClick()
    }

    /** Waits for the result screen and returns the files that were really created. */
    protected fun result(seconds: Int = 240): List<File> {
        ui.waitUntil("the job to finish", seconds * 1000L) { ui.onAllNodesWithTag("done").fetchSemanticsNodes().isNotEmpty() }
        ui.waitUntil("the result to be shown", 30_000) {
            listOf("ready", "No new file needed", "Try again", "finished").any { ui.onAllNodes(hasText(it, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
        val shown = texts()
        assertTrue("The app reported: $shown", "ready" in shown || "finished" in shown)
        return runBlocking { parts.documents.all.first().filter { it.tool != null }.sortedBy { it.path }.map { File(it.path!!) } }.onEach { assertTrue("$it", it.length() > 0) }
    }

    protected fun pages(f: File): List<String> = PdfRenderSession.open(app, f).use { v -> List(v.pageCount) { v.plainText(it) } }

    protected fun picked(vararg uris: Uri) = ActivityResult(Activity.RESULT_OK, Intent().apply {
        data = uris.singleOrNull()
        clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    })
}
