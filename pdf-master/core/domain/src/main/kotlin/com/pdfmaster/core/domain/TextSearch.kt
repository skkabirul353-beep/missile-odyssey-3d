package com.pdfmaster.core.domain

/**
 * Finds words in the text of a page the way a reader sees it: a line break counts as a space, and a word divided at the
 * end of a line is still one word. Results are positions in the original text, so they can be marked on the page.
 */
object TextSearch {
    /** Invisible marks Pdfium or a document leaves where a word was divided. */
    private const val DIVIDERS = "\u0002\uFFFE\u00AD"

    private class Folded(val text: String, val from: IntArray)

    private fun fold(s: String): Folded {
        val out = StringBuilder(s.length)
        val from = IntArray(s.length)
        var divided = false
        for (i in s.indices) {
            val c = s[i]
            if (c in DIVIDERS) {
                divided = true
                continue
            }
            if (c.isWhitespace() || c == '\u0000' || c == '\u00A0') {
                if (divided || out.isEmpty() || out.last() == ' ') continue
                from[out.length] = i
                out.append(' ')
            } else {
                divided = false
                from[out.length] = i
                out.append(c)
            }
        }
        return Folded(out.toString(), from)
    }

    fun find(text: String, query: String, limit: Int = 500): List<IntRange> {
        val q = fold(query).text.trim()
        if (q.isEmpty()) return emptyList()
        val t = fold(text)
        val out = ArrayList<IntRange>()
        var i = t.text.indexOf(q, ignoreCase = true)
        while (i >= 0 && out.size < limit) {
            out += t.from[i]..t.from[i + q.length - 1]
            i = t.text.indexOf(q, i + q.length, ignoreCase = true)
        }
        return out
    }
}
