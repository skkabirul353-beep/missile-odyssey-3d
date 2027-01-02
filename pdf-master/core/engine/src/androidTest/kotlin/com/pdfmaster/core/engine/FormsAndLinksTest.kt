package com.pdfmaster.core.engine

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pdfmaster.core.domain.*
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import java.io.File

/** Links, forms and print sheets with the real engines. What PDFBox writes is checked with Pdfium and the other way round. */
@RunWith(AndroidJUnit4::class)
class FormsAndLinksTest {
    @get:Rule val name = TestName()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context = inst.targetContext
    private lateinit var root: File
    private lateinit var out: File
    private val engine = EngineProcessor(context, OcrLanguages(context))
    private val inspector = DocumentInspector(context)
    private val originals = HashMap<File, ByteArray>()

    @Before fun setUp() {
        root = File(context.cacheDir, "f_${name.methodName}").apply { deleteRecursively(); mkdirs() }
        out = File(context.getExternalFilesDir("out"), name.methodName).apply { deleteRecursively(); mkdirs() }
    }

    @After fun originalsStayAsTheyAre() {
        for ((f, b) in originals) assertArrayEquals(f.name, b, f.readBytes())
        root.deleteRecursively()
    }

    private val temp get() = File(root, "tmp")
    private fun asset(n: String) = File(root, n).also { f -> if (!f.exists()) { inst.context.assets.open(n).use { i -> f.outputStream().use { i.copyTo(it) } }; originals[f] = f.readBytes() } }
    private fun run(spec: JobSpec, secrets: Secrets? = null) = File(engine.run(spec, JobContext(out, temp, File(root, "cp"), secrets)).outputs.single().path)
    private fun fill(n: String, values: Map<String, List<String>>, flatten: Boolean = false) = run(JobSpec.FillForm(SourceFile(asset(n).path, n), values, flatten, "filled"))
    private fun form(f: File) = inspector.form(f, temp)
    private fun values(f: File) = form(f).fields.associate { it.name to it.values }
    private fun <T> view(f: File, b: (PdfRenderSession) -> T): T = PdfRenderSession.open(context, f).use(b)
    private fun <T> box(f: File, b: (PDDocument) -> T): T = PDDocument.load(f).use(b)

    /** Share of pixels inside [r] that are clearly darker than the field's light background. */
    private fun ink(f: File, page: Int, r: RectPt): Int {
        val (w, px) = pictures.getOrPut("$f $page") { view(f) { v -> v.renderPage(page, 1190).let { b -> b.width to IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height); b.recycle() } } } }
        val k = w / 595.276f
        var n = 0
        for (y in ((r.top + 2) * k).toInt() until ((r.bottom - 2) * k).toInt()) for (x in ((r.left + 2) * k).toInt() until ((r.right - 2) * k).toInt()) if (Color.luminance(px[y * w + x]) < 0.45f) n++
        return n
    }
    private val pictures = HashMap<String, Pair<Int, IntArray>>()
    private fun refused(n: String, values: Map<String, List<String>>) = try {
        fill(n, values)
        fail("accepted $values")
    } catch (e: PdfMasterException) { assertEquals(ErrorCode.INVALID_SETTINGS, e.code) }

    // ---------------------------------------------------------------- links

    @Test fun linksAreFoundWhereTheyAreSeen() = view(asset("links.pdf")) { v ->
        val l = v.links(0)
        val first = l.first { (it.target as? LinkTarget.Address)?.name == "example.com" }
        assertEquals(72f, first.rects[0].left, 0.3f)
        assertEquals(841.89f - 776, first.rects[0].top, 0.3f)
        assertEquals(188f, first.rects[0].width, 0.3f)
        assertTrue(l.any { it.target == LinkTarget.Address(AddressKind.MAIL, "mailto:someone@example.com?subject=Hello", "someone@example.com") })
        assertTrue(l.any { (it.target as? LinkTarget.Page)?.index == 2 })
        assertTrue(l.any { (it.target as? LinkTarget.Address)?.let { a -> a.name == "evil.example" && a.disguised } == true })
        assertTrue("nothing runnable is ever a target", l.none { (it.target as? LinkTarget.Address)?.uri.orEmpty().let { u -> "script" in u || "calc" in u } })
        // Addresses that are only text on the page.
        val written = l.filter { (it.target as? LinkTarget.Address)?.uri.orEmpty().contains("plain.example.org") }
        assertEquals(setOf(AddressKind.WEB, AddressKind.MAIL), written.map { (it.target as LinkTarget.Address).kind }.toSet())
        assertTrue(written.all { it.rects[0].top in 525f..545f })
        // The page is turned by 90 degrees, and so is the area.
        val turned = v.links(3).single().rects[0]
        assertEquals(694f, turned.left, 0.5f)
        assertEquals(72f, turned.top, 0.5f)
        assertEquals(128f, turned.height, 0.5f)
        assertTrue(v.links(1).isEmpty())
    }

    @Test fun linksAreExplainedWithoutFollowingThem() {
        val l = inspector.links(asset("links.pdf"), temp)
        val t = l[0]!!.map { it.target }
        assertEquals(11, t.size)
        (t[2] as LinkTarget.Page).let { assertEquals(2, it.index); assertEquals(841.89f - 330, it.y, 0.5f) }
        (t[3] as LinkTarget.Page).let { assertEquals(1, it.index); assertEquals(841.89f - 330, it.y, 0.5f) }
        assertEquals(listOf(BlockedLink.SCRIPT, BlockedLink.APP, BlockedLink.OTHER_FILE), t.subList(4, 7).map { (it as LinkTarget.Blocked).why })
        assertEquals(LinkTarget.Page(3), t[8])
        assertEquals(AddressKind.PHONE, (t[9] as LinkTarget.Address).kind)
        assertEquals(LinkTarget.Blocked(BlockedLink.FORM), t[10])
        // Both engines mean the same areas.
        view(asset("links.pdf")) { v -> for (p in listOf(0, 3)) for (x in l[p]!!) assertTrue("$x", v.links(p).any { kotlin.math.abs(it.rects[0].left - x.rects[0].left) < 1 && kotlin.math.abs(it.rects[0].top - x.rects[0].top) < 1 }) }
    }

    // ---------------------------------------------------------------- forms

    @Test fun formIsDescribed() {
        val i = form(asset("forms.pdf"))
        val f = i.fields.associateBy { it.name }
        assertEquals(listOf("person.name", "notes", "code", "number", "news", "pay", "country", "interests", "city").toSet(), f.keys)
        f["person.name"]!!.let { assertEquals("Full name", it.label); assertEquals(listOf("Old Name"), it.values); assertEquals(listOf(0, 1), it.places.map { p -> p.page }) }
        assertTrue(f["notes"]!!.multiline && f["code"]!!.maxLength == 6 && f["number"]!!.readOnly)
        assertEquals(FieldKind.CHECK, f["news"]!!.kind)
        f["pay"]!!.let { assertEquals(FieldKind.RADIO, it.kind); assertEquals(listOf("Card", "Cash", "Bank"), it.options.map { o -> o.label }); assertFalse(it.canClear); assertEquals(260f, it.places[1].rect.left, 0.1f) }
        f["country"]!!.let { assertEquals(listOf("de"), it.values); assertEquals("Germany", it.shown(it.values)) }
        assertTrue(f["interests"]!!.multiple && f["city"]!!.custom)
        assertEquals(1, i.unsupported)
        assertEquals(XfaForm.NONE, i.xfa)
        assertFalse(i.signed)
        assertTrue(form(asset("one.pdf")).fields.isEmpty())
    }

    private val answers = mapOf("person.name" to listOf("Ada Lovelace"), "notes" to listOf("First line\nSecond line"), "code" to listOf("AB12"), "news" to listOf("Yes"),
        "pay" to listOf("Cash"), "country" to listOf("fr"), "interests" to listOf("Travel", "Music"), "city" to listOf("Kolkata"))

    @Test fun formIsFilledAndStaysAForm() {
        val before = form(asset("forms.pdf")).fields.associateBy { it.name }
        val f = fill("forms.pdf", answers)
        val v = values(f)
        for ((k, x) in answers) assertEquals(k, x.toSet(), v[k]!!.toSet())
        assertEquals(listOf("M-1001"), v["number"])
        assertEquals(before.keys, v.keys)
        box(f) { d ->
            val a = d.documentCatalog.getAcroForm(null)
            assertEquals("Cash", (a.getField("pay").cosObject.getDictionaryObject(COSName.V) as COSName).name)
            assertEquals(listOf("Off", "Cash", "Off"), a.getField("pay").widgets.map { it.cosObject.getCOSName(COSName.AS).name })
            assertTrue("signature field and button are still there", a.getField("sig") != null && a.getField("send") != null)
            assertEquals(2, d.getPage(1).annotations.size + 1)
        }
        val blank = asset("forms.pdf")
        fun more(k: String, place: Int = 0, page: Int = 0) { val r = before[k]!!.places[place].rect; val a = ink(blank, page, r); val b = ink(f, page, r); assertTrue("$k: $a → $b", b > a + 15) }
        for (k in listOf("notes", "code", "news", "city")) more(k)
        more("pay", 1)
        assertTrue("the second place shows the new text too", ink(f, 1, before["person.name"]!!.places[1].rect) > 200)
    }

    @Test fun valuesCanBeTakenBack() {
        val f = fill("forms.pdf", answers)
        val g = run(JobSpec.FillForm(SourceFile(f.path, "a"), mapOf("person.name" to emptyList(), "news" to emptyList(), "interests" to emptyList(), "country" to listOf("in")), false, "again"))
        val v = values(g)
        assertEquals(listOf<String>(), v["person.name"]!! + v["news"]!! + v["interests"]!!)
        assertEquals(listOf("in"), v["country"])
        val r = form(g).fields.first { it.name == "person.name" }.places[0].rect
        assertEquals(0, ink(g, 0, r))
        f.delete()
    }

    @Test fun everyAlphabetIsDrawn() {
        val before = form(asset("forms.pdf")).fields.associateBy { it.name }
        for ((i, t) in listOf("Ñandú Ελληνικά", "Иван Łódź", "নাম लिखो", "漢字かな", "مرحبا").withIndex()) {
            val f = run(JobSpec.FillForm(SourceFile(asset("forms.pdf").path, "forms.pdf"), mapOf("person.name" to listOf(t), "notes" to listOf("$t\n$t"), "code" to listOf(t.take(6)), "city" to listOf(t)), false, "script$i"))
            assertEquals(listOf(t), values(f)["person.name"])
            for (k in listOf("person.name", "notes", "code", "city")) assertTrue("$t in $k", ink(f, 0, before[k]!!.places[0].rect) > 60)
        }
    }

    @Test fun flattenedFormIsPageContent() {
        val f = fill("forms.pdf", answers, true)
        assertTrue(form(f).fields.isEmpty())
        box(f) { d -> assertNull(d.documentCatalog.getAcroForm(null)); for (p in d.pages) assertTrue(p.annotations.none { it.subtype == "Widget" }) }
        val t = view(f) { v -> List(2) { v.plainText(it) } }
        for (x in listOf("Ada Lovelace", "First line", "Second line", "France", "Kolkata", "M-1001", "Travel")) assertTrue("$x in ${t[0]}", x in t[0])
        assertTrue("Ada Lovelace" in t[1])
    }

    @Test fun formsThatLeaveDrawingToTheProgram() {
        val before = form(asset("needap.pdf")).fields.associateBy { it.name }
        val f = fill("needap.pdf", mapOf("news" to listOf(before["news"]!!.options[0].value), "code" to listOf("X1")))
        box(f) { d -> assertFalse(d.documentCatalog.getAcroForm(null).needAppearances) }
        for (k in listOf("news", "code", "person.name", "number", "country")) assertTrue(k, ink(f, 0, before[k]!!.places[0].rect) > 15)
        assertEquals(listOf("Old Name"), values(f)["person.name"])
    }

    @Test fun xfaIsRecognised() {
        assertEquals(XfaForm.ONLY, form(asset("xfa.pdf")).xfa)
        assertEquals(XfaForm.WITH_FIELDS, form(asset("hybrid.pdf")).xfa)
        val f = fill("hybrid.pdf", mapOf("code" to listOf("Z")))
        assertEquals("other programs must not show the old XFA data", XfaForm.NONE, form(f).xfa)
        assertEquals(listOf("Z"), values(f)["code"])
    }

    @Test fun rulesOfTheFormAreKept() {
        refused("forms.pdf", mapOf("code" to listOf("1234567")))
        refused("forms.pdf", mapOf("number" to listOf("x")))
        refused("forms.pdf", mapOf("country" to listOf("xx")))
        refused("forms.pdf", mapOf("pay" to emptyList()))
        refused("forms.pdf", mapOf("nothing" to listOf("x")))
        refused("one.pdf", mapOf("nothing" to listOf("x")))
        assertTrue(out.listFiles()!!.isEmpty())
    }

    @Test fun formsMayBeFilledWithoutOtherRights() {
        val f = run(JobSpec.Protect(SourceFile(asset("forms.pdf").path, "f"), "", PermissionSettings(print = false, copy = false, modify = false, annotate = false, fill = true), "locked"), Secrets("", "owner"))
        val i = inspector.inspect(f, temp)
        assertTrue(i.permissions.fill && !i.permissions.annotate && !i.permissions.modify && !i.permissions.print)
        assertEquals(true, i.declared.fill)
    }

    // ---------------------------------------------------------------- printing

    @Test fun printSheetsHaveTheChosenPaper() {
        fun print(n: String, pages: Int, paper: SizePt, scale: PrintScale = PrintScale.FIT) = File(out, "$n-${paper.width.toInt()}-$scale").also { engine.printSheets(asset(n), pages, paper, Margins.all(18f), scale, it, JobContext(out, temp, temp)) }
        val letter = PaperSize.LETTER.oriented(Orientation.PORTRAIT)
        val m = print("mixed.pdf", 5, letter)
        view(m) { v -> assertTrue(v.pageSizes.all { it.width == 612f && it.height == 792f }); repeat(5) { assertTrue("PAGE ${it + 1}" in v.plainText(it)) } }
        // Vector content: the letters are still text. Fields and their values are printed too.
        view(print("forms.pdf", 2, PaperSize.A4.oriented(Orientation.PORTRAIT))) { v -> assertTrue("Old Name" in v.plainText(0) && "Germany" in v.plainText(0)) }
        val small = print("one.pdf", 1, PaperSize.A5.oriented(Orientation.PORTRAIT), PrintScale.ACTUAL)
        view(small) { v -> assertEquals(419.5f, v.pageSizes[0].width, 0.5f) }
        // The red square in the page's corner reaches the paper's corner when page and paper are the same.
        view(print("one.pdf", 1, PaperSize.A4.oriented(Orientation.PORTRAIT))) { v -> val b = v.renderPage(0, 595); assertTrue(Color.red(b.getPixel(3, 3)) > 180 && Color.green(b.getPixel(3, 3)) < 100) }
        val calls = intArrayOf(0)
        try {
            engine.printSheets(asset("hundred.pdf"), 100, letter, Margins.all(18f), PrintScale.FIT, File(out, "stopped"), JobContext(out, temp, temp, checkCancelled = { if (++calls[0] > 10) throw kotlin.coroutines.cancellation.CancellationException() }))
            fail("not cancelled")
        } catch (_: kotlin.coroutines.cancellation.CancellationException) { }
        assertFalse(File(out, "stopped").exists())
    }
}
