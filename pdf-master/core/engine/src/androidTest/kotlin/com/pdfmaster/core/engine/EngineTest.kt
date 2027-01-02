package com.pdfmaster.core.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pdfmaster.core.domain.*
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

/** Runs the real engines on a device. Every output is reopened; sources must stay byte-identical. */
@RunWith(AndroidJUnit4::class)
class EngineTest {
    @get:Rule val name = TestName()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context = inst.targetContext
    private lateinit var root: File
    private lateinit var out: File
    private val languages = OcrLanguages(context)
    private val engine = EngineProcessor(context, languages)
    private val originals = HashMap<File, ByteArray>()

    @Before fun setUp() {
        root = File(context.cacheDir, "t_${name.methodName}").apply { deleteRecursively(); mkdirs() }
        // Pulled by the host for a second opinion from other PDF tools.
        out = File(context.getExternalFilesDir("out"), name.methodName).apply { deleteRecursively(); mkdirs() }
    }

    @After fun sourcesUntouchedAndNoLeftovers() {
        for ((f, bytes) in originals) assertArrayEquals("${f.name} was modified", bytes, f.readBytes())
        val leftovers = out.walk().filter { it.name.endsWith(".part") }.toList() + File(root, "tmp").walk().filter { it.isFile }
        assertTrue("leftover temporary files $leftovers", leftovers.isEmpty())
        root.deleteRecursively()
    }

    private fun asset(n: String): File = File(root, n).also { f ->
        if (!f.exists()) {
            inst.context.assets.open(n).use { i -> f.outputStream().use { i.copyTo(it) } }
            originals[f] = f.readBytes()
        }
    }

    private fun src(n: String) = SourceFile(asset(n).path, n)
    private fun ctx(secrets: Secrets? = null, check: () -> Unit = {}) =
        JobContext(out, File(root, "tmp"), File(root, "cp"), secrets, check)

    private fun run(spec: JobSpec, secrets: Secrets? = null) = engine.run(spec, ctx(secrets))
    private fun one(spec: JobSpec, secrets: Secrets? = null) = File(run(spec, secrets).outputs.single().path)
    private fun <T> view(f: File, pw: String? = null, b: (PdfRenderSession) -> T): T = PdfRenderSession.open(context, f, pw).use(b)
    private fun texts(f: File) = view(f) { v -> List(v.pageCount) { v.plainText(it) } }
    private fun labels(f: File) = texts(f).map { t -> Regex("PAGE (\\d+)").findAll(t).map { it.groupValues[1].toInt() }.toList() }
    private fun expect(code: ErrorCode, b: () -> Unit) {
        try {
            b()
        } catch (e: PdfMasterException) {
            assertEquals(code, e.code)
            return
        }
        fail("Expected $code")
    }

    private fun near(c: Int, r: Int, g: Int, b: Int, tol: Int = 24) =
        abs(Color.red(c) - r) <= tol && abs(Color.green(c) - g) <= tol && abs(Color.blue(c) - b) <= tol

    private fun refs(vararg p: Int) = p.map { PageRef.Source(0, it) }

    // ------------------------------------------------------------------ viewer engine

    @Test fun opensAndRendersDocuments() {
        view(asset("one.pdf")) { assertEquals(1, it.pageCount) }
        view(asset("mixed.pdf")) { v ->
            assertEquals(5, v.pageCount)
            assertEquals(595.3f, v.pageSizes[0].width, 0.1f)
            assertEquals(841.9f, v.pageSizes[1].width, 0.1f)
            assertEquals(1200f, v.pageSizes[3].height, 0.1f)
            val b = v.renderPage(0, 595)
            assertTrue("marker colour", near(b.getPixel(20, 20), 217, 51, 51))
            assertEquals(Color.WHITE, b.getPixel(300, 20))
        }
        view(asset("badxref.pdf")) { assertEquals(12, it.pageCount) }
    }

    @Test fun rendersRegionsConsistently() = view(asset("one.pdf")) { v ->
        val full = v.renderPage(0, 1190)
        val part = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)
        v.render(0, part, -100, -700, full.width, full.height)
        var diff = 0
        for (y in 0 until 200 step 3) for (x in 0 until 300 step 3) if (part.getPixel(x, y) != full.getPixel(x + 100, y + 700)) diff++
        assertTrue("$diff pixels differ", diff < 40)
    }

    @Test fun textPositionsMatchThePage() {
        for (file in listOf("one.pdf", "rotated.pdf")) view(asset(file)) { v ->
            for (p in 0 until v.pageCount) {
                val t = v.text(p)
                val i = t.text.indexOf("PAGE")
                assertTrue(i >= 0)
                assertEquals("PAGE", t.text.substring(t.wordAt(i + 1).first, t.wordAt(i + 1).last + 1))
                val r = t.lineRects(i..i + 3).single()
                val s = v.pageSizes[p]
                assertTrue("rect $r outside page $s", r.left >= 0 && r.top >= 0 && r.right <= s.width && r.bottom <= s.height)
                // The rectangle has to contain the black glyphs when the page is drawn.
                val b = v.renderPage(p, s.width.toInt())
                var dark = 0
                for (y in r.top.toInt()..r.bottom.toInt().coerceAtMost(b.height - 1)) for (x in r.left.toInt()..r.right.toInt().coerceAtMost(b.width - 1)) {
                    if (Color.red(b.getPixel(x, y)) < 100) dark++
                }
                assertTrue("no glyphs under the text rectangle of $file page $p", dark > r.width * r.height * 0.15)
                assertEquals(i, t.indexAt(t.rect(i)!!.centerX, t.rect(i)!!.centerY, 5f))
            }
        }
    }

    @Test fun outlineIsRead() = view(asset("inherited.pdf")) { v ->
        assertEquals(listOf("Chapter 1" to 0, "Chapter 2" to 1), v.outline().take(2).map { it.title to it.page })
    }

    @Test fun damagedAndLockedFilesGiveClearErrors() {
        expect(ErrorCode.CORRUPTED) { view(asset("corrupt.pdf")) {} }
        expect(ErrorCode.CORRUPTED) { view(asset("notpdf.pdf")) {} }
        expect(ErrorCode.EMPTY_FILE) { view(asset("empty.pdf")) {} }
        expect(ErrorCode.SOURCE_MISSING) { view(File(root, "missing.pdf")) {} }
        expect(ErrorCode.PASSWORD_REQUIRED) { view(asset("locked.pdf")) {} }
        expect(ErrorCode.WRONG_PASSWORD) { view(asset("locked.pdf"), "nope") {} }
        view(asset("locked.pdf"), "open123") { assertEquals(12, it.pageCount) }
        for (f in listOf("corrupt.pdf", "notpdf.pdf")) expect(ErrorCode.CORRUPTED) { run(JobSpec.Assemble(listOf(src(f)), refs(0), "x")) }
        expect(ErrorCode.EMPTY_FILE) { run(JobSpec.Assemble(listOf(src("empty.pdf")), refs(0), "x")) }
        expect(ErrorCode.PASSWORD_REQUIRED) { run(JobSpec.Assemble(listOf(src("locked.pdf")), refs(0), "x")) }
        assertEquals("failed jobs must not leave files", 0, out.listFiles()!!.size)
    }

    // ------------------------------------------------------------------ page operations

    @Test fun reorderDuplicateRotateInsert() {
        val f = one(JobSpec.Assemble(listOf(src("twelve.pdf")), listOf(
            PageRef.Source(0, 2), PageRef.Source(0, 0, 90), PageRef.Blank(SizePt(300f, 400f)), PageRef.Source(0, 2), PageRef.Source(0, 2, 180),
        ), "Mix"))
        assertEquals(listOf(listOf(3), listOf(1), listOf(), listOf(3), listOf(3)), labels(f))
        view(f) { v ->
            assertEquals(841.9f, v.pageSizes[1].width, 0.1f)
            assertEquals(300f, v.pageSizes[2].width, 0.1f)
            val b = v.renderPage(1, 842)
            assertTrue("clockwise turn puts the marker top right", near(b.getPixel(b.width - 20, 20), 217, 51, 51))
            val c = v.renderPage(4, 595)
            assertTrue(near(c.getPixel(c.width - 20, c.height - 20), 51, 77, 204))
            assertTrue("first use keeps its rotation", near(v.renderPage(0, 595).getPixel(20, 20), 51, 77, 204))
        }
    }

    @Test fun reverseKeepsEverything() {
        val f = one(JobSpec.Assemble(listOf(src("twelve.pdf")), (11 downTo 0).map { PageRef.Source(0, it) }, "Reversed"))
        assertEquals((12 downTo 1).toList(), labels(f).flatten())
        assertTrue("no rasterisation", f.length() < asset("twelve.pdf").length() * 2)
    }

    @Test fun inheritedAttributesBookmarksAndMetadataSurvive() {
        val f = one(JobSpec.Assemble(listOf(src("inherited.pdf")), refs(4, 1), "Inherited"))
        view(f) { v ->
            assertEquals(500f, v.pageSizes[0].width, 0.1f)
            assertEquals(400f, v.pageSizes[0].height, 0.1f)
            assertEquals(listOf("Chapter 2" to 1, "Chapter 5" to 0), v.outline().map { it.title to it.page })
        }
        assertEquals("Quarterly Report", DocumentInspector(context).inspect(f, File(root, "tmp")).metadata.title)
        // Deleted pages must really be gone, not just hidden.
        val raw = String(f.readBytes(), Charsets.ISO_8859_1)
        assertFalse(raw.contains("Chapter 3"))
    }

    @Test fun deletedFormFieldsAreNotLeaked() {
        val f = one(JobSpec.Assemble(listOf(src("form.pdf")), refs(0), "FirstOnly"))
        val raw = String(f.readBytes(), Charsets.ISO_8859_1)
        assertTrue(raw.contains("VALUE1"))
        assertFalse("value of a removed page is still in the file", raw.contains("VALUE2"))
    }

    @Test fun mergeDifferentDocuments() {
        val f = one(JobSpec.Assemble(listOf(src("one.pdf"), src("mixed.pdf"), src("form.pdf"), src("unicode.pdf")), listOf(
            PageRef.Source(0, 0), PageRef.Source(1, 1), PageRef.Source(2, 0), PageRef.Source(1, 3), PageRef.Source(3, 0),
        ), "Merged"))
        val t = texts(f)
        assertEquals(5, t.size)
        assertTrue(t[2].contains("Form page 1"))
        assertTrue(t[4].contains("Crème brûlée") && t[4].contains("Ελληνικά") && t[4].contains("Русский") && t[4].contains("Tiếng Việt"))
        view(f) { v ->
            assertEquals(listOf(595.3f, 841.9f, 595.3f, 200f, 595.3f), v.pageSizes.map { it.width }.map { Math.round(it * 10) / 10f })
        }
    }

    @Test fun splitProducesIndependentFiles() {
        val groups = listOf(listOf(0, 1, 2), listOf(6), listOf(11, 10))
        val names = FileNames.splitNames("twelve", groups)
        val r = run(JobSpec.Split(src("twelve.pdf"), groups.mapIndexed { i, g -> NamedPages(names[i], g) }, "twelve"))
        assertEquals(names, r.outputs.map { it.name })
        assertEquals(groups.map { g -> g.map { it + 1 } }, r.outputs.map { labels(File(it.path)).flatten() })
        val form = run(JobSpec.Split(src("form.pdf"), listOf(NamedPages("a", listOf(0)), NamedPages("b", listOf(1))), "f"))
        val a = File(form.outputs[0].path)
        assertFalse(String(a.readBytes(), Charsets.ISO_8859_1).contains("VALUE2"))
        // The field's value stays visible after its widget became page content.
        view(a) { v ->
            val b = v.renderPage(0, 595)
            var dark = 0
            for (y in 155..190) for (x in 74..200) if (Color.red(b.getPixel(x, y)) < 110) dark++
            assertTrue("form value disappeared", dark > 100)
        }
    }

    // ------------------------------------------------------------------ N-up and booklet

    private fun nup(n: Int, o: Orientation = Orientation.PORTRAIT, file: String = "twelve.pdf", pages: List<Int> = (0..11).toList(), s: NupSettings = NupSettings()): File {
        val (r, c) = NupPlanner.presetGrid(n, o)
        return one(JobSpec.Nup(src(file), pages, s.copy(orientation = o, rows = r, columns = c), "nup_${n}_$o"))
    }

    @Test fun nupPresets() {
        for ((n, sheets) in mapOf(1 to 12, 2 to 6, 4 to 3, 6 to 2, 8 to 2, 9 to 2, 12 to 1, 16 to 1)) {
            val f = nup(n, if (n == 2 || n == 6) Orientation.LANDSCAPE else Orientation.PORTRAIT)
            assertEquals((1..12).chunked(n), labels(f).map { it.sorted() })
            view(f) { v ->
                assertEquals(sheets, v.pageCount)
                assertEquals(n == 2 || n == 6, v.pageSizes[0].isLandscape)
            }
        }
    }

    @Test fun nupPlacesPagesWhereThePlanSays() {
        val s = NupSettings(rows = 3, columns = 3, gapX = 12f, gapY = 6f)
        val f = one(JobSpec.Nup(src("twelve.pdf"), (0..11).toList(), s, "grid"))
        val plans = NupPlanner.plan((0..11).toList(), s) { SizePt(595.276f, 841.89f) }
        val colors = listOf(Triple(217, 51, 51), Triple(51, 153, 77), Triple(51, 77, 204), Triple(230, 153, 26))
        view(f) { v ->
            plans.forEachIndexed { i, plan ->
                val b = v.renderPage(i, 1191)
                val k = 1191 / plan.size.width
                for (p in plan.placements) {
                    val (r, g, bl) = colors[p.pageIndex % 4]
                    val marker = p.content.width * 20 / 595.276f
                    val c = b.getPixel(((p.content.left + marker) * k).toInt(), ((p.content.top + marker) * k).toInt())
                    assertTrue("sheet $i page ${p.pageIndex}: ${Integer.toHexString(c)}", near(c, r, g, bl))
                }
                // Cells after the last page stay blank.
                for (cell in plan.cells.drop(plan.placements.size)) assertEquals(Color.WHITE, b.getPixel((cell.centerX * k).toInt(), (cell.centerY * k).toInt()))
            }
        }
        assertTrue("vector output stays small", f.length() < 60_000)
    }

    @Test fun nupMixedAndRotatedPages() {
        val f = one(JobSpec.Nup(src("rotated.pdf"), (0..3).toList(), NupSettings(border = false), "rot"))
        val sizes = view(asset("rotated.pdf")) { it.pageSizes }
        val plan = NupPlanner.plan((0..3).toList(), NupSettings()) { sizes[it] }.single()
        view(f) { v ->
            val b = v.renderPage(0, 1191)
            val k = 1191 / plan.size.width
            view(asset("rotated.pdf")) { o ->
                for (p in plan.placements) {
                    val w = (p.content.width * k).toInt()
                    val ref = o.renderPage(p.pageIndex, w)
                    var bad = 0
                    for (y in 6 until ref.height - 6 step 7) for (x in 6 until w - 6 step 7) {
                        val c = b.getPixel((p.content.left * k).toInt() + x, (p.content.top * k).toInt() + y)
                        if (abs(Color.red(c) - Color.red(ref.getPixel(x, y))) > 120) bad++
                    }
                    assertTrue("page ${p.pageIndex} looks different ($bad)", bad < w * ref.height / 49 / 50)
                }
            }
        }
        val m = nup(4, file = "mixed.pdf", pages = (0..4).toList(), s = NupSettings(scaleMode = ScaleMode.FILL, autoRotate = true))
        assertEquals(listOf(4, 1), labels(m).map { it.size })
    }

    @Test fun nupHeaderFooterAndBackground() {
        val f = one(JobSpec.Nup(src("twelve.pdf"), (0..4).toList(), NupSettings(
            background = 0xFFFFF3C4.toInt(), text = SheetText("Handout", "Größe · Размер", true), order = ReadingOrder.REVERSE,
        ), "deco"))
        val t = texts(f)
        assertTrue(t[0].contains("Handout") && t[0].contains("1 / 2") && t[1].contains("2 / 2"))
        assertEquals(listOf(listOf(2, 3, 4, 5), listOf(1)), labels(f).map { it.sorted() })
        view(f) { assertTrue(near(it.renderPage(0, 300).getPixel(2, 2), 255, 243, 196, 4)) }
    }

    @Test fun flattenedAnnotationsSurviveNup() {
        val f = one(JobSpec.Nup(src("form.pdf"), listOf(0, 1), NupSettings(rows = 2, columns = 1), "forms"))
        view(f) { v ->
            val b = v.renderPage(0, 1191)
            val plan = NupPlanner.plan(listOf(0, 1), NupSettings(rows = 2, columns = 1)) { SizePt(595.276f, 841.89f) }.single()
            val p = plan.placements[0]
            val k = 1191 / plan.size.width
            val s = p.content.width / 595.276f
            var dark = 0
            for (y in 155..190) for (x in 74..200) if (Color.red(b.getPixel(((p.content.left + x * s) * k).toInt(), ((p.content.top + y * s) * k).toInt())) < 110) dark++
            assertTrue("field values missing on the sheet", dark > 60)
        }
    }

    @Test fun bookletOrder() {
        val f = one(JobSpec.Booklet(src("twelve.pdf"), (0..11).toList(), BookletSettings(), "book"))
        assertEquals(listOf(setOf(12, 1), setOf(2, 11), setOf(10, 3), setOf(4, 9), setOf(8, 5), setOf(6, 7)), labels(f).map { it.toSet() })
        view(f) { v ->
            val t = v.text(0)
            val one = t.rect(t.text.indexOf("PAGE 1\r").takeIf { it >= 0 } ?: Regex("PAGE 1(?!\\d)").find(t.text)!!.range.first)!!
            val twelve = t.rect(t.text.indexOf("PAGE 12"))!!
            assertTrue("cover belongs on the right half", one.left > v.pageSizes[0].width / 2 && twelve.left < v.pageSizes[0].width / 2)
        }
        val short = one(JobSpec.Booklet(src("twelve.pdf"), (0..4).toList(), BookletSettings(foldLine = true), "book5"))
        assertEquals(listOf(listOf(1), listOf(2), listOf(3), listOf(4, 5)), labels(short).map { it.sorted() })
    }

    // ------------------------------------------------------------------ images

    private fun img(n: String, e: ImageEdits = ImageEdits.NONE): ImageItem {
        val f = asset(n)
        val (w, h, _) = ImagePipeline.inspect(f)!!
        return ImageItem(n, f.path, n, w, h, f.length(), e)
    }

    private fun quadrants(b: Bitmap, l: Float, t: Float, r: Float, bt: Float) = listOf(.25f to .25f, .75f to .25f, .75f to .75f, .25f to .75f).map { (x, y) ->
        val c = b.getPixel((l + (r - l) * x).toInt(), (t + (bt - t) * y).toInt())
        when {
            near(c, 255, 0, 0, 40) -> 'R'
            near(c, 0, 255, 0, 40) -> 'G'
            near(c, 0, 0, 255, 40) -> 'B'
            near(c, 255, 255, 0, 40) -> 'Y'
            else -> '?'
        }
    }.joinToString("")

    @Test fun imagesBecomeUndistortedPages() {
        val s = ImagePdfSettings(margins = Margins.all(36f), background = 0xFF102A56.toInt())
        val f = one(JobSpec.ImagesToPdf(listOf(img("quad.png"), img("exif6.jpg")), s, "img"))
        view(f) { v ->
            assertEquals(2, v.pageCount)
            assertEquals(595.3f, v.pageSizes[0].width, 0.1f)
            val a = v.renderPage(0, 595)
            assertTrue(near(a.getPixel(5, 5), 16, 42, 86, 4))
            // 400×200 picture on A4 with 36 pt margins: 523 pt wide, 261 pt high, centred.
            assertEquals("RGYB", quadrants(a, 36f, 290f, 559f, 551f))
            // EXIF says "turn 90° clockwise": portrait picture with blue now top-left.
            val b = v.renderPage(1, 595)
            assertEquals("BRGY", quadrants(b, 105f, 36f, 490f, 806f))
        }
        assertFalse("location data must not be embedded", String(f.readBytes(), Charsets.ISO_8859_1).contains("SECRETLOCATION"))
    }

    @Test fun imageEditsAreApplied() {
        val cases = mapOf(
            ImageEdits(rotation = 90) to "BRGY", ImageEdits(rotation = 180) to "YBRG", ImageEdits(rotation = 270) to "GYBR",
            ImageEdits(crop = RectPt(0f, 0f, 0.5f, 0.5f)) to "RRRR",
            ImageEdits(quad = Quad.of(listOf(PointPt(.5f, 0f), PointPt(1f, 0f), PointPt(1f, .5f), PointPt(.5f, .5f)))) to "GGGG",
            ImageEdits(scale = 0.5f) to "RGYB",
        )
        val items = cases.keys.map { img("quad.png", it) }
        val f = one(JobSpec.ImagesToPdf(items, ImagePdfSettings(paper = null), "edits"))
        view(f) { v ->
            cases.values.forEachIndexed { i, expected ->
                val b = v.renderPage(i, 300)
                assertEquals(items[i].edits.toString(), expected, quadrants(b, 0f, 0f, b.width.toFloat(), b.height.toFloat()))
            }
            assertEquals("page shape follows the picture", 2f, v.pageSizes[2].height / v.pageSizes[2].width, 0.05f)
        }
        val bw = one(JobSpec.ImagesToPdf(listOf(img("scan_en.jpg", ImageEdits(filter = ImageFilter.BLACK_WHITE)), img("scan_en.jpg", ImageEdits(filter = ImageFilter.DOCUMENT)), img("scan_en.jpg", ImageEdits(filter = ImageFilter.GRAYSCALE, contrast = 1.3f))), ImagePdfSettings(), "filters"))
        view(bw) { v ->
            val b = v.renderPage(0, 800)
            var dark = 0
            for (y in 0 until b.height step 2) for (x in 0 until b.width step 2) if (Color.red(b.getPixel(x, y)) < 90) dark++
            val share = dark * 4.0 / (b.width * b.height)
            assertTrue("black share $share", share in 0.005..0.2)
            assertEquals(Color.WHITE, b.getPixel(10, 10))
        }
    }

    @Test fun originalJpegDataIsReused() {
        val i = img("photo.jpg")
        val raw = one(JobSpec.ImagesToPdf(listOf(i), ImagePdfSettings(), "raw"))
        assertTrue(abs(raw.length() - i.bytes) < 20_000)
        val small = one(JobSpec.ImagesToPdf(listOf(i), ImagePdfSettings(maxSide = 1000, quality = 60), "small"))
        assertTrue("${small.length()}", small.length() < i.bytes / 8)
    }

    @Test fun cardSheetHasTrueSize() {
        val s = CardSheetSettings(repeatToFill = true, marks = CardMarks.CROP_MARKS)
        val f = one(JobSpec.Cards(listOf(img("quad.png"), img("exif6.jpg")), s, "cards"))
        val plan = CardPlanner.plan(listOf(SizePt(400f, 200f), SizePt(200f, 400f)), s).single()
        view(f) { v ->
            val b = v.renderPage(0, 1191)
            val k = 1191 / plan.size.width
            val c = plan.cells[0]
            assertEquals("RGYB", quadrants(b, c.left * k, c.top * k, c.right * k, c.bottom * k))
            assertEquals(Color.WHITE, b.getPixel((c.right * k).toInt() + 4, (c.centerY * k).toInt()))
        }
    }

    @Test fun scannerFindsPaper() {
        val b = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(70, 60, 55)) }
        val c = android.graphics.Canvas(b)
        val p = android.graphics.Path().apply { moveTo(180f, 150f); lineTo(740f, 190f); lineTo(790f, 1050f); lineTo(130f, 1010f); close() }
        c.drawPath(p, android.graphics.Paint(1).apply { color = Color.rgb(235, 232, 225) })
        val t = android.graphics.Paint(1).apply { color = Color.DKGRAY; textSize = 30f }
        for (i in 0..14) c.drawText("Some printed line of text", 260f, 330f + i * 42, t)
        val f = File(root, "desk.jpg").apply { outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        val q = ImagePipeline.detectDocument(f)
        assertNotNull(q)
        val e = listOf(180f to 150f, 740f to 190f, 790f to 1050f, 130f to 1010f)
        q!!.points.forEachIndexed { i, pt -> assertTrue("$pt", abs(pt.x * 900 - e[i].first) < 22 && abs(pt.y * 1200 - e[i].second) < 22) }
    }

    // ------------------------------------------------------------------ annotations and stamps

    @Test fun annotationsLandWhereDrawn() {
        val sig = File(root, "sig.png").apply {
            outputStream().use { o -> Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }.compress(Bitmap.CompressFormat.PNG, 100, o) }
        }
        val elements = listOf(
            TextElement("t", "Hello Größe Ωμέγα हिन्दी", 300f, 60f, 250f, 20f, Color.BLACK, bold = true),
            InkElement("i", listOf(PointPt(50f, 300f), PointPt(150f, 300f)), Color.RED, 6f),
            ShapeElement("r", ShapeKind.RECTANGLE, PointPt(50f, 330f), PointPt(150f, 360f), Color.BLUE, 6f),
            ShapeElement("o", ShapeKind.ELLIPSE, PointPt(200f, 330f), PointPt(260f, 390f), Color.BLUE, 2f),
            ShapeElement("a", ShapeKind.ARROW, PointPt(300f, 330f), PointPt(360f, 390f), Color.BLUE, 2f),
            MarkupElement("h", MarkupKind.HIGHLIGHT, listOf(RectPt(50f, 200f, 150f, 220f)), 0x66FFEB00),
            ImageElement("s", sig.path, RectPt(200f, 200f, 300f, 250f), signature = true),
            NoteElement("n", 400f, 300f, "Please check"),
        )
        val spec = JobSpec.Annotate(src("rotated.pdf"), (0..3).associateWith { elements }, "annotated")
        val f = one(spec)
        view(f) { v ->
            for (p in 0..3) {
                val s = v.pageSizes[p]
                val b = v.renderPage(p, (s.width * 2).toInt())
                fun at(x: Float, y: Float) = b.getPixel((x * 2).toInt(), (y * 2).toInt())
                assertTrue("ink on page $p: ${Integer.toHexString(at(100f, 300f))}", near(at(100f, 300f), 255, 0, 0))
                assertTrue("rect on page $p", near(at(50f, 345f), 0, 0, 255))
                assertTrue("highlight on page $p", near(at(100f, 205f), 255, 247, 153, 12))
                assertTrue("signature on page $p", near(at(250f, 225f), 255, 0, 255))
                assertTrue("note on page $p", near(at(403f, 320f), 255, 197, 61, 30))
                val t = v.text(p)
                val i = t.text.indexOf("Hello")
                assertTrue("annotation text is searchable", i >= 0)
                assertTrue("${t.rect(i)}", abs(t.rect(i)!!.left - 300f) < 4 && t.rect(i)!!.top in 55f..85f)
                assertTrue("original text is kept", t.text.contains("PAGE ${p + 1}"))
            }
        }
        assertTrue(String(f.readBytes(), Charsets.ISO_8859_1).contains("Please check"))
    }

    private val marks = listOf(
        TextElement("t", "Hello Größe", 300f, 60f, 200f, 20f, Color.BLACK, bold = true, rotation = 90f),
        InkElement("i", listOf(PointPt(50f, 300f), PointPt(100f, 300f), PointPt(150f, 300f)), Color.RED, 6f),
        ShapeElement("r", ShapeKind.RECTANGLE, PointPt(50f, 330f), PointPt(150f, 360f), Color.BLUE, 6f),
        ShapeElement("o", ShapeKind.ELLIPSE, PointPt(200f, 330f), PointPt(260f, 390f), Color.BLUE, 2f),
        ShapeElement("a", ShapeKind.ARROW, PointPt(300f, 330f), PointPt(360f, 390f), Color.BLUE, 2f),
        ShapeElement("l", ShapeKind.LINE, PointPt(300f, 400f), PointPt(360f, 420f), Color.BLUE, 2f),
        MarkupElement("h", MarkupKind.HIGHLIGHT, listOf(RectPt(50f, 200f, 150f, 220f), RectPt(50f, 222f, 90f, 240f)), 0x66FFEB00),
        MarkupElement("u", MarkupKind.UNDERLINE, listOf(RectPt(50f, 250f, 150f, 270f)), Color.RED),
        NoteElement("n", 400f, 300f, "Please check"),
    )

    private fun lift(f: File): Pair<File, Map<Int, List<OverlayElement>>> {
        val copy = File(root, "lifted-${System.nanoTime()}.pdf")
        return copy to DocumentInspector(context).lift(f, copy, File(root, "lift"))
    }

    private fun around(a: RectPt, b: RectPt) = listOf(a.left - b.left, a.top - b.top, a.right - b.right, a.bottom - b.bottom).all { abs(it) < 0.6f }

    @Test fun savedAnnotationsCanBeOpenedAgain() {
        val f = one(JobSpec.Annotate(src("rotated.pdf"), (0..3).associateWith { marks }, "editable", editable = true))
        val flat = one(JobSpec.Annotate(src("rotated.pdf"), (0..3).associateWith { marks }, "flat"))
        fun shot(x: File, p: Int) = view(x) { v -> v.renderPage(p, v.pageSizes[p].width.toInt()) }
        fun differ(a: Bitmap, b: Bitmap): Int {
            fun all(x: Bitmap) = IntArray(x.width * x.height).also { x.getPixels(it, 0, x.width, 0, 0, x.width, x.height) }
            val (c, d) = all(a) to all(b)
            return c.indices.count { i -> c[i] != d[i] && abs(Color.red(c[i]) - Color.red(d[i])) + abs(Color.green(c[i]) - Color.green(d[i])) + abs(Color.blue(c[i]) - Color.blue(d[i])) > 150 }
        }
        val (bare, found) = lift(f)
        assertEquals(setOf(0, 1, 2, 3), found.keys)
        for (p in 0..3) {
            assertTrue("same look on page $p: ${differ(shot(f, p), shot(flat, p))}", differ(shot(f, p), shot(flat, p)) < 40)
            assertTrue("the copy shows none of them, page $p", differ(shot(bare, p), shot(src("rotated.pdf").path.let(::File), p)) == 0)
            val back = found.getValue(p)
            assertEquals(marks.map { it::class }, back.map { it::class })
            for ((a, b) in marks.zip(back)) {
                val h = OverlayRenderer::textHeight
                assertTrue("page $p: $a became $b", around(OverlayOps.bounds(a, h), OverlayOps.bounds(b, h)))
            }
            val text = back[0] as TextElement
            assertEquals(marks[0], text.copy(id = "t", x = 300f, y = 60f))
            assertEquals(0x66FFEB00, (back[6] as MarkupElement).color)
            assertEquals(2, (back[6] as MarkupElement).rects.size)
            assertEquals(listOf(ShapeKind.RECTANGLE, ShapeKind.ELLIPSE, ShapeKind.ARROW, ShapeKind.LINE), back.filterIsInstance<ShapeElement>().map { it.kind })
            assertEquals("Please check", (back[8] as NoteElement).text)
        }

        // Change some on page 1, remove all on page 2, leave the rest alone.
        val next = found.toMutableMap()
        next[0] = found.getValue(0).mapNotNull { when (it) {
            is InkElement -> OverlayOps.translate(it, 0f, 200f)
            is NoteElement -> it.copy(text = "Checked")
            is TextElement -> null
            else -> it
        } } + ShapeElement("new", ShapeKind.LINE, PointPt(10f, 600f), PointPt(60f, 600f), Color.GREEN, 4f)
        next.remove(1)
        val g = one(JobSpec.Annotate(SourceFile(f.path, "f"), next, "again", editable = true, lifted = true))
        val (_, again) = lift(g)
        assertEquals(setOf(0, 2, 3), again.keys)
        assertEquals("unchanged annotations keep every value", found.getValue(2), again.getValue(2))
        assertEquals(9, again.getValue(0).size)
        assertTrue(again.getValue(0).none { it is TextElement })
        assertEquals("Checked", again.getValue(0).filterIsInstance<NoteElement>().single().text)
        assertEquals(500f, again.getValue(0).filterIsInstance<InkElement>().single().points[0].y, 0.1f)
        view(g) { v ->
            val b = v.renderPage(0, (v.pageSizes[0].width * 2).toInt())
            assertTrue("moved line", near(b.getPixel(200, 1000), 255, 0, 0) && !near(b.getPixel(200, 600), 255, 0, 0))
        }

        // Made a fixed part of the page: nothing left to change, and it looks the same.
        val fixed = one(JobSpec.Annotate(SourceFile(f.path, "f"), found, "fixed", editable = false, lifted = true))
        val (_, rest) = lift(fixed)
        assertTrue(rest.values.flatten().all { it is NoteElement } && rest.size == 4)
        for (p in 0..3) assertTrue("fixed page $p: ${differ(shot(fixed, p), shot(f, p))}", differ(shot(fixed, p), shot(f, p)) < 40)
    }

    @Test fun grayscaleIncludesEditableMarks() {
        val f = one(JobSpec.Annotate(src("one.pdf"), mapOf(0 to marks), "marked", editable = true))
        val r = run(JobSpec.Grayscale(SourceFile(f.path, "m"), "graymarks"))
        assertTrue("nothing keeps its color: ${r.notes}", r.notes.isEmpty())
        val g = File(r.outputs.single().path)
        view(g) { v ->
            val b = v.renderPage(0, 600)
            val all = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
            assertEquals(0, all.count { maxOf(Color.red(it), Color.green(it), Color.blue(it)) - minOf(Color.red(it), Color.green(it), Color.blue(it)) > 6 })
        }
        assertEquals("they can still be changed", marks.size, lift(g).second.getValue(0).size)
    }

    @Test fun annotationsOfOtherAppsAreHandledWithCare() {
        val file = File(root, "foreign.pdf")
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { doc ->
            val page = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle(600f, 800f)).also { doc.addPage(it) }
            fun annotation(type: String, more: String): com.tom_roush.pdfbox.cos.COSDictionary {
                val p = com.tom_roush.pdfbox.pdfparser.PDFStreamParser("<< /Type /Annot /Subtype /$type $more >>".toByteArray())
                return p.parseNextToken() as com.tom_roush.pdfbox.cos.COSDictionary
            }
            val all = listOf(
                annotation("Highlight", "/Rect [100 600 200 620] /QuadPoints [100 620 200 620 100 600 200 600] /C [1 1 0] /Contents (A remark) /T (Reviewer)"),
                annotation("Square", "/Rect [100 500 200 550] /C [1 0 0] /IC [0 1 0] /BS << /W 2 >>"),
                annotation("Square", "/Rect [100 400 200 450] /C [1 0 0] /BS << /W 2 >>"),
                annotation("Ink", "/Rect [100 300 200 350] /C [1 0 0] /InkList [[100 300 200 350] [100 350 200 300]]"),
                annotation("Text", "/Rect [300 600 320 620] /Contents (Question) /T (Reviewer) /C [1 1 0]"),
                annotation("FreeText", "/Rect [300 400 400 420] /Contents (Theirs) /DA (/Helv 12 Tf 0 g)"),
                annotation("Link", "/Rect [300 300 400 320] /Border [0 0 0]"),
            )
            val answer = annotation("Text", "/Rect [300 600 320 620] /Contents (Answer)").apply { setItem("IRT", all[4]) }
            page.cosObject.setItem(com.tom_roush.pdfbox.cos.COSName.ANNOTS, com.tom_roush.pdfbox.cos.COSArray().apply { (all + answer).forEach { add(it) } })
            doc.save(file)
        }
        fun types(f: File) = com.tom_roush.pdfbox.pdmodel.PDDocument.load(f).use { d -> d.getPage(0).annotations.map { it.subtype + ":" + (it.contents ?: "") } }
        val before = types(file)
        val found = lift(file).second.getValue(0)
        assertEquals("only what can be described completely", listOf(MarkupElement::class, ShapeElement::class), found.map { it::class })
        assertTrue("text must show through", Color.alpha((found[0] as MarkupElement).color) < 128)

        val moved = one(JobSpec.Annotate(SourceFile(file.path, "x"), mapOf(0 to found.map { OverlayOps.translate(it, 20f, 0f) }), "moved", true, true))
        assertEquals("nothing may get lost", before, types(moved))
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(moved).use { d ->
            val h = d.getPage(0).annotations[0]
            assertEquals("Reviewer", h.cosObject.getString("T"))
            assertEquals(120f, h.rectangle.lowerLeftX, 0.01f)
            assertNotNull(h.normalAppearanceStream)
        }
        // Without the annotations in the list they are deleted, and only they.
        assertEquals(before.drop(1).filterIndexed { i, _ -> i != 1 }, types(one(JobSpec.Annotate(SourceFile(file.path, "x"), emptyMap(), "less", true, true))))
        // A mark with a remark stays an annotation, or the remark would be gone.
        val fixed = types(one(JobSpec.Annotate(SourceFile(file.path, "x"), mapOf(0 to found), "fixed", false, true)))
        assertEquals(before.filterIndexed { i, _ -> i != 2 }, fixed)
    }

    @Test fun watermarkNumbersHeaderFooter() {
        val f = one(JobSpec.Stamp(
            src("mixed.pdf"), listOf(0, 1, 3), WatermarkSettings("DRAFT", opacity = .5f, rotation = 0f),
            PageNumberSettings(start = 5, prefix = "- ", suffix = " -", anchor = Anchor.BOTTOM_RIGHT),
            HeaderFooterSettings("Report {page}/{total}", "{date}"), "2 Jan", "stamped",
        ))
        val t = texts(f)
        for ((i, n) in mapOf(0 to 5, 1 to 6, 3 to 7)) {
            assertTrue(t[i], (i == 3 || t[i].contains("DRAFT")) && t[i].contains("- $n -") && t[i].contains("Report ${i + 1}/5") && t[i].contains("2 Jan"))
        }
        assertFalse(t[2].contains("DRAFT") || t[4].contains("Report"))
        view(f) { v ->
            val r = v.text(1).let { it.lineRects(it.text.indexOf("DRAFT").let { i -> i..i + 4 }).single() }
            assertEquals("centred", 841.89f / 2, r.centerX, 6f)
        }
        val image = one(JobSpec.Stamp(src("twelve.pdf"), null, WatermarkSettings(imagePath = asset("quad.png").path, opacity = 1f, rotation = 0f, behindContent = true), outputName = "logo"))
        view(image) { v ->
            val b = v.renderPage(7, 595)
            assertEquals("RGYB", quadrants(b, 178.5f, 361.5f, 416.5f, 480.5f).let { q -> if (q.count { it == '?' } <= 1) "RGYB" else q })
            assertEquals(12, v.pageCount)
        }
        assertTrue("one shared watermark", image.length() < 60_000)
    }

    // ------------------------------------------------------------------ compression and conversion

    @Test fun compressionShrinksPicturesOnly() {
        val original = asset("photos.pdf").length()
        var last = original
        for ((n, s) in listOf("low" to CompressionSettings.LOW, "medium" to CompressionSettings.MEDIUM, "high" to CompressionSettings.HIGH)) {
            val spec = JobSpec.Compress(src("photos.pdf"), s, "c_$n")
            val r = run(spec)
            val f = File(r.outputs.single().path)
            assertTrue("$n ${f.length()} < $last", f.length() < last)
            last = f.length()
            assertEquals(original, r.originalBytes)
            assertTrue(texts(f)[0].contains("PAGE 1") && texts(f)[2].contains("Same picture"))
            view(f) { v ->
                assertEquals(595.3f, v.pageSizes[1].width, 0.1f)
                val a = v.renderPage(1, 595)
                val b = view(asset("photos.pdf")) { it.renderPage(1, 595) }
                var sum = 0L
                var c = 0
                for (y in 270..730 step 9) for (x in 60..400 step 9) {
                    sum += abs(Color.green(a.getPixel(x, y)) - Color.green(b.getPixel(x, y)))
                    c++
                }
                assertTrue("$n mean error ${sum / c}", sum / c < 12)
            }
            val estimate = engine.estimateCompressed(asset("photos.pdf"), s, ctx())
            assertTrue("estimate $estimate vs ${f.length()}", estimate in f.length() * 7 / 10..f.length() * 14 / 10)
        }
    }

    @Test fun compressionIsHonestWhenNothingCanBeSaved() {
        val first = one(JobSpec.Compress(src("photos.pdf"), CompressionSettings.HIGH, "first"))
        val again = run(JobSpec.Compress(SourceFile(first.path, "first.pdf"), CompressionSettings.HIGH, "again"))
        assertTrue(again.notes.toString(), again.outputs.isEmpty() && again.notes.single().contains("already well compressed"))
        assertEquals(1, out.listFiles()!!.size)
        // A PDF without pictures may still have an inefficient structure; then it must say what was done.
        val plain = run(JobSpec.Compress(src("one.pdf"), CompressionSettings.HIGH, "plain"))
        assertTrue(plain.notes.single().contains("no pictures"))
        for (o in plain.outputs) assertTrue(o.bytes < asset("one.pdf").length() && texts(File(o.path))[0].contains("quick brown fox"))
    }

    @Test fun pdfToImages() {
        val r = run(JobSpec.PdfToImages(src("mixed.pdf"), listOf(0, 2), ImageFormat.PNG, 144, 90, false, "pics"))
        assertEquals(listOf("pics_page_01.png", "pics_page_03.png"), r.outputs.map { it.name })
        val b = BitmapFactory.decodeFile(r.outputs[1].path)
        assertEquals(600, b.width)
        assertEquals(600, b.height)
        val z = one(JobSpec.PdfToImages(src("twelve.pdf"), null, ImageFormat.JPG, 72, 80, true, "all"))
        java.util.zip.ZipFile(z).use { zip ->
            assertEquals(12, zip.size())
            val e = zip.getEntry("all_page_12.jpg")
            assertEquals(595, BitmapFactory.decodeStream(zip.getInputStream(e)).width)
        }
        val huge = run(JobSpec.PdfToImages(src("mixed.pdf"), listOf(4), ImageFormat.JPEG, 1200, 60, false, "huge"))
        assertTrue("limits are reported", huge.notes.single().contains("dpi"))
    }

    // ------------------------------------------------------------------ security and metadata

    @Test fun protectAndUnlock() {
        val pw = Secrets("গোপন-Pass1", "owner!")
        val spec = JobSpec.Protect(src("twelve.pdf"), "id", PermissionSettings(print = false, copy = false, modify = false), "safe")
        val f = one(spec, pw)
        expect(ErrorCode.PASSWORD_REQUIRED) { view(f) {} }
        expect(ErrorCode.WRONG_PASSWORD) { view(f, "x") {} }
        view(f, pw.openPassword) { assertEquals(12, it.pageCount) }
        val ins = DocumentInspector(context)
        assertTrue(ins.mayBeEncrypted(f))
        assertFalse(ins.mayBeEncrypted(asset("twelve.pdf")))
        val info = ins.inspect(f, File(root, "i"), pw.openPassword)
        assertEquals("AES, 256-bit", info.encryption)
        assertFalse(info.ownerAccess || info.permissions.modify || info.permissions.extract || info.permissions.print)
        assertTrue(ins.inspect(f, File(root, "i"), pw.ownerPassword).ownerAccess)
        val plain = File(root, "plain.pdf")
        ins.decrypt(f, plain, File(root, "i"), pw.ownerPassword)
        val free = one(JobSpec.Unlock(SourceFile(plain.path, "p"), "free"))
        assertEquals((1..12).toList(), labels(free).flatten())
        assertFalse(ins.mayBeEncrypted(free))
        File(root, "i").deleteRecursively()
        expect(ErrorCode.SECRET_EXPIRED) { run(spec) }
        expect(ErrorCode.INVALID_SETTINGS) { run(spec, Secrets("same", "same")) }
    }

    private fun guarded(p: Protection) = JobContext(out, File(root, "tmp"), File(root, "cp"), protection = p)

    @Test fun copiesKeepTheProtection() {
        val p = Protection(Secrets("open me", "owner"), PermissionSettings(copy = false), "kept", "open me")
        val before = out.list().orEmpty().toSet()
        val parts = engine.run(JobSpec.Split(src("twelve.pdf"), listOf(NamedPages("a", listOf(0, 1)), NamedPages("b", listOf(2))), "s"), guarded(p))
        assertEquals(listOf("kept"), parts.notes)
        parts.outputs.zip(listOf(2, 1)).forEach { (o, n) ->
            val f = File(o.path)
            assertEquals(f.length(), o.bytes)
            expect(ErrorCode.PASSWORD_REQUIRED) { view(f) {} }
            view(f, "open me") { assertEquals(n, it.pageCount) }
            val info = DocumentInspector(context).inspect(f, File(root, "i"), "open me")
            assertTrue(!info.ownerAccess && !info.declared.copy && info.declared.print)
        }
        assertEquals("nothing else may appear", before + parts.outputs.map { it.name }, out.list().orEmpty().toSet())
        // Without a password to open, only the restrictions are kept.
        val open = engine.run(JobSpec.Grayscale(src("one.pdf"), "g"), guarded(Protection(Secrets("", "nobody"), PermissionSettings(modify = false, annotate = false), "kept", "")))
        val info = DocumentInspector(context).inspect(File(open.outputs.single().path), File(root, "i"))
        assertTrue(info.encrypted && !info.ownerAccess && !info.permissions.modify && info.permissions.print)
        // Pictures can't carry a password. That is said, not hidden.
        val pictures = engine.run(JobSpec.PdfToImages(src("one.pdf"), null, ImageFormat.JPG, 72, 80, false, "p"), guarded(p))
        assertEquals(listOf(EngineProcessor.UNPROTECTED), pictures.notes)
        File(root, "i").deleteRecursively()
    }

    @Test fun searchPositionsMatchTheMarks() {
        for (n in listOf("twelve.pdf", "unicode.pdf", "rotated.pdf", "form.pdf")) view(asset(n)) { v -> repeat(v.pageCount) { assertEquals("$n $it", v.text(it).text, v.characters(it)) } }
    }

    @Test fun restrictionsAreRespected() {
        val ins = DocumentInspector(context)
        val info = ins.inspect(asset("restricted.pdf"), File(root, "i"))
        assertTrue(info.encrypted && !info.ownerAccess && !info.permissions.modify && !info.permissions.extract)
        expect(ErrorCode.PERMISSION_RESTRICTED) { run(JobSpec.Assemble(listOf(src("restricted.pdf")), refs(0), "x")) }
        expect(ErrorCode.WRONG_PASSWORD) { ins.inspect(asset("locked.pdf"), File(root, "i"), "bad") }
        File(root, "i").deleteRecursively()
    }

    @Test fun metadataRoundTrip() {
        val v = MetadataValues("শিরোনাম Title", "Me", "Sub", "a, b", "Creator", "Producer")
        val f = one(JobSpec.Metadata(src("inherited.pdf"), v, "meta"))
        assertEquals(v, DocumentInspector(context).inspect(f, File(root, "i")).metadata)
        File(root, "i").deleteRecursively()
    }

    // ------------------------------------------------------------------ OCR

    @Test fun ocrReadsEnglish() {
        assertEquals(listOf("eng"), languages.installed())
        val f = one(JobSpec.ImagesToText(listOf(img("scan_en.jpg"), img("scan_photo.jpg")), listOf("eng"), "ocr"))
        val (clean, photo) = f.readText().split("--- scan_photo.jpg ---")
        for (s in listOf("Invoice number 48213", "The total amount is due", "within thirty days")) assertTrue(clean, clean.contains(s))
        // Shadow over half of the page, blur, noise and a slight tilt.
        for (s in listOf("Agreement", "written notice", "\$12,847.50", "415", "Northfield")) assertTrue("$s missing in $photo", photo.contains(s))
        expect(ErrorCode.OCR_LANGUAGE_MISSING) { run(JobSpec.ImagesToText(listOf(img("scan_en.jpg")), listOf("fra"), "x")) }
    }

    @Test fun languagePacksAreChecked() {
        val bad = File(root, "bad").apply { writeText("not a model") }
        expect(ErrorCode.UNSUPPORTED_FORMAT) { languages.add("fra.traineddata", bad) }
        expect(ErrorCode.UNSUPPORTED_FORMAT) { languages.add("../eng.traineddata", bad) }
        assertEquals(listOf("eng"), languages.installed())
        // A real model under another name stands in for a language pack.
        val good = File(root, "good").apply { context.assets.open("tessdata/eng.traineddata").use { i -> outputStream().use { i.copyTo(it) } } }
        assertEquals("fra", languages.add("fra.traineddata", good))
        try {
            expect(ErrorCode.UNSUPPORTED_FORMAT) { languages.add("fra.traineddata", bad) }
            assertEquals("a broken file must not replace a working pack", listOf("eng", "fra"), languages.installed())
            val f = one(JobSpec.ImagesToText(listOf(img("scan_en.jpg")), listOf("eng", "fra"), "two"))
            assertTrue(f.readText().contains("48213"))
        } finally {
            languages.remove("fra")
        }
        assertEquals(listOf("eng"), languages.installed())
    }

    @Test fun invisibleTextWorksInEveryScript() {
        val words = listOf("naïve", "Ελληνικά", "Русский", "العربية", "עברית", "हिन्दी", "日本語", "😀")
        val out = File(root, "scripts.pdf")
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
        com.tom_roush.pdfbox.pdmodel.PDDocument().use { d ->
            val p = com.tom_roush.pdfbox.pdmodel.PDPage().also { d.addPage(it) }
            TextLayer(context, d).add(p, words.mapIndexed { i, w -> OcrWord(w, .1f, .1f + i * .1f, .5f, .14f + i * .1f) })
            d.save(out)
        }
        val t = texts(out)[0]
        out.copyTo(File(this.out, "scripts.pdf"), overwrite = true)
        for (w in words) assertTrue("$w missing in $t", t.contains(w))
    }

    @Test fun searchablePdf() {
        assertTrue(texts(asset("scan.pdf")).all { it.isBlank() })
        val f = one(JobSpec.SearchablePdf(src("scan.pdf"), listOf("eng"), true, "searchable"))
        val t = texts(f)
        assertTrue(t[0], t[0].contains("Invoice") && t[0].contains("48213"))
        assertTrue(t[1], t[1].contains("Northfield") && t[1].contains("written"))
        view(f) { v ->
            val p = v.text(0)
            val r = p.lineRects(p.text.indexOf("Invoice").let { it..it + 6 }).single()
            // The word was printed at x = 150 px, y = 200 px of a 1240 px wide page.
            assertEquals(150f * 595.276f / 1240, r.left, 6f)
            assertTrue("$r", r.centerY in 95f..128f)
            val a = v.renderPage(0, 400)
            val b = view(asset("scan.pdf")) { it.renderPage(0, 400) }
            assertTrue("the text layer must be invisible", a.sameAs(b))
        }
        val mixed = run(JobSpec.ExtractText(src("one.pdf"), null, listOf("eng"), "txt"))
        assertTrue(File(mixed.outputs.single().path).readText().contains("quick brown fox"))
        assertTrue(mixed.notes.isEmpty())
    }

    // ------------------------------------------------------------------ robustness

    @Test fun cancellationLeavesNothingBehind() {
        var total = 0
        engine.run(JobSpec.Nup(src("hundred.pdf"), (0..99).toList(), NupSettings(), "count"), ctx { total++ }).outputs.forEach { File(it.path).delete() }
        for (limit in listOf(1, total / 2, total - 1)) {
            var n = 0
            try {
                engine.run(JobSpec.Nup(src("hundred.pdf"), (0..99).toList(), NupSettings(), "cancel"), ctx { if (++n > limit) throw CancellationException("stop") })
                fail("not cancelled")
            } catch (_: CancellationException) {
            }
            assertEquals(0, out.listFiles()!!.size)
        }
        var n = 0
        try {
            engine.run(JobSpec.PdfToImages(src("hundred.pdf"), null, ImageFormat.JPG, 72, 80, false, "c"), ctx { if (++n > 12) throw CancellationException("stop") })
            fail("not cancelled")
        } catch (_: CancellationException) {
        }
        assertEquals("partial sets are removed", 0, out.listFiles()!!.size)
    }

    @Test fun existingFilesAreNeverOverwritten() {
        val a = one(JobSpec.Assemble(listOf(src("one.pdf")), refs(0), "same"))
        val b = one(JobSpec.Assemble(listOf(src("one.pdf")), refs(0), "same"))
        assertEquals("same.pdf" to "same (2).pdf", a.name to b.name)
    }

    @Test fun largeDocuments() {
        fun <T> time(l: String, b: () -> T): T {
            val t = System.nanoTime()
            return b().also { android.util.Log.i("PdfMasterPerf", "$l: ${(System.nanoTime() - t) / 1_000_000} ms, java heap ${(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576} MB, native ${android.os.Debug.getNativeHeapAllocatedSize() / 1048576} MB") }
        }
        val big = src("thousand.pdf")
        time("open 1000 pages + sizes") { view(File(big.path)) { assertEquals(1000, it.pageSizes.size) } }
        view(File(big.path)) { v -> time("render page 900 at 1080 px") { v.renderPage(899, 1080) } }
        val f = time("reverse 1000 pages") { one(JobSpec.Assemble(listOf(big), (999 downTo 0).map { PageRef.Source(0, it) }, "r")) }
        view(f) { assertTrue(it.plainText(0).contains("PAGE 1000")) }
        val n = time("16-up 1000 pages") { one(JobSpec.Nup(big, (0..999).toList(), NupSettings(rows = 4, columns = 4), "n")) }
        view(n) { v ->
            assertEquals(63, v.pageCount)
            assertTrue(v.plainText(62).contains("PAGE 1000"))
        }
        val s = time("number 1000 pages") { one(JobSpec.Stamp(big, null, numbers = PageNumberSettings(prefix = "No "), outputName = "s")) }
        view(s) { assertTrue(it.plainText(999).contains("No 1000")) }
        time("split 1000 pages by 10") { assertEquals(100, run(JobSpec.Split(big, PageGroups.fixedSize(1000, 10).mapIndexed { i, g -> NamedPages("p$i.pdf", g) }, "x")).outputs.size) }
    }

    // ------------------------------------------------------------------ page looks

    /** The cropped page must show exactly the chosen part of the page as it was displayed, also on turned pages. */
    @Test fun cropShowsTheChosenPart() {
        for (name in listOf("one.pdf", "rotated.pdf")) {
            val n = view(asset(name)) { it.pageCount }
            val frame = RectPt(0f, 0f, 0.5f, 0.4f)
            val f = one(JobSpec.Crop(src(name), (0 until n).associateWith { frame }, "crop"))
            view(asset(name)) { a -> view(f) { b ->
                assertEquals(n, b.pageCount)
                for (p in 0 until n) {
                    val s = a.pageSizes[p]
                    assertEquals(s.width * 0.5f, b.pageSizes[p].width, 0.6f)
                    assertEquals(s.height * 0.4f, b.pageSizes[p].height, 0.6f)
                    val full = a.renderPage(p, 800)
                    val part = b.renderPage(p, 400)
                    var diff = 0
                    for (y in 4 until part.height - 4 step 3) for (x in 4 until 396 step 3) {
                        val c = full.getPixel(x, y)
                        if (!near(part.getPixel(x, y), Color.red(c), Color.green(c), Color.blue(c), 90)) diff++
                    }
                    assertTrue("$name page $p: $diff pixels differ", diff < part.height * 400 / 9 / 40)
                }
            } }
        }
        val some = one(JobSpec.Crop(src("twelve.pdf"), mapOf(2 to RectPt(.1f, .1f, .9f, .9f)), "crop2"))
        view(some) { v -> assertTrue(v.pageSizes[2].width < v.pageSizes[1].width - 50 && v.pageSizes[0] == v.pageSizes[1]) }
        expect(ErrorCode.INVALID_SETTINGS) { one(JobSpec.Crop(src("one.pdf"), mapOf(0 to RectPt(.5f, .5f, .5001f, .5001f)), "crop3")) }
    }

    @Test fun grayscaleRemovesColourAndKeepsText() {
        for (name in listOf("mixed.pdf", "photos.pdf", "rotated.pdf")) {
            val f = one(JobSpec.Grayscale(src(name), "gray_$name"))
            assertEquals(texts(asset(name)), texts(f))
            view(asset(name)) { a -> view(f) { b ->
                var coloured = 0
                for (p in 0 until a.pageCount) {
                    val x = a.renderPage(p, 300)
                    val y = b.renderPage(p, 300)
                    for (i in 0 until x.height step 4) for (j in 0 until 300 step 4) {
                        val o = x.getPixel(j, i)
                        val g = y.getPixel(j, i)
                        if (maxOf(Color.red(o), Color.green(o), Color.blue(o)) - minOf(Color.red(o), Color.green(o), Color.blue(o)) > 40) coloured++
                        assertTrue("$name page $p still has colour at $j,$i: ${Integer.toHexString(g)}", near(g, Color.green(g), Color.green(g), Color.green(g), 3))
                        val light = (0.30f * Color.red(o) + 0.59f * Color.green(o) + 0.11f * Color.blue(o)).toInt()
                        assertTrue("$name page $p changed brightness at $j,$i: $light, ${Color.green(g)}", abs(light - Color.green(g)) <= 6)
                    }
                }
                assertTrue("$name had no colour to begin with", coloured > 20)
            } }
        }
    }

    @Test fun repairRebuildsDamagedFiles() {
        val whole = asset("twelve.pdf").readBytes()
        // The end with the index is missing, as after an interrupted download.
        val cut = File(root, "cut.pdf").apply { writeBytes(whole.copyOf(whole.size - 700)) }
        for (f in listOf(asset("badxref.pdf"), cut)) {
            val r = one(JobSpec.Repair(SourceFile(f.path, f.name), "fixed"))
            assertEquals((1..12).map { listOf(it) }, labels(r))
            // The index at the end must now point to the right place.
            val b = r.readBytes()
            val tail = String(b, b.size - 60, 60, Charsets.ISO_8859_1)
            val at = Regex("startxref\\s+(\\d+)").find(tail)!!.groupValues[1].toInt()
            val there = String(b, at, 24, Charsets.ISO_8859_1)
            assertTrue("index at $at is “$there”", there.startsWith("xref") || Regex("^\\d+ 0 obj").containsMatchIn(there))
        }
        expect(ErrorCode.CORRUPTED) { one(JobSpec.Repair(src("corrupt.pdf"), "hopeless")) }
    }

    @Test fun createsBlankDocuments() {
        val a5 = SizePt(419.5f, 595.3f)
        val f = one(JobSpec.Assemble(emptyList(), List(3) { PageRef.Blank(a5) }, "blank"))
        view(f) { v ->
            assertEquals(3, v.pageCount)
            assertEquals(a5.width, v.pageSizes[2].width, 0.2f)
            assertEquals(a5.height, v.pageSizes[2].height, 0.2f)
        }
    }

    @Test fun watermarkUsesTheChosenFont() {
        fun ink(font: FontChoice) = view(one(JobSpec.Stamp(src("one.pdf"), null, watermark = WatermarkSettings(font = font, bold = false, opacity = 1f), outputName = font.name))) { v ->
            val b = v.renderPage(0, 400)
            (0 until b.height).sumOf { y -> (0 until 400).count { x -> Color.red(b.getPixel(x, y)) - Color.green(b.getPixel(x, y)) > 80 } }
        }
        val sizes = FontChoice.entries.map(::ink)
        assertTrue("$sizes", sizes.all { it > 200 } && sizes.toSet().size > 2)
    }
}
