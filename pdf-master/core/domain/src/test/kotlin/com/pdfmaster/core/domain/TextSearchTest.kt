package com.pdfmaster.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TextSearchTest {
    private fun found(text: String, query: String) = TextSearch.find(text, query).map { text.substring(it) }

    @Test fun findsPhrasesAcrossLineBreaks() {
        assertEquals(listOf("annual\r\nreport"), found("The annual\r\nreport of 2027", "Annual report"))
        assertEquals(listOf("annual  \n report"), found("The annual  \n report", "annual report"))
        assertEquals(listOf("annual\u00A0report"), found("annual\u00A0report", "annual report"))
    }

    @Test fun findsDividedWords() {
        assertEquals(listOf("docu\u0002\r\nment"), found("a docu\u0002\r\nment here", "document"))
        assertEquals(listOf("docu\u00ADment"), found("docu\u00ADment", "document"))
    }

    @Test fun positionsBelongToTheOriginalText() {
        val text = "\u0000x\u0000\u0000 word\r\n\r\nWORD"
        assertEquals(listOf(5..8, 13..16), TextSearch.find(text, " word "))
    }

    @Test fun ordinaryCases() {
        assertEquals(emptyList<IntRange>(), TextSearch.find("text", "  "))
        assertEquals(emptyList<IntRange>(), TextSearch.find("", "a"))
        assertEquals(emptyList<IntRange>(), TextSearch.find("ab", "abc"))
        assertEquals(listOf(0..1, 2..3), TextSearch.find("aaaa", "aa"))
        assertEquals(3, TextSearch.find("a".repeat(50), "a", limit = 3).size)
        assertEquals(listOf("শব্দ"), found("একটি শব্দ আছে", "শব্দ"))
    }
}
