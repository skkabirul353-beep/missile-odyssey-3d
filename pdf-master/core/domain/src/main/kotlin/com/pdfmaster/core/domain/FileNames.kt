package com.pdfmaster.core.domain

object FileNames {
    private val illegal = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private const val MAX_BASE_BYTES = 180

    /** Makes user input safe as a file name without an extension. Keeps non-Latin scripts intact. */
    fun sanitize(name: String, fallback: String = "Document"): String {
        var s = name.replace(illegal, " ").replace(Regex("\\s+"), " ").trim().trim('.').trim()
        // File systems limit names to 255 bytes, and letters of many scripts take two to four bytes each.
        while (s.toByteArray(Charsets.UTF_8).size > MAX_BASE_BYTES) {
            s = s.substring(0, s.offsetByCodePoints(s.length, -1))
        }
        return s.trim().ifEmpty { fallback }
    }

    fun baseName(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && name.length - dot <= 6) name.substring(0, dot) else name
    }

    fun withExtension(name: String, ext: String): String {
        val clean = if (name.endsWith(".$ext", ignoreCase = true)) name.dropLast(ext.length + 1) else name
        return sanitize(clean) + "." + ext
    }

    /** First free name of the form "name.pdf", "name (2).pdf", ... */
    fun unique(name: String, exists: (String) -> Boolean): String {
        if (!exists(name)) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 2
        while (true) {
            val candidate = "$base ($i)$ext"
            if (!exists(candidate)) return candidate
            i++
        }
    }

    /** Names for split output, e.g. "Report_pages_1-3.pdf". Always unique within the list. */
    fun splitNames(base: String, groups: List<List<Int>>): List<String> {
        val used = HashSet<String>()
        return groups.map { g ->
            val label = when {
                g.size == 1 -> "page_${g[0] + 1}"
                else -> "pages_" + PageRanges.describe(g).replace(", ", "_").take(40).trimEnd('_', '-')
            }
            val n = unique(sanitize("${base}_$label") + ".pdf") { it.lowercase() in used }
            used += n.lowercase()
            n
        }
    }

    fun pageImageName(base: String, pageIndex: Int, pageCount: Int, ext: String): String {
        val digits = pageCount.toString().length.coerceAtLeast(2)
        return sanitize("${base}_page_${(pageIndex + 1).toString().padStart(digits, '0')}") + "." + ext
    }
}

object Sizes {
    fun format(bytes: Long): String = when {
        bytes < 0 -> "–"
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }

    /** Percentage saved; negative when the output grew. */
    fun reductionPercent(original: Long, output: Long): Int =
        if (original <= 0) 0 else Math.round((original - output) * 100.0 / original).toInt()
}
