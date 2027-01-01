package com.pdfmaster.core.domain

/** Parses expressions such as "1-3, 5, 9-" into zero-based page indexes, keeping the typed order. */
object PageRanges {
    sealed interface Result {
        data class Ok(val pages: List<Int>) : Result
        data class Error(val message: String) : Result
    }

    fun parse(text: String, pageCount: Int): Result {
        val trimmed = normalizeDigits(text).trim()
        if (trimmed.isEmpty()) return Result.Error("Enter at least one page")
        val out = ArrayList<Int>()
        for (raw in trimmed.split(',', ';', '\n')) {
            val part = raw.trim()
            if (part.isEmpty()) continue
            val pieces = part.split('-', '–').map { it.trim() }
            val range: Pair<Int, Int> = when {
                pieces.size == 1 -> {
                    val n = pieces[0].toIntOrNull() ?: return Result.Error("“$part” is not a page number")
                    n to n
                }
                pieces.size == 2 -> {
                    if (pieces[0].isEmpty() && pieces[1].isEmpty()) return Result.Error("“$part” is not a page range")
                    val a = if (pieces[0].isEmpty()) 1 else pieces[0].toIntOrNull()
                    val b = if (pieces[1].isEmpty()) pageCount else pieces[1].toIntOrNull()
                    if (a == null || b == null) return Result.Error("“$part” is not a page range")
                    a to b
                }
                else -> return Result.Error("“$part” is not a page range")
            }
            val (a, b) = range
            if (a < 1 || b < 1 || a > pageCount || b > pageCount) {
                return Result.Error("This document has pages 1–$pageCount")
            }
            if (a <= b) for (i in a..b) out += i - 1 else for (i in a downTo b) out += i - 1
            if (out.size > MAX_PAGES) return Result.Error("Too many pages selected")
        }
        return if (out.isEmpty()) Result.Error("Enter at least one page") else Result.Ok(out)
    }

    /** Parses comma-separated ranges where every range stays its own group ("1-3, 7" gives two groups). */
    fun parseGroups(text: String, pageCount: Int): Pair<List<List<Int>>, String?> {
        val parts = text.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList<List<Int>>() to "Enter at least one range"
        val groups = parts.map {
            when (val r = parse(it, pageCount)) {
                is Result.Ok -> r.pages
                is Result.Error -> return emptyList<List<Int>>() to r.message
            }
        }
        return groups to null
    }

    /** Compact description of zero-based indexes, e.g. [0,1,2,4] -> "1-3, 5". */
    fun describe(pages: Collection<Int>): String {
        if (pages.isEmpty()) return ""
        val sb = StringBuilder()
        val it = pages.iterator()
        var start = it.next()
        var prev = start
        fun flush() {
            if (sb.isNotEmpty()) sb.append(", ")
            sb.append(start + 1)
            if (prev != start) sb.append('-').append(prev + 1)
        }
        while (it.hasNext()) {
            val p = it.next()
            if (p != prev + 1) {
                flush()
                start = p
            }
            prev = p
        }
        flush()
        return sb.toString()
    }

    private fun normalizeDigits(s: String): String = buildString(s.length) {
        for (c in s) append(if (c.isDigit()) Character.getNumericValue(c).toString() else c.toString())
    }

    private const val MAX_PAGES = 100_000
}

object PageGroups {
    /** Groups of [size] consecutive pages; the last group holds the remainder. */
    fun fixedSize(pageCount: Int, size: Int): List<List<Int>> {
        require(size > 0)
        return (0 until pageCount).chunked(size)
    }

    /** Splits into [parts] groups whose sizes differ by at most one page. */
    fun equalParts(pageCount: Int, parts: Int): List<List<Int>> {
        require(parts > 0)
        val n = parts.coerceAtMost(pageCount)
        if (n == 0) return emptyList()
        val base = pageCount / n
        val extra = pageCount % n
        var next = 0
        return List(n) { i ->
            val count = base + if (i < extra) 1 else 0
            List(count) { next++ }
        }
    }
}
