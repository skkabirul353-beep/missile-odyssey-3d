package com.pdfmaster.core.engine

import android.content.Context
import android.icu.text.Bidi
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.pdfmaster.core.domain.PageTransform
import java.util.Locale

/**
 * Adds invisible, selectable text on top of a scanned page. The page image itself is not modified.
 *
 * The text uses Tesseract's "glyphless" font: 576 bytes, one empty glyph, and a table that maps every character code to
 * the same Unicode value. So all languages and scripts can be searched and copied without shipping a font for each.
 */
internal class TextLayer(private val context: Context, private val doc: PDDocument) {
    private val font: COSDictionary by lazy { glyphless() }

    private fun name(s: String): COSName = COSName.getPDFName(s)

    private fun stream(data: ByteArray): COSStream = doc.document.createCOSStream().apply {
        createOutputStream(COSName.FLATE_DECODE).use { it.write(data) }
    }

    private fun glyphless(): COSDictionary {
        val file = context.assets.open("glyphless.ttf").use { it.readBytes() }
        val descriptor = COSDictionary().apply {
            setItem(COSName.TYPE, name("FontDescriptor"))
            setName(name("FontName"), FONT)
            setInt(name("Flags"), 5)
            setInt(name("Ascent"), 1000)
            setInt(name("Descent"), -1)
            setInt(name("CapHeight"), 1000)
            setInt(name("StemV"), 80)
            setInt(name("ItalicAngle"), 0)
            setItem(name("FontBBox"), COSArray().apply { listOf(0, 0, GLYPH_WIDTH, 1000).forEach { add(COSInteger.get(it.toLong())) } })
            setItem(name("FontFile2"), stream(file).apply { setInt(name("Length1"), file.size) })
        }
        val descendant = COSDictionary().apply {
            setItem(COSName.TYPE, COSName.FONT)
            setItem(COSName.SUBTYPE, name("CIDFontType2"))
            setName(name("BaseFont"), FONT)
            setItem(name("CIDSystemInfo"), COSDictionary().apply {
                setItem(name("Registry"), COSString("Adobe"))
                setItem(name("Ordering"), COSString("Identity"))
                setInt(name("Supplement"), 0)
            })
            setItem(name("FontDescriptor"), descriptor)
            setInt(name("DW"), GLYPH_WIDTH)
            // Every code points to glyph 1. Readers reject fonts that use the "missing character" glyph 0 for text.
            setItem(name("CIDToGIDMap"), stream(ByteArray(1 shl 17) { (it and 1).toByte() }))
        }
        return COSDictionary().apply {
            setItem(COSName.TYPE, COSName.FONT)
            setItem(COSName.SUBTYPE, name("Type0"))
            setName(name("BaseFont"), FONT)
            setName(name("Encoding"), "Identity-H")
            setItem(name("DescendantFonts"), COSArray().apply { add(descendant) })
            setItem(name("ToUnicode"), stream(TO_UNICODE.toByteArray(Charsets.US_ASCII)))
        }
    }

    /** Returns the number of words written. */
    fun add(page: PDPage, words: List<OcrWord>): Int {
        val box = page.box
        val shown = box.displayed
        val sb = StringBuilder()
        var written = 0
        fun n(v: Number) = String.format(Locale.ROOT, "%.4f", v.toDouble())
        for (w in words) {
            val units = w.text.length
            val width = (w.right - w.left) * shown.width
            val size = (w.bottom - w.top) * shown.height
            if (units == 0 || width <= 0f || size <= 0f) continue
            // The font is a box of fixed width; stretching it makes a selection cover exactly the printed word.
            val stretch = width / (units * size * GLYPH_WIDTH / 1000f)
            sb.append("${n(stretch)} 0 0 1 ${n(w.left * shown.width)} ${n(shown.height - w.bottom * shown.height)} Tm /$KEY ${n(size)} Tf <")
            for (c in visualOrder(w.text)) sb.append(String.format(Locale.ROOT, "%04X", c.code))
            sb.append("0020> Tj\n")
            written++
        }
        if (written == 0) return 0
        val m = PageTransform.displayedToUser(box)
        val body = "q ${listOf(m.a, m.b, m.c, m.d, m.e, m.f).joinToString(" ") { n(it) }} cm BT 3 Tr\n${sb}ET Q\n"
        val resources = page.resources ?: PDResources().also { page.resources = it }
        val own = resources.cosObject
        val fonts = (own.getDictionaryObject(COSName.FONT) as? COSDictionary)?.let { COSDictionary(it) } ?: COSDictionary()
        fonts.setItem(name(KEY), font)
        // Resources can be shared by several pages, so they are copied instead of changed in place.
        page.resources = PDResources(COSDictionary(own).apply { setItem(COSName.FONT, fonts) })
        fun part(s: String) = PDStream(stream(s.toByteArray(Charsets.US_ASCII)))
        val old = ArrayList<PDStream>()
        page.contentStreams.forEach { old += it }
        page.setContents(listOf(part("q\n")) + old + part("\nQ\n$body"))
        return written
    }

    /** PDF text runs left to right; readers turn right-to-left scripts back when text is copied or searched. */
    private fun visualOrder(s: String): String =
        if (Bidi.requiresBidi(s.toCharArray(), 0, s.length)) Bidi(s, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).writeReordered(Bidi.KEEP_BASE_COMBINING.toInt()) else s

    private companion object {
        const val FONT = "GlyphLessFont"
        const val KEY = "PMocr"
        const val GLYPH_WIDTH = 500
        val TO_UNICODE = """
            /CIDInit /ProcSet findresource begin
            12 dict begin
            begincmap
            /CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def
            /CMapName /Adobe-Identity-UCS def
            /CMapType 2 def
            1 begincodespacerange
            <0000> <FFFF>
            endcodespacerange
            1 beginbfrange
            <0000> <FFFF> <0000>
            endbfrange
            endcmap
            CMapName currentdict /CMap defineresource pop
            end
            end
        """.trimIndent()
    }
}
