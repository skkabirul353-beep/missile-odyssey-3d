package com.pdfmaster.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PageRangesTest {
    private fun ok(s: String, n: Int = 20) = (PageRanges.parse(s, n) as PageRanges.Result.Ok).pages.map { it + 1 }
    private fun bad(s: String, n: Int = 20) = PageRanges.parse(s, n) is PageRanges.Result.Error

    @Test fun parsing() {
        assertEquals(listOf(1, 2, 3, 5), ok("1-3, 5"))
        assertEquals(listOf(18, 19, 20), ok("18-"))
        assertEquals(listOf(1, 2), ok("-2"))
        assertEquals(listOf(5, 4, 3), ok("5-3"))
        assertEquals(listOf(3, 1, 3), ok("3,1,,3"))
        assertEquals("digits of other scripts work too", listOf(1, 2, 3), ok("١-٣"))
    }

    @Test fun rejects() {
        for (s in listOf("", " , ", "0", "21", "a", "1-2-3", "-", "4-99", "1.5")) assertTrue(s, bad(s))
    }

    @Test fun describing() {
        assertEquals("1-3, 5", PageRanges.describe(listOf(0, 1, 2, 4)))
        assertEquals("3, 1", PageRanges.describe(listOf(2, 0)))
        assertEquals("", PageRanges.describe(emptyList()))
    }

    @Test fun groups() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(6)), PageRanges.parseGroups("1-3, 7", 10).first)
        assertNotNull(PageRanges.parseGroups("1-3, 70", 10).second)
        assertEquals(listOf(3, 3, 1), PageGroups.fixedSize(7, 3).map { it.size })
        assertEquals(listOf(4, 3, 3), PageGroups.equalParts(10, 3).map { it.size })
        assertEquals((0..9).toList(), PageGroups.equalParts(10, 3).flatten())
        assertEquals(2, PageGroups.equalParts(2, 5).size)
    }
}

class FileNamesTest {
    @Test fun sanitizing() {
        assertEquals("a b c", FileNames.sanitize("a/b\\c"))
        assertEquals("Document", FileNames.sanitize(" ../ ".replace("..", "")))
        assertEquals("রিপোর্ট", FileNames.sanitize("রিপোর্ট"))
        assertTrue(FileNames.sanitize("ক".repeat(300)).toByteArray().size <= 180)
        assertEquals("x.pdf", FileNames.withExtension("x.PDF", "pdf"))
        assertFalse(FileNames.sanitize("../../etc/passwd").contains('/'))
    }

    @Test fun uniqueness() {
        val taken = setOf("a.pdf", "a (2).pdf")
        assertEquals("a (3).pdf", FileNames.unique("a.pdf") { it in taken })
        assertEquals("b.pdf", FileNames.unique("b.pdf") { it in taken })
    }

    @Test fun splitNames() {
        assertEquals(
            listOf("R_pages_1-3.pdf", "R_page_7.pdf", "R_page_7 (2).pdf"),
            FileNames.splitNames("R", listOf(listOf(0, 1, 2), listOf(6), listOf(6))),
        )
        assertEquals("R_page_007.png", FileNames.pageImageName("R", 6, 120, "png"))
    }

    @Test fun sizes() {
        assertEquals(25, Sizes.reductionPercent(100, 75))
        assertEquals(-10, Sizes.reductionPercent(100, 110))
        assertEquals(0, Sizes.reductionPercent(0, 10))
        assertEquals("1.5 MB", Sizes.format(1572864))
    }
}

class PageTransformTest {
    @Test fun `rotated pages cover exactly the target rectangle`() {
        val target = RectPt(50f, 60f, 250f, 360f)
        for (rot in listOf(0, 90, 180, 270)) for (extra in listOf(0, 90, 180, 270)) {
            val box = PageBox(13f, -7f, 400f, 600f, rot)
            val m = PageTransform.pageToSheet(box, extra, target, 800f)
            val xs = ArrayList<Double>()
            val ys = ArrayList<Double>()
            for (x in listOf(13.0, 413.0)) for (y in listOf(-7.0, 593.0)) m.map(x, y).let { xs += it.first; ys += it.second }
            assertEquals(50.0, xs.min(), 1e-3)
            assertEquals(250.0, xs.max(), 1e-3)
            assertEquals(440.0, ys.min(), 1e-3)
            assertEquals(740.0, ys.max(), 1e-3)
        }
    }

    @Test fun `clockwise rotation moves the top-left corner to the top-right`() {
        val m = PageTransform.pageToSheet(PageBox(0f, 0f, 100f, 200f, 90), 0, RectPt(0f, 0f, 200f, 100f), 100f)
        val (x, y) = m.map(0.0, 200.0)
        assertEquals(200.0, x, 1e-6)
        assertEquals(100.0, y, 1e-6)
    }

    @Test fun `display mapping is the inverse of page mapping`() {
        for (rot in listOf(0, 90, 180, 270)) {
            val box = PageBox(5f, 9f, 300f, 500f, rot)
            val d = box.displayed
            val fwd = PageTransform.pageToSheet(box, 0, RectPt(0f, 0f, d.width, d.height), d.height)
            val back = PageTransform.displayedToUser(box)
            val (x, y) = fwd.map(47.0, 123.0)
            val (ux, uy) = back.map(x, y)
            assertEquals(47.0, ux, 1e-3)
            assertEquals(123.0, uy, 1e-3)
        }
    }
}

class PageListTest {
    private val list = PageList.ofSource(0, 5)
    private fun order(l: PageList) = l.pages.map { (it.ref as PageRef.Source).page }

    @Test fun editing() {
        assertEquals(listOf(1, 2, 0, 3, 4), order(list.move(0, 2)))
        assertEquals(listOf(0, 2, 4), order(list.delete(setOf(1, 3))))
        assertEquals(listOf(0, 1, 1, 2, 3, 4), order(list.duplicate(setOf(1))))
        assertEquals(6, list.duplicate(setOf(1)).pages.map { it.id }.toSet().size)
        assertEquals(listOf(4, 3, 2, 1, 0), order(list.reverse()))
        assertEquals(listOf(1, 3, 0, 2, 4), order(list.moveAll(setOf(1, 3), 0)))
        assertEquals(listOf(0, 7, 2, 3, 4), order(list.replace(1, listOf(PageRef.Source(0, 7)))))
        assertEquals(270, list.rotate(setOf(0), -90).pages[0].ref.rotation)
        assertEquals(0, list.rotate(setOf(0), 90).rotate(setOf(0), 270).pages[0].ref.rotation)
        val s = list.insert(2, listOf(PageRef.Blank(SizePt(10f, 20f))))
        assertTrue(s.pages[2].ref is PageRef.Blank)
        assertEquals(list, AppJson.decodeFromString(PageList.serializer(), AppJson.encodeToString(PageList.serializer(), list)))
    }

    @Test fun history() {
        var h = History(1).push(2).push(3)
        assertEquals(2, h.undo().present)
        assertEquals(3, h.undo().redo().present)
        h = h.undo().push(9)
        assertFalse(h.canRedo)
        assertEquals(1, h.undo().undo().present)
        assertEquals(h, h.push(9))
    }
}

class OverlayTest {
    private val height: (TextElement) -> Float = { 20f }

    @Test fun hitTesting() {
        val ink = InkElement("1", listOf(PointPt(0f, 0f), PointPt(100f, 0f)), 0, 2f)
        assertTrue(OverlayOps.hit(ink, 50f, 4f, 5f, height))
        assertFalse(OverlayOps.hit(ink, 50f, 20f, 5f, height))
        val rect = ShapeElement("2", ShapeKind.RECTANGLE, PointPt(0f, 0f), PointPt(100f, 100f), 0, 2f)
        assertTrue(OverlayOps.hit(rect, 1f, 50f, 5f, height))
        assertFalse("inside of an outline is not the outline", OverlayOps.hit(rect, 50f, 50f, 5f, height))
        val img = ImageElement("3", "", RectPt(0f, 40f, 100f, 60f), rotation = 90f)
        assertTrue(OverlayOps.hit(img, 50f, 5f, 2f, height))
        assertFalse(OverlayOps.hit(img, 5f, 50f, 2f, height))
    }

    @Test fun editing() {
        val img = ImageElement("3", "", RectPt(0f, 0f, 100f, 50f))
        val r = (OverlayOps.resize(img, 100f, 0f) as ImageElement).rect
        assertEquals(2f, r.width / r.height, 0.001f)
        assertEquals(350f, (OverlayOps.rotate(img, -10f) as ImageElement).rotation, 0.001f)
        val line = List(50) { PointPt(it.toFloat(), 0f) }
        assertEquals(2, OverlayOps.simplify(line).size)
    }

    @Test fun stamps() {
        assertEquals("Page 3 of 9 · 1 Jan", StampText.expand("Page {page} of {total} · {date}", 3, 9, "1 Jan"))
        assertEquals("- 12 -", StampText.pageNumber(PageNumberSettings(start = 10, prefix = "- ", suffix = " -"), 2))
        val p = StampText.anchored(SizePt(100f, 200f), 20f, 10f, Anchor.BOTTOM_RIGHT, 5f)
        assertEquals(PointPt(75f, 185f), p)
        val b = StampText.rotatedBounds(100f, 20f, 90f)
        assertEquals(20f, b.width, 0.01f)
    }

    @Test fun specsSurviveSerialisation() {
        val spec: JobSpec = JobSpec.Annotate(SourceFile("/a", "a"), mapOf(0 to listOf(NoteElement("n", 1f, 2f, "hi"))), "o")
        assertEquals(spec, AppJson.decodeFromString(JobSpec.serializer(), AppJson.encodeToString(JobSpec.serializer(), spec)))
    }

    @Test fun imageSizes() {
        val i = ImageItem("1", "", "", 400, 200, 1, ImageEdits(crop = RectPt(0f, 0f, .5f, 1f), rotation = 90, scale = .5f))
        assertEquals(100 to 100, i.editedSize())
        assertEquals(200 to 400, i.copy(edits = ImageEdits(rotation = 270)).editedSize())
    }
}

class EdgeDetectorTest {
    private fun render(w: Int, h: Int, q: List<PointPt>, paper: Int, desk: Int, noise: Int, text: Boolean): IntArray {
        val rnd = Random(7)
        fun inside(x: Int, y: Int): Boolean = (0..3).all { i ->
            val a = q[i]
            val b = q[(i + 1) % 4]
            (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x) >= 0
        }
        return IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            var v = if (inside(x, y)) paper else desk
            if (text && v == paper && y in 78..245 && y % 9 < 2 && x in w / 3..w * 2 / 3 && (x / 3) % 4 != 0) v = 60
            (v + rnd.nextInt(-noise, noise + 1)).coerceIn(0, 255)
        }
    }

    private fun check(q: List<PointPt>, paper: Int = 225, desk: Int = 90, noise: Int = 6, text: Boolean = true) {
        val w = 240
        val h = 320
        val found = EdgeDetector.detect(render(w, h, q, paper, desk, noise, text), w, h)
        assertNotNull("no outline found", found)
        found!!.points.zip(q).forEach { (f, e) ->
            assertTrue("$f vs $e", abs(f.x * w - e.x) < 6 && abs(f.y * h - e.y) < 6)
        }
    }

    @Test fun upright() = check(listOf(PointPt(40f, 50f), PointPt(200f, 50f), PointPt(200f, 270f), PointPt(40f, 270f)))
    @Test fun perspective() = check(listOf(PointPt(60f, 45f), PointPt(190f, 60f), PointPt(215f, 280f), PointPt(30f, 262f)))
    @Test fun lowContrast() = check(listOf(PointPt(35f, 40f), PointPt(205f, 48f), PointPt(198f, 285f), PointPt(42f, 276f)), 205, 165)
    @Test fun darkPaper() = check(listOf(PointPt(40f, 50f), PointPt(200f, 50f), PointPt(200f, 270f), PointPt(40f, 270f)), 70, 200, text = false)

    @Test fun nothingToFind() {
        val rnd = Random(3)
        assertNull(EdgeDetector.detect(IntArray(240 * 320) { 128 + rnd.nextInt(-10, 10) }, 240, 320))
        assertNull(EdgeDetector.detect(IntArray(240 * 320) { 200 }, 240, 320))
    }
}
