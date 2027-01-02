package com.pdfmaster.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintAndFormTest {
    private val a4 = PaperSize.A4.oriented(Orientation.PORTRAIT)
    private val letter = PaperSize.LETTER.oriented(Orientation.PORTRAIT)
    private val edge = Margins.all(18f)
    private fun one(pages: List<SizePt>, sheet: SizePt, scale: PrintScale = PrintScale.FIT, i: Int = 0) = PrintPlanner.plan(pages, sheet, edge, scale)[i].placements.single()

    @Test fun pagesMadeForThePaperKeepTheirSize() {
        val p = one(listOf(a4), a4)
        assertEquals(a4.width, p.content.width, 0.01f)
        assertEquals(0f, p.content.left, 0.01f)
    }

    @Test fun otherPagesStayInsideThePrintableArea() {
        for (s in listOf(letter, SizePt(300f, 300f), SizePt(1684f, 2384f), SizePt(200f, 1200f))) {
            val c = one(listOf(s), a4).content
            assertTrue("$s $c", c.left >= 17.9f && c.top >= 17.9f && c.right <= a4.width - 17.9f && c.bottom <= a4.height - 17.9f)
            assertEquals(s.width / s.height, c.width / c.height, 0.001f)
            assertTrue(c.width > a4.width - 36.5f || c.height > a4.height - 36.5f)
        }
    }

    @Test fun actualSizeIsCentred() {
        val c = one(listOf(SizePt(300f, 200f)), SizePt(a4.height, a4.width), PrintScale.ACTUAL).content
        assertEquals(300f, c.width, 0.01f)
        assertEquals(a4.height / 2, c.centerX, 0.01f)
        assertEquals(a4.width / 2, c.centerY, 0.01f)
    }

    @Test fun aSinglePageLyingTheOtherWayIsTurned() {
        val wide = SizePt(a4.height, a4.width)
        val doc = listOf(a4, wide, a4)
        assertEquals(listOf(0, 90, 0), PrintPlanner.plan(doc, a4, edge, PrintScale.FIT).map { it.placements[0].rotation })
        // The user turned the paper: every page stays upright.
        assertEquals(listOf(0, 0, 0), PrintPlanner.plan(doc, wide, edge, PrintScale.FIT).map { it.placements[0].rotation })
        assertEquals(listOf(0, 0), PrintPlanner.plan(listOf(wide, wide), a4, edge, PrintScale.FIT).map { it.placements[0].rotation })
        assertTrue(PrintPlanner.isLandscape(listOf(wide)) && !PrintPlanner.isLandscape(doc) && !PrintPlanner.isLandscape(listOf(a4, wide)))
    }

    private fun field(kind: FieldKind, values: List<String> = emptyList()) = FormField("f", "F", kind, values, emptyList(), listOf(FieldOption("a", "Apple"), FieldOption("b", "Bean")))

    @Test fun formRules() {
        assertNotNull(FormRules.problem(field(FieldKind.TEXT).copy(maxLength = 3), listOf("four")))
        assertNull(FormRules.problem(field(FieldKind.TEXT).copy(maxLength = 2), listOf("😀😀")))
        assertNotNull(FormRules.problem(field(FieldKind.TEXT).copy(readOnly = true), listOf("x")))
        assertNotNull(FormRules.problem(field(FieldKind.CHOICE), listOf("c")))
        assertNull(FormRules.problem(field(FieldKind.CHOICE).copy(custom = true), listOf("c")))
        assertNotNull(FormRules.problem(field(FieldKind.LIST), listOf("a", "b")))
        assertNull(FormRules.problem(field(FieldKind.LIST).copy(multiple = true), listOf("a", "b")))
        assertNotNull(FormRules.problem(field(FieldKind.RADIO).copy(canClear = false), emptyList()))
        assertNull(FormRules.problem(field(FieldKind.CHECK), emptyList()))
    }

    @Test fun onlyRealChangesAreWritten() {
        val f = field(FieldKind.TEXT, listOf("old")).copy(required = true)
        assertEquals(emptyMap<String, List<String>>(), FormRules.changes(listOf(f), mapOf("f" to listOf("old"), "gone" to listOf("x"))))
        assertEquals(mapOf("f" to listOf("")), FormRules.changes(listOf(f), mapOf("f" to listOf(""))))
        assertEquals(emptyMap<String, List<String>>(), FormRules.changes(listOf(f.copy(values = emptyList())), mapOf("f" to listOf(""))))
        assertEquals(listOf(f), FormRules.missing(listOf(f), mapOf("f" to listOf(" "))))
        assertEquals(emptyList<FormField>(), FormRules.missing(listOf(f), emptyMap()))
        assertEquals("Apple, x", field(FieldKind.LIST).shown(listOf("a", "x")))
    }
}
