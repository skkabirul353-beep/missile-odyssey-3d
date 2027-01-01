package com.pdfmaster.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegionTest {
    @Test fun paperFollowsTheRegion() {
        assertEquals(PaperSize.LETTER, Region("US").paper)
        assertEquals(PaperSize.LETTER, Region("ca").paper)
        for (c in listOf("GB", "DE", "IN", "AU", "JP", "")) assertEquals(c, PaperSize.A4, Region(c).paper)
    }

    @Test fun lengthsUseTheRegionsUnit() {
        assertEquals("8.5 × 11 in", Region("US").text(612f, 792f))
        assertEquals("210 × 297 mm", Region("GB").text(PaperSize.A4.widthPt, PaperSize.A4.heightPt))
        assertEquals("215.9 × 279.4 mm", Region("CA").text(612f, 792f))
    }

    @Test fun typedLengthsAreChecked() {
        val us = Region("US")
        assertEquals(252f, us.parse("3.5", 10f, 1000f)!!, 0.01f)
        assertEquals(252f, us.parse(" 3,5 ", 10f, 1000f)!!, 0.01f)
        for (bad in listOf("", "abc", "0", "-2", "900", "NaN")) assertNull(bad, us.parse(bad, 10f, 1000f))
        // A limit that was rounded for display must still be accepted.
        val max = Units.mmToPt(2000f)
        assertEquals(max, us.parse(us.number(max), 1f, max)!!, 0.6f)
    }

    @Test fun theUsersChoiceWins() {
        val r = Region("US", PaperSize.A4, Region.MM)
        assertEquals(PaperSize.A4, r.paper)
        assertEquals("210 × 297 mm", r.text(PaperSize.A4.widthPt, PaperSize.A4.heightPt))
        assertEquals("in", Region("US", PaperSize.A4).unit)
        try {
            Region.prefer("LETTER", "in")
            assertEquals(PaperSize.LETTER to "in", Region.current.paper to Region.current.unit)
        } finally {
            Region.prefer(null, null)
        }
    }
}
