package com.pdfmaster.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NupPlannerTest {
    private val a4 = PaperSize.A4.oriented(Orientation.PORTRAIT)
    private fun plan(pages: Int, rows: Int, cols: Int, s: NupSettings = NupSettings(), size: (Int) -> SizePt = { a4 }) =
        NupPlanner.plan((0 until pages).toList(), s.copy(rows = rows, columns = cols), size)

    private fun pagesOf(p: SheetPlan) = p.placements.map { it.pageIndex }

    @Test fun `12 pages give the documented sheet count for every preset`() {
        val expected = mapOf(1 to 12, 2 to 6, 4 to 3, 6 to 2, 8 to 2, 9 to 2, 12 to 1, 16 to 1)
        for (o in Orientation.entries) for ((n, sheets) in expected) {
            val (r, c) = NupPlanner.presetGrid(n, o)
            assertEquals(n, r * c)
            val plan = plan(12, r, c, NupSettings(orientation = o))
            assertEquals("preset $n", sheets, plan.size)
            assertEquals(sheets, NupPlanner.sheetCount(12, n))
            assertEquals((0 until 12).toList(), plan.flatMap { pagesOf(it) })
        }
    }

    @Test fun `8 per sheet leaves blank cells on the last sheet`() {
        val p = plan(12, 4, 2)
        assertEquals((0..7).toList(), pagesOf(p[0]))
        assertEquals((8..11).toList(), pagesOf(p[1]))
        assertEquals(8, p[1].cells.size)
        assertEquals(4, p[1].placements.size)
    }

    @Test fun `custom 3x3 puts pages row by row`() {
        val p = plan(12, 3, 3)
        assertEquals(2, p.size)
        assertEquals(p[0].cells[4], p[0].placements[4].cell)
        assertEquals(3, p[1].placements.size)
    }

    @Test fun `cells never overlap and stay inside the margins`() {
        for (o in Orientation.entries) for (r in 1..5) for (c in 1..5) {
            val s = NupSettings(orientation = o, rows = r, columns = c, margins = Margins(10f, 20f, 30f, 40f), gapX = 7f, gapY = 3f)
            val sheet = NupPlanner.plan(listOf(0), s) { a4 }.single()
            for (cell in sheet.cells) {
                assertTrue(cell.left >= 10f - EPS && cell.top >= 20f - EPS)
                assertTrue(cell.right <= sheet.size.width - 30f + EPS && cell.bottom <= sheet.size.height - 40f + EPS)
            }
            for (i in sheet.cells.indices) for (j in i + 1 until sheet.cells.size) {
                val a = sheet.cells[i]
                val b = sheet.cells[j]
                assertTrue(a.right <= b.left + EPS || b.right <= a.left + EPS || a.bottom <= b.top + EPS || b.bottom <= a.top + EPS)
            }
        }
    }

    @Test fun `landscape and portrait output sizes`() {
        assertTrue(plan(4, 2, 2, NupSettings(orientation = Orientation.LANDSCAPE))[0].size.isLandscape)
        assertFalse(plan(4, 2, 2, NupSettings(orientation = Orientation.PORTRAIT))[0].size.isLandscape)
    }

    @Test fun `mixed page sizes keep their aspect ratio in every mode`() {
        val sizes = listOf(a4, SizePt(842f, 595f), SizePt(300f, 300f), SizePt(200f, 1500f))
        for (mode in ScaleMode.entries) {
            val sheet = plan(4, 2, 2, NupSettings(scaleMode = mode)) { sizes[it] }.single()
            for (pl in sheet.placements) {
                val src = sizes[pl.pageIndex]
                assertEquals(src.width / src.height, pl.content.width / pl.content.height, 0.001f)
                if (mode != ScaleMode.FILL) {
                    assertTrue(pl.content.left >= pl.cell.left - EPS && pl.content.right <= pl.cell.right + EPS)
                    assertTrue(pl.content.top >= pl.cell.top - EPS && pl.content.bottom <= pl.cell.bottom + EPS)
                    assertFalse(pl.clipToCell)
                } else {
                    assertTrue(pl.content.left <= pl.cell.left + EPS && pl.content.right >= pl.cell.right - EPS)
                    assertTrue(pl.content.top <= pl.cell.top + EPS && pl.content.bottom >= pl.cell.bottom - EPS)
                    assertTrue(pl.clipToCell)
                }
            }
        }
    }

    @Test fun `original size never enlarges`() {
        val pl = plan(1, 1, 1, NupSettings(scaleMode = ScaleMode.ORIGINAL)) { SizePt(100f, 50f) }.single().placements.single()
        assertEquals(100f, pl.content.width, EPS)
        assertEquals(50f, pl.content.height, EPS)
    }

    @Test fun `reading orders`() {
        assertEquals(listOf(0, 2, 1, 3), NupPlanner.slotOrder(2, 2, ReadingOrder.TOP_TO_BOTTOM))
        assertEquals(listOf(0, 3, 1, 4, 2, 5), NupPlanner.slotOrder(3, 2, ReadingOrder.TOP_TO_BOTTOM).let { o -> List(6) { o.indexOf(it) } })
        assertEquals(listOf(1, 0, 3, 2), NupPlanner.slotOrder(2, 2, ReadingOrder.RIGHT_TO_LEFT))
        assertEquals(listOf(4, 3, 2, 1, 0), plan(5, 2, 2, NupSettings(order = ReadingOrder.REVERSE)).flatMap { pagesOf(it) })
        val custom = NupSettings(order = ReadingOrder.CUSTOM, customOrder = listOf(2, 0, 2))
        assertEquals(listOf(2, 0, 2), plan(5, 2, 2, custom).flatMap { pagesOf(it) })
    }

    @Test fun `auto rotate turns landscape pages in portrait cells`() {
        val pl = plan(1, 1, 1, NupSettings(autoRotate = true)) { SizePt(842f, 595f) }.single().placements.single()
        assertEquals(90, pl.rotation)
        assertTrue(pl.content.height > pl.content.width)
        assertEquals(0, plan(1, 1, 1, NupSettings(autoRotate = true)).single().placements.single().rotation)
    }

    @Test fun `header and footer reserve space`() {
        val plain = plan(1, 1, 1).single().cells.single()
        val text = plan(1, 1, 1, NupSettings(text = SheetText(header = "H", footer = "F"))).single().cells.single()
        assertEquals(plain.top + 19f, text.top, EPS)
        assertEquals(plain.bottom - 19f, text.bottom, EPS)
    }

    @Test fun `impossible margins are rejected`() {
        assertThrows(LayoutException::class.java) { plan(1, 1, 1, NupSettings(margins = Margins.all(400f))) }
        assertThrows(LayoutException::class.java) { plan(1, 13, 1) }
    }

    private companion object { const val EPS = 0.01f }
}

class BookletPlannerTest {
    private fun order(n: Int, b: BookletBinding = BookletBinding.LEFT) =
        BookletPlanner.sides(n, b).map { listOf(it.first?.plus(1), it.second?.plus(1)) }

    @Test fun `known 8 page imposition`() {
        assertEquals(listOf(listOf(8, 1), listOf(2, 7), listOf(6, 3), listOf(4, 5)), order(8))
    }

    @Test fun `known 12 page imposition`() {
        assertEquals(
            listOf(listOf(12, 1), listOf(2, 11), listOf(10, 3), listOf(4, 9), listOf(8, 5), listOf(6, 7)), order(12),
        )
    }

    @Test fun `short documents are padded with blanks at the end`() {
        assertEquals(listOf(listOf(null, 1), listOf(2, null)), order(2))
        assertEquals(listOf(listOf(null, 1), listOf(2, null), listOf(6, 3), listOf(4, 5)), order(6))
        assertEquals(0, BookletPlanner.sides(0).size)
    }

    @Test fun `right binding mirrors sides`() {
        assertEquals(listOf(listOf(1, 4), listOf(3, 2)), order(4, BookletBinding.RIGHT))
    }

    @Test fun `folding the printed sheets yields pages in reading order`() {
        for (n in 1..40) {
            // Leaf k's right half carries a front page and, on its back, the next page.
            val sides = BookletPlanner.sides(n)
            val firstHalf = sides.chunked(2).flatMap { (f, b) -> listOf(f.second, b.first) }
            val secondHalf = sides.chunked(2).asReversed().flatMap { (f, b) -> listOf(b.second, f.first) }
            val read = firstHalf + secondHalf
            assertEquals((0 until n).toList(), read.filterNotNull())
            assertEquals(BookletPlanner.paddedCount(n), read.size)
        }
    }

    @Test fun `binding margin keeps halves apart`() {
        val p = BookletPlanner.plan((0..3).toList(), BookletSettings(bindingMargin = 30f)) { SizePt(595f, 842f) }
        assertEquals(2, p.size)
        assertEquals(30f, p[0].cells[1].left - p[0].cells[0].right, 0.01f)
    }
}

class CardPlannerTest {
    private val cards = CardSheetSettings()

    @Test fun `eight id cards fit A4 at true size`() {
        val p = CardPlanner.plan(List(8) { SizePt(856f, 540f) }, cards).single()
        assertEquals(8, p.placements.size)
        assertEquals(85.6f, Units.ptToMm(p.cells[0].width), 0.01f)
        assertEquals(54f, Units.ptToMm(p.cells[0].height), 0.01f)
        p.cells.forEach { assertTrue(it.left >= 0 && it.top >= 0 && it.right <= p.size.width && it.bottom <= p.size.height) }
    }

    @Test fun `every preset count gives a grid that fits`() {
        for (n in CardPlanner.PRESET_COUNTS) {
            val p = CardPlanner.preset(n, cards)
            assertEquals(n, p.settings.perSheet)
            assertTrue("$n", CardPlanner.fits(p.settings))
            assertEquals(85.6f / 54f, p.settings.cardWidth / p.settings.cardHeight, 0.001f)
            // Up to ten cards fit A4 at true size. Twelve are physically too large, so the preset must report scaling.
            if (n <= 10) assertEquals(1f, p.scale, 0f) else assertTrue(p.scale < 1f)
        }
        assertNull(CardPlanner.gridFor(12, cards))
        assertEquals(1f, CardPlanner.preset(12, cards.copy(paper = PaperSize.A3)).scale, 0f)
    }

    @Test fun `oversized grids are rejected`() {
        assertThrows(LayoutException::class.java) { CardPlanner.plan(listOf(SizePt(1f, 1f)), cards.copy(rows = 9)) }
    }

    @Test fun `repeat fills the last sheet`() {
        val p = CardPlanner.plan(listOf(SizePt(1f, 1f), SizePt(1f, 1f)), cards.copy(repeatToFill = true))
        assertEquals(1, p.size)
        assertEquals(listOf(0, 1, 0, 1, 0, 1, 0, 1), p[0].placements.map { it.pageIndex })
    }

    @Test fun `marks are drawn for used cells only`() {
        val p = CardPlanner.plan(List(3) { SizePt(1f, 1f) }, cards).single()
        assertEquals(12, CardPlanner.marks(p, CardMarks.CUT_LINES).size)
        assertEquals(24, CardPlanner.marks(p, CardMarks.CROP_MARKS).size)
        assertEquals(0, CardPlanner.marks(p, CardMarks.NONE).size)
    }
}

class CropBoxTest {
    /** A frame in the displayed top-left quarter must show the same quarter for every rotation. */
    @Test fun `frames follow the page rotation`() {
        val f = RectPt(0f, 0f, 0.5f, 0.25f)
        fun box(r: Int) = cropBox(PageBox(10f, 20f, 200f, 400f, r), f)
        assertEquals(PageBox(10f, 320f, 100f, 100f, 0), box(0))
        assertEquals(PageBox(10f, 20f, 50f, 200f, 90), box(90))
        assertEquals(PageBox(110f, 20f, 100f, 100f, 180), box(180))
        assertEquals(PageBox(160f, 220f, 50f, 200f, 270), box(270))
    }
}
