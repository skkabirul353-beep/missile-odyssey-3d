package com.pdfmaster.docs.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val STROKE = 1.7f
private const val TONE = 0.2f
private const val PAGE =
    "M7.5 3h6.5l5 5v10.5a2.5 2.5 0 0 1-2.5 2.5h-9a2.5 2.5 0 0 1-2.5-2.5v-13a2.5 2.5 0 0 1 2.5-2.5z"
private const val FOLD = "M14 3v3.5a1.5 1.5 0 0 0 1.5 1.5h3.5"

private class Glyph(name: String, mirror: Boolean) {
    private val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror)
    private val ink = SolidColor(Color.Black)

    /** Outline in the one stroke width of the family. */
    fun line(d: String) { b.addPath(addPathNodes(d), stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }

    /** Soft fill below the outline. It takes the same tint, only lighter. */
    fun tone(d: String) { b.addPath(addPathNodes(d), fill = ink, fillAlpha = TONE) }
    fun both(d: String) { tone(d); line(d) }
    fun solid(d: String) { b.addPath(addPathNodes(d), PathFillType.EvenOdd, fill = ink) }
    fun page() { both(PAGE); line(FOLD) }
    fun build() = b.build()
}

private fun icon(name: String, mirror: Boolean = false, draw: Glyph.() -> Unit) = lazy(LazyThreadSafetyMode.NONE) { Glyph(name, mirror).apply(draw).build() }

/**
 * The icon family of PDF Master, drawn for this app on one 24-unit grid: outlines of 1.7 units with round ends, a soft
 * fill of the same colour for the object the icon is about, and a page with a folded corner wherever a document is meant.
 */
object Ic {
    // -------------------- Tools
    val Merge by icon("Merge") {
        both("M5.3 3h3.4a1.8 1.8 0 0 1 1.8 1.8v4.9a1.8 1.8 0 0 1 -1.8 1.8h-3.4a1.8 1.8 0 0 1 -1.8 -1.8v-4.9a1.8 1.8 0 0 1 1.8 -1.8z")
        both("M15.3 3h3.4a1.8 1.8 0 0 1 1.8 1.8v4.9a1.8 1.8 0 0 1 -1.8 1.8h-3.4a1.8 1.8 0 0 1 -1.8 -1.8v-4.9a1.8 1.8 0 0 1 1.8 -1.8z")
        line("M7 14.2c0 2.6 5 1.9 5 5M17 14.2c0 2.6-5 1.9-5 5v1.6M9.7 18.7l2.3 2.3 2.3-2.3")
    }
    val Split by icon("Split") {
        both("M9.8 2.8h4.4a1.8 1.8 0 0 1 1.8 1.8v5.1a1.8 1.8 0 0 1 -1.8 1.8h-4.4a1.8 1.8 0 0 1 -1.8 -1.8v-5.1a1.8 1.8 0 0 1 1.8 -1.8z")
        line("M12 14c0 2.5-5.5 1.8-5.5 6M12 14c0 2.5 5.5 1.8 5.5 6M4 18.6L6.5 21 9 18.6M15 18.6l2.5 2.4 2.5-2.4")
    }
    val Compress by icon("Compress") {
        both("M5.1 10.2h13.8a1.6 1.6 0 0 1 1.6 1.6v0.4a1.6 1.6 0 0 1 -1.6 1.6h-13.8a1.6 1.6 0 0 1 -1.6 -1.6v-0.4a1.6 1.6 0 0 1 1.6 -1.6z")
        line("M12 2.6v4.9M9.6 5.3L12 7.6l2.4-2.3M12 21.4v-4.9M9.6 18.7l2.4-2.3 2.4 2.3")
    }
    val Organize by icon("Organize") {
        both("M5.1 3.2h3.5a1.9 1.9 0 0 1 1.9 1.9v3.5a1.9 1.9 0 0 1 -1.9 1.9h-3.5a1.9 1.9 0 0 1 -1.9 -1.9v-3.5a1.9 1.9 0 0 1 1.9 -1.9z")
        line("M15.4 3.2h3.5a1.9 1.9 0 0 1 1.9 1.9v3.5a1.9 1.9 0 0 1 -1.9 1.9h-3.5a1.9 1.9 0 0 1 -1.9 -1.9v-3.5a1.9 1.9 0 0 1 1.9 -1.9z")
        line("M5.1 13.5h3.5a1.9 1.9 0 0 1 1.9 1.9v3.5a1.9 1.9 0 0 1 -1.9 1.9h-3.5a1.9 1.9 0 0 1 -1.9 -1.9v-3.5a1.9 1.9 0 0 1 1.9 -1.9z")
        line("M17.2 13.4v7.4M14.6 18.3l2.6 2.5 2.6-2.5")
    }
    val Annotate by icon("Annotate") {
        tone("M6.5 3h6L18 8v3l-8 8v2H6.5A2.5 2.5 0 0 1 4 18.5v-13A2.5 2.5 0 0 1 6.5 3z")
        line("M12.5 3h-6A2.5 2.5 0 0 0 4 5.5v13A2.5 2.5 0 0 0 6.5 21h8.8a2.5 2.5 0 0 0 2.4-2M8 8h5M8 11.8h2.6")
        both("M19.4 10.7l-7.7 7.7-3.4.9.9-3.4 7.7-7.7a1.77 1.77 0 0 1 2.5 2.5z")
    }
    val Form by icon("Form") {
        line(PAGE)
        line(FOLD)
        both("M8 11.2h3v3h-3z")
        line("M13.6 12.7h2.6M8 17.6h8.2M8 7.6h2.8")
    }
    val Print by icon("Print") {
        line("M7.2 8.2V4.4A1.4 1.4 0 0 1 8.6 3h6.8a1.4 1.4 0 0 1 1.4 1.4v3.8M7.2 16.6H5.6A2.4 2.4 0 0 1 3.2 14.2v-3.6a2.4 2.4 0 0 1 2.4-2.4h12.8a2.4 2.4 0 0 1 2.4 2.4v3.6a2.4 2.4 0 0 1-2.4 2.4h-1.6")
        both("M8.4 13.4h7.2a1.2 1.2 0 0 1 1.2 1.2v5.2a1.2 1.2 0 0 1 -1.2 1.2h-7.2a1.2 1.2 0 0 1 -1.2 -1.2v-5.2a1.2 1.2 0 0 1 1.2 -1.2z")
        line("M17.3 11.3v.1")
    }
    val Protect by icon("Protect") {
        both("M7.5 10.5h9a2.5 2.5 0 0 1 2.5 2.5v5.5a2.5 2.5 0 0 1 -2.5 2.5h-9a2.5 2.5 0 0 1 -2.5 -2.5v-5.5a2.5 2.5 0 0 1 2.5 -2.5z")
        line("M8 10.5V7.3a4 4 0 0 1 8 0v3.2M12 14.6v2.4")
    }
    val Unlock by icon("Unlock") {
        both("M7.5 10.5h9a2.5 2.5 0 0 1 2.5 2.5v5.5a2.5 2.5 0 0 1 -2.5 2.5h-9a2.5 2.5 0 0 1 -2.5 -2.5v-5.5a2.5 2.5 0 0 1 2.5 -2.5z")
        line("M8 10.5V7.3a4 4 0 0 1 7.7-1.5M12 14.6v2.4")
    }
    val ImagesToPdf by icon("ImagesToPdf") {
        line("M14.6 8.5V5.2A2.2 2.2 0 0 0 12.4 3H5.2A2.2 2.2 0 0 0 3 5.2v6.6A2.2 2.2 0 0 0 5.2 14h2.4M3.2 11.6l2.7-2.7 2 1.9")
        solid("M9.6 6.6a1.1 1.1 0 1 1 2.2 0a1.1 1.1 0 1 1 -2.2 0z")
        tone("M12.2 9.5h4.6L21 13.6V19a2 2 0 0 1-2 2h-6.8a2 2 0 0 1-2-2v-7.5a2 2 0 0 1 2-2z")
        line("M12.2 9.5h4.6L21 13.6V19a2 2 0 0 1-2 2h-6.8a2 2 0 0 1-2-2v-7.5a2 2 0 0 1 2-2zM16.6 9.7v2.6a1.3 1.3 0 0 0 1.3 1.3h3M13.3 17.3h4.4")
    }
    val PdfToImages by icon("PdfToImages") {
        line("M13.6 8V7.2L9.5 3H5a2 2 0 0 0-2 2v8.6a2 2 0 0 0 2 2h2.4M9.3 3.2v2.5a1.4 1.4 0 0 0 1.4 1.4h2.7")
        both("M12.2 10.5h6.6a2.2 2.2 0 0 1 2.2 2.2v6.1a2.2 2.2 0 0 1 -2.2 2.2h-6.6a2.2 2.2 0 0 1 -2.2 -2.2v-6.1a2.2 2.2 0 0 1 2.2 -2.2z")
        line("M10.3 18.6l2.9-2.9 2.3 2.2 2.2-2.2 3 2.9")
        solid("M16.7 13.8a1.1 1.1 0 1 1 2.2 0a1.1 1.1 0 1 1 -2.2 0z")
    }
    val ScanDoc by icon("ScanDoc") {
        line("M3.5 8.5V6A2.5 2.5 0 0 1 6 3.5h2.5M15.5 3.5H18A2.5 2.5 0 0 1 20.5 6v2.5M20.5 15.5V18a2.5 2.5 0 0 1-2.5 2.5h-2.5M8.5 20.5H6A2.5 2.5 0 0 1 3.5 18v-2.5")
        tone("M8.9 6.5h6.2a1.6 1.6 0 0 1 1.6 1.6v7.8a1.6 1.6 0 0 1 -1.6 1.6h-6.2a1.6 1.6 0 0 1 -1.6 -1.6v-7.8a1.6 1.6 0 0 1 1.6 -1.6z")
        line("M3 12h18M9.8 9.2h4.4")
    }
    val BlankPdf by icon("BlankPdf") {
        page()
        line("M12 11.3v6M9 14.3h6")
    }
    val IdCard by icon("IdCard") {
        both("M5.1 5h13.8a2.6 2.6 0 0 1 2.6 2.6v8.8a2.6 2.6 0 0 1 -2.6 2.6h-13.8a2.6 2.6 0 0 1 -2.6 -2.6v-8.8a2.6 2.6 0 0 1 2.6 -2.6z")
        line("M6.1 10.6a1.9 1.9 0 1 1 3.8 0a1.9 1.9 0 1 1 -3.8 0z")
        line("M5.3 15.9a2.8 2.8 0 0 1 5.4 0M14 9.7h4.2M14 12.6h4.2M14 15.5h2.4")
    }
    val ExtractText by icon("ExtractText") {
        page()
        line("M9 13.4v-1.3h6v1.3M12 12.1v5.3M10.9 17.4h2.2")
    }
    val Ocr by icon("Ocr") {
        line("M3.5 8.5V6A2.5 2.5 0 0 1 6 3.5h2.5M15.5 3.5H18A2.5 2.5 0 0 1 20.5 6v2.5M20.5 15.5V18a2.5 2.5 0 0 1-2.5 2.5h-2.5M8.5 20.5H6A2.5 2.5 0 0 1 3.5 18v-2.5")
        tone("M8.6 6.8h6.8a1.8 1.8 0 0 1 1.8 1.8v6.8a1.8 1.8 0 0 1 -1.8 1.8h-6.8a1.8 1.8 0 0 1 -1.8 -1.8v-6.8a1.8 1.8 0 0 1 1.8 -1.8z")
        line("M8.6 10V8.7h6.8V10M12 8.7v6.7M10.7 15.4h2.6")
    }
    val RotatePdf by icon("RotatePdf") {
        both("M9.8 10.5h4.9a1.8 1.8 0 0 1 1.8 1.8v6.9a1.8 1.8 0 0 1 -1.8 1.8h-4.9a1.8 1.8 0 0 1 -1.8 -1.8v-6.9a1.8 1.8 0 0 1 1.8 -1.8z")
        line("M4 11.5A8.3 8.3 0 0 1 19 7.2M19.6 3.2v4.3h-4.3")
    }
    val DeletePages by icon("DeletePages") {
        page()
        line("M9.8 12.4l4.4 4.4M14.2 12.4l-4.4 4.4")
    }
    val ExtractPages by icon("ExtractPages") {
        tone(PAGE)
        line("M19 10.5V8l-5-5H7.5A2.5 2.5 0 0 0 5 5.5v13A2.5 2.5 0 0 0 7.5 21H13")
        line(FOLD)
        line("M11.5 15.8h9.3M18 12.9l2.9 2.9-2.9 2.9")
    }
    val DuplicatePages by icon("DuplicatePages") {
        line("M15.5 5.3A2.3 2.3 0 0 0 13.3 3H6.3A2.3 2.3 0 0 0 4 5.3v9a2.3 2.3 0 0 0 2 2.2")
        both("M10.6 7.5h7.1a2.3 2.3 0 0 1 2.3 2.3v8.9a2.3 2.3 0 0 1 -2.3 2.3h-7.1a2.3 2.3 0 0 1 -2.3 -2.3v-8.9a2.3 2.3 0 0 1 2.3 -2.3z")
        line("M14.15 11.3v5.9M11.2 14.25h5.9")
    }
    val ReorderPages by icon("ReorderPages") {
        both("M5.3 3.5h5.4a1.8 1.8 0 0 1 1.8 1.8v3.4a1.8 1.8 0 0 1 -1.8 1.8h-5.4a1.8 1.8 0 0 1 -1.8 -1.8v-3.4a1.8 1.8 0 0 1 1.8 -1.8z")
        line("M5.3 13.5h5.4a1.8 1.8 0 0 1 1.8 1.8v3.4a1.8 1.8 0 0 1 -1.8 1.8h-5.4a1.8 1.8 0 0 1 -1.8 -1.8v-3.4a1.8 1.8 0 0 1 1.8 -1.8z")
        line("M18 4.5v15M15.6 6.9L18 4.5l2.4 2.4M15.6 17.1l2.4 2.4 2.4-2.4")
    }
    val CropPdf by icon("CropPdf") {
        tone("M7 7h7.5A2.5 2.5 0 0 1 17 9.5V17H9.5A2.5 2.5 0 0 1 7 14.5z")
        line("M7 2.5v12A2.5 2.5 0 0 0 9.5 17h12M2.5 7h12A2.5 2.5 0 0 1 17 9.5v12")
    }
    val AddBlank by icon("AddBlank") {
        tone("M5 2.8v3.4a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V2.8z")
        line("M5 2.8v3.4a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V2.8M5 21.2v-3.4a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v3.4M3 12h5M16 12h5M12 9.9v4.2M9.9 12h4.2")
    }
    val Nup by icon("Nup") {
        line("M6.1 2.8h11.8a2.6 2.6 0 0 1 2.6 2.6v13.2a2.6 2.6 0 0 1 -2.6 2.6h-11.8a2.6 2.6 0 0 1 -2.6 -2.6v-13.2a2.6 2.6 0 0 1 2.6 -2.6z")
        both("M7.6 5.9h2.3a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-2.3a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z")
        both("M14.1 5.9h2.3a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-2.3a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z")
        both("M7.6 13.1h2.3a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-2.3a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z")
        both("M14.1 13.1h2.3a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1h-2.3a1 1 0 0 1 -1 -1v-3a1 1 0 0 1 1 -1z")
    }
    val CustomLayout by icon("CustomLayout") {
        line("M6.1 2.8h11.8a2.6 2.6 0 0 1 2.6 2.6v13.2a2.6 2.6 0 0 1 -2.6 2.6h-11.8a2.6 2.6 0 0 1 -2.6 -2.6v-13.2a2.6 2.6 0 0 1 2.6 -2.6z")
        tone("M3.5 9.5h9v11.7H6.1a2.6 2.6 0 0 1-2.6-2.6z")
        line("M3.5 9.5h17M12.5 9.5v11.7M12.5 15.2h8")
    }
    val Booklet by icon("Booklet") {
        tone("M12 6.2C9.8 4.7 7 4.2 3.5 4.4A1 1 0 0 0 2.6 5.4v12a1 1 0 0 0 1 1c3.3-.2 6.2.4 8.4 1.9z")
        line("M12 6.2C9.8 4.7 7 4.2 3.5 4.4a1 1 0 0 0-.9 1v12a1 1 0 0 0 1 1c3.3-.2 6.2.4 8.4 1.9 2.2-1.5 5.1-2.1 8.4-1.9a1 1 0 0 0 1-1v-12a1 1 0 0 0-.9-1c-3.5-.2-6.3.3-8.5 1.8zM12 6.2v14.1M5.7 8.2c1.4 0 2.6.2 3.6.6M5.7 11.7c1.4 0 2.6.2 3.6.6")
    }
    val Batch by icon("Batch") {
        line("M8.5 2.9h7M6.5 6h11")
        both("M6.9 9h10.2a2.4 2.4 0 0 1 2.4 2.4v7.2a2.4 2.4 0 0 1 -2.4 2.4h-10.2a2.4 2.4 0 0 1 -2.4 -2.4v-7.2a2.4 2.4 0 0 1 2.4 -2.4z")
        line("M10.5 12.4v5.2l4.3-2.6z")
    }
    val Sign by icon("Sign") {
        line("M3 14.5c2.2-6 4.6-9.7 6-8.9 1.7 1-3.2 9.6-1.7 10.2 1.3.5 2.6-4.2 4.1-3.8 1 .3-.4 2.9.7 3.2 1 .2 1.9-1.5 2.9-1.5")
        line("M3.5 20h17")
        both("M20.6 6.6l-4.4 4.4-2.3.6.6-2.3 4.4-4.4a1.2 1.2 0 0 1 1.7 1.7z")
    }
    val Properties by icon("Properties") {
        page()
        line("M12 13.3v4.2M12 10.7v.1")
    }
    val Metadata by icon("Metadata") {
        both("M3.5 5.5v6a2 2 0 0 0 .6 1.4l7.6 7.6a2 2 0 0 0 2.8 0l6-6a2 2 0 0 0 0-2.8l-7.6-7.6a2 2 0 0 0-1.4-.6h-6a2 2 0 0 0-2 2z")
        solid("M6.6 7.9a1.3 1.3 0 1 1 2.6 0a1.3 1.3 0 1 1 -2.6 0z")
        line("M10.6 13.4l3.4-3.4M13.2 16l2.2-2.2")
    }
    val Watermark by icon("Watermark") {
        page()
        both("M12 10.6c1.9 2 2.9 3.3 2.9 4.5a2.9 2.9 0 0 1-5.8 0c0-1.2 1-2.5 2.9-4.5z")
    }
    val PageNumbers by icon("PageNumbers") {
        page()
        line("M10.7 11.6l-.9 6.2M14.2 11.6l-.9 6.2M8.8 13.5h6.5M8.5 15.9H15")
    }
    val HeaderFooter by icon("HeaderFooter") {
        line("M7 2.8h10a2.5 2.5 0 0 1 2.5 2.5v13.4a2.5 2.5 0 0 1 -2.5 2.5h-10a2.5 2.5 0 0 1 -2.5 -2.5v-13.4a2.5 2.5 0 0 1 2.5 -2.5z")
        tone("M7 2.8h10a2.5 2.5 0 0 1 2.5 2.5v2.2h-15V5.3A2.5 2.5 0 0 1 7 2.8zM4.5 16.5h15v2.2a2.5 2.5 0 0 1-2.5 2.5H7a2.5 2.5 0 0 1-2.5-2.5z")
        line("M4.5 7.5h15M4.5 16.5h15M8 10.7h8M8 13.3h5")
    }
    val Grayscale by icon("Grayscale") {
        line("M3.2 12a8.8 8.8 0 1 1 17.6 0a8.8 8.8 0 1 1 -17.6 0z")
        solid("M12 3.2a8.8 8.8 0 0 1 0 17.6z")
    }
    val Searchable by icon("Searchable") {
        tone(PAGE)
        line("M19 9.5V8l-5-5H7.5A2.5 2.5 0 0 0 5 5.5v13A2.5 2.5 0 0 0 7.5 21H11")
        line(FOLD)
        line("M12.5 15.7a3.2 3.2 0 1 1 6.4 0a3.2 3.2 0 1 1 -6.4 0z")
        line("M18.1 18.1l2.9 2.9M8.4 11.2h3.4")
    }
    val Repair by icon("Repair") {
        both("M14.9 6.1a4.6 4.6 0 0 0-6 6L3.7 17.3a2.15 2.15 0 0 0 3 3l5.2-5.2a4.6 4.6 0 0 0 6-6L15 12l-2.6-.4L12 9z")
    }

    // -------------------- Navigation
    val Home by icon("Home") {
        line("M4 10.6v7.9A2.5 2.5 0 0 0 6.5 21h11a2.5 2.5 0 0 0 2.5-2.5v-7.9a2.5 2.5 0 0 0-.9-1.9l-5.5-4.7a2.5 2.5 0 0 0-3.2 0L4.9 8.7a2.5 2.5 0 0 0-.9 1.9zM9.5 21v-4.5a2.5 2.5 0 0 1 5 0V21")
    }
    val HomeOn by icon("HomeOn") {
        solid("M4 10.6v7.9A2.5 2.5 0 0 0 6.5 21h2.4v-4a3.1 3.1 0 0 1 6.2 0v4h2.4a2.5 2.5 0 0 0 2.5-2.5v-7.9a2.5 2.5 0 0 0-.9-1.9l-5.5-4.7a2.5 2.5 0 0 0-3.2 0L4.9 8.7a2.5 2.5 0 0 0-.9 1.9z")
    }
    val Tools by icon("Tools") {
        line("M5.5 3.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM5.5 13.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM15.5 13.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM13.4 7a3.6 3.6 0 1 1 7.2 0a3.6 3.6 0 1 1 -7.2 0z")
    }
    val ToolsOn by icon("ToolsOn") {
        solid("M5.3 3h3.4a2.3 2.3 0 0 1 2.3 2.3v3.4a2.3 2.3 0 0 1 -2.3 2.3h-3.4a2.3 2.3 0 0 1 -2.3 -2.3v-3.4a2.3 2.3 0 0 1 2.3 -2.3zM5.3 13h3.4a2.3 2.3 0 0 1 2.3 2.3v3.4a2.3 2.3 0 0 1 -2.3 2.3h-3.4a2.3 2.3 0 0 1 -2.3 -2.3v-3.4a2.3 2.3 0 0 1 2.3 -2.3zM15.3 13h3.4a2.3 2.3 0 0 1 2.3 2.3v3.4a2.3 2.3 0 0 1 -2.3 2.3h-3.4a2.3 2.3 0 0 1 -2.3 -2.3v-3.4a2.3 2.3 0 0 1 2.3 -2.3zM12.8 7a4.2 4.2 0 1 1 8.4 0a4.2 4.2 0 1 1 -8.4 0z")
    }
    val Files by icon("Files") {
        line("M3.5 7v10.5A2.5 2.5 0 0 0 6 20h12a2.5 2.5 0 0 0 2.5-2.5v-8A2.5 2.5 0 0 0 18 7h-5.2a2 2 0 0 1-1.5-.7l-1.2-1.4A2.5 2.5 0 0 0 8.2 4H6a2.5 2.5 0 0 0-2.5 2.5zM3.5 10.5h17")
    }
    val FilesOn by icon("FilesOn") {
        solid("M3.5 9.7V6.5A2.5 2.5 0 0 1 6 4h2.2a2.5 2.5 0 0 1 1.9.9l1.2 1.4a2 2 0 0 0 1.5.7H18a2.5 2.5 0 0 1 2.5 2.5v.2zM3.5 11.4h17v6.1A2.5 2.5 0 0 1 18 20H6a2.5 2.5 0 0 1-2.5-2.5z")
    }
    val Settings by icon("Settings") {
        line("M10.51 5.06L10.76 2.78L13.24 2.78L13.49 5.06L15.85 6.04L17.64 4.61L19.39 6.36L17.96 8.15L18.94 10.51L21.22 10.76L21.22 13.24L18.94 13.49L17.96 15.85L19.39 17.64L17.64 19.39L15.85 17.96L13.49 18.94L13.24 21.22L10.76 21.22L10.51 18.94L8.15 17.96L6.36 19.39L4.61 17.64L6.04 15.85L5.06 13.49L2.78 13.24L2.78 10.76L5.06 10.51L6.04 8.15L4.61 6.36L6.36 4.61L8.15 6.04z")
        line("M9 12a3 3 0 1 1 6 0a3 3 0 1 1 -6 0z")
    }
    val SettingsOn by icon("SettingsOn") {
        solid("M10.51 5.06L10.76 2.78L13.24 2.78L13.49 5.06L15.85 6.04L17.64 4.61L19.39 6.36L17.96 8.15L18.94 10.51L21.22 10.76L21.22 13.24L18.94 13.49L17.96 15.85L19.39 17.64L17.64 19.39L15.85 17.96L13.49 18.94L13.24 21.22L10.76 21.22L10.51 18.94L8.15 17.96L6.36 19.39L4.61 17.64L6.04 15.85L5.06 13.49L2.78 13.24L2.78 10.76L5.06 10.51L6.04 8.15L4.61 6.36L6.36 4.61L8.15 6.04zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z")
    }

    // -------------------- Interface
    val Back by icon("Back", true) {
        line("M20 12H4.5M10.5 5.5L4 12l6.5 6.5")
    }
    val Close by icon("Close") {
        line("M6 6l12 12M18 6L6 18")
    }
    val Search by icon("Search") {
        line("M4 10.8a6.8 6.8 0 1 1 13.6 0a6.8 6.8 0 1 1 -13.6 0z")
        line("M15.8 15.8L20.5 20.5")
    }
    val SearchOff by icon("SearchOff") {
        line("M4 10.8a6.8 6.8 0 1 1 13.6 0a6.8 6.8 0 1 1 -13.6 0z")
        line("M15.8 15.8L20.5 20.5M8.6 8.6l4.4 4.4M13 8.6l-4.4 4.4")
    }
    val More by icon("More") {
        solid("M10.3 5a1.7 1.7 0 1 1 3.4 0a1.7 1.7 0 1 1 -3.4 0zM10.3 12a1.7 1.7 0 1 1 3.4 0a1.7 1.7 0 1 1 -3.4 0zM10.3 19a1.7 1.7 0 1 1 3.4 0a1.7 1.7 0 1 1 -3.4 0z")
    }
    val MoreTools by icon("MoreTools") {
        solid("M3.2 12a1.8 1.8 0 1 1 3.6 0a1.8 1.8 0 1 1 -3.6 0zM10.2 12a1.8 1.8 0 1 1 3.6 0a1.8 1.8 0 1 1 -3.6 0zM17.2 12a1.8 1.8 0 1 1 3.6 0a1.8 1.8 0 1 1 -3.6 0z")
    }
    val Share by icon("Share") {
        both("M3.4 12a2.6 2.6 0 1 1 5.2 0a2.6 2.6 0 1 1 -5.2 0zM14.9 5.5a2.6 2.6 0 1 1 5.2 0a2.6 2.6 0 1 1 -5.2 0zM14.9 18.5a2.6 2.6 0 1 1 5.2 0a2.6 2.6 0 1 1 -5.2 0z")
        line("M8.3 10.8l6.9-4M8.3 13.2l6.9 4")
    }
    val Undo by icon("Undo", true) {
        line("M8 4.5L4 8.5l4 4M4.5 8.5H14a5.5 5.5 0 0 1 0 11H9")
    }
    val Redo by icon("Redo", true) {
        line("M16 4.5l4 4-4 4M19.5 8.5H10a5.5 5.5 0 0 0 0 11h5")
    }
    val ChevronLeft by icon("ChevronLeft", true) {
        line("M14.5 5.5L8 12l6.5 6.5")
    }
    val ChevronRight by icon("ChevronRight", true) {
        line("M9.5 5.5L16 12l-6.5 6.5")
    }
    val ChevronUp by icon("ChevronUp") {
        line("M5.5 14.8L12 8.3l6.5 6.5")
    }
    val ChevronDown by icon("ChevronDown") {
        line("M5.5 9.2L12 15.7l6.5-6.5")
    }
    val Check by icon("Check") {
        line("M5 12.8l4.7 4.7L19.5 7")
    }
    val CheckCircle by icon("CheckCircle") {
        both("M3 12a9 9 0 1 1 18 0a9 9 0 1 1 -18 0z")
        line("M8 12.4l2.8 2.8 5.3-5.8")
    }
    val Info by icon("Info") {
        both("M3 12a9 9 0 1 1 18 0a9 9 0 1 1 -18 0z")
        line("M12 11.2v5M12 7.8v.1")
    }
    val Warning by icon("Warning") {
        both("M10.3 4.6L2.9 17.3a2 2 0 0 0 1.7 3h14.8a2 2 0 0 0 1.7-3L13.7 4.6a2 2 0 0 0-3.4 0z")
        line("M12 9.3v4.2M12 16.7v.1")
    }
    val Error by icon("Error") {
        both("M3 12a9 9 0 1 1 18 0a9 9 0 1 1 -18 0z")
        line("M9 9l6 6M15 9l-6 6")
    }
    val Eye by icon("Eye") {
        both("M2.5 12C4.5 8 7.9 5.8 12 5.8S19.5 8 21.5 12c-2 4-5.4 6.2-9.5 6.2S4.5 16 2.5 12z")
        line("M9.1 12a2.9 2.9 0 1 1 5.8 0a2.9 2.9 0 1 1 -5.8 0z")
    }
    val EyeOff by icon("EyeOff") {
        line("M6.3 7.3C4.7 8.4 3.4 10 2.5 12c2 4 5.4 6.2 9.5 6.2 1.8 0 3.4-.4 4.9-1.2M10 6c.6-.1 1.3-.2 2-.2 4.1 0 7.5 2.2 9.5 6.2-.6 1.2-1.3 2.2-2.2 3.1M4 4l16 16")
    }
    val Star by icon("Star") {
        line("M12 3.4l2.6 5.5 6 .8-4.4 4.2 1.1 6-5.3-2.9-5.3 2.9 1.1-6L3.4 9.7l6-.8z")
    }
    val StarOn by icon("StarOn") {
        solid("M12 3.4l2.6 5.5 6 .8-4.4 4.2 1.1 6-5.3-2.9-5.3 2.9 1.1-6L3.4 9.7l6-.8z")
        line("M12 3.4l2.6 5.5 6 .8-4.4 4.2 1.1 6-5.3-2.9-5.3 2.9 1.1-6L3.4 9.7l6-.8z")
    }
    val Add by icon("Add") {
        line("M12 5v14M5 12h14")
    }
    val Minus by icon("Minus") {
        line("M5 12h14")
    }
    val Edit by icon("Edit") {
        both("M19.3 8.1L8.7 18.7 4 20l1.3-4.7L15.9 4.7a2.4 2.4 0 0 1 3.4 3.4z")
        line("M14 6.6l3.4 3.4")
    }
    val Delete by icon("Delete") {
        tone("M6 7.5l.8 11.2A2.5 2.5 0 0 0 9.3 21h5.4a2.5 2.5 0 0 0 2.5-2.3L18 7.5z")
        line("M6 7.5l.8 11.2A2.5 2.5 0 0 0 9.3 21h5.4a2.5 2.5 0 0 0 2.5-2.3L18 7.5")
        line("M4 7.5h16M9 7.2V5a1.8 1.8 0 0 1 1.8-1.8h2.4A1.8 1.8 0 0 1 15 5v2.2")
        line("M10.2 11.5v5M13.8 11.5v5")
    }
    val DeleteForever by icon("DeleteForever") {
        tone("M6 7.5l.8 11.2A2.5 2.5 0 0 0 9.3 21h5.4a2.5 2.5 0 0 0 2.5-2.3L18 7.5z")
        line("M6 7.5l.8 11.2A2.5 2.5 0 0 0 9.3 21h5.4a2.5 2.5 0 0 0 2.5-2.3L18 7.5")
        line("M4 7.5h16M9 7.2V5a1.8 1.8 0 0 1 1.8-1.8h2.4A1.8 1.8 0 0 1 15 5v2.2")
        line("M10.2 12.2l3.6 3.6M13.8 12.2l-3.6 3.6")
    }
    val Restore by icon("Restore") {
        tone("M6 7.5l.8 11.2A2.5 2.5 0 0 0 9.3 21h5.4a2.5 2.5 0 0 0 2.5-2.3L18 7.5z")
        line("M6 7.5l.8 11.2A2.5 2.5 0 0 0 9.3 21h5.4a2.5 2.5 0 0 0 2.5-2.3L18 7.5")
        line("M4 7.5h16M9 7.2V5a1.8 1.8 0 0 1 1.8-1.8h2.4A1.8 1.8 0 0 1 15 5v2.2")
        line("M12 17v-5M9.8 13.8L12 11.6l2.2 2.2")
    }
    val Copy by icon("Copy") {
        line("M15.5 5.3A2.3 2.3 0 0 0 13.2 3H6.3A2.3 2.3 0 0 0 4 5.3v9a2.3 2.3 0 0 0 2 2.3")
        both("M10.6 7.5h7.1a2.3 2.3 0 0 1 2.3 2.3v8.9a2.3 2.3 0 0 1 -2.3 2.3h-7.1a2.3 2.3 0 0 1 -2.3 -2.3v-8.9a2.3 2.3 0 0 1 2.3 -2.3z")
    }
    val SelectAll by icon("SelectAll") {
        both("M7 3.5h10a3.5 3.5 0 0 1 3.5 3.5v10a3.5 3.5 0 0 1 -3.5 3.5h-10a3.5 3.5 0 0 1 -3.5 -3.5v-10a3.5 3.5 0 0 1 3.5 -3.5z")
        line("M8 12.3l2.8 2.8 5.3-5.8")
    }
    val Deselect by icon("Deselect") {
        line("M7 3.5h10a3.5 3.5 0 0 1 3.5 3.5v10a3.5 3.5 0 0 1 -3.5 3.5h-10a3.5 3.5 0 0 1 -3.5 -3.5v-10a3.5 3.5 0 0 1 3.5 -3.5z")
        line("M8.5 12h7")
    }
    val Sort by icon("Sort", true) {
        line("M4 6.5h11M4 12h7.5M4 17.5h4.5M17.5 8.5v10M14.7 15.9l2.8 2.8 2.8-2.8")
    }
    val Grid by icon("Grid") {
        line("M5.5 3.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM15.5 3.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM5.5 13.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM15.5 13.5h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z")
    }
    val List by icon("List", true) {
        line("M4.8 4h1.9a1.3 1.3 0 0 1 1.3 1.3v1.9a1.3 1.3 0 0 1 -1.3 1.3h-1.9a1.3 1.3 0 0 1 -1.3 -1.3v-1.9a1.3 1.3 0 0 1 1.3 -1.3zM4.8 15.5h1.9a1.3 1.3 0 0 1 1.3 1.3v1.9a1.3 1.3 0 0 1 -1.3 1.3h-1.9a1.3 1.3 0 0 1 -1.3 -1.3v-1.9a1.3 1.3 0 0 1 1.3 -1.3z")
        line("M11.5 6.3h9M11.5 17.8h9M3.5 12h17")
    }
    val FolderOpen by icon("FolderOpen") {
        tone("M3.5 18l2.3-6.3a2 2 0 0 1 1.9-1.3H20a1.5 1.5 0 0 1 1.4 2l-2 5.9a2.5 2.5 0 0 1-2.4 1.7H6A2.5 2.5 0 0 1 3.5 18z")
        line("M3.5 18V6.5A2.5 2.5 0 0 1 6 4h2.2a2.5 2.5 0 0 1 1.9.9l1.2 1.4a2 2 0 0 0 1.5.7H17a2.5 2.5 0 0 1 2.5 2.5v.9M3.5 17.5A2.5 2.5 0 0 0 6 20h11a2.5 2.5 0 0 0 2.4-1.7l2-5.9a1.5 1.5 0 0 0-1.4-2H7.7a2 2 0 0 0-1.9 1.3z")
    }
    val Save by icon("Save") {
        line("M12 3.5v11M7.5 10.3L12 14.8l4.5-4.5")
        tone("M3.5 15v3A2.5 2.5 0 0 0 6 20.5h12a2.5 2.5 0 0 0 2.5-2.5v-3h-3.5a2 2 0 0 0-1.7 1l-.3.5a2 2 0 0 1-1.7 1h-2.6a2 2 0 0 1-1.7-1l-.3-.5a2 2 0 0 0-1.7-1z")
        line("M3.5 15v3A2.5 2.5 0 0 0 6 20.5h12a2.5 2.5 0 0 0 2.5-2.5v-3")
    }
    val OpenExternal by icon("OpenExternal", true) {
        line("M10.5 4.5H6.5A2.5 2.5 0 0 0 4 7v10.5A2.5 2.5 0 0 0 6.5 20H17a2.5 2.5 0 0 0 2.5-2.5v-4M14.5 4H20v5.5M19.7 4.3L11 13")
    }
    val Refresh by icon("Refresh") {
        line("M19.7 10.2A8 8 0 1 0 20 13M20 5.5v5h-5")
    }
    val Reset by icon("Reset") {
        line("M4.3 10.2A8 8 0 1 1 4 13M4 5.5v5h5")
    }
    val Recent by icon("Recent") {
        both("M3.2 12a8.8 8.8 0 1 1 17.6 0a8.8 8.8 0 1 1 -17.6 0z")
        line("M12 7v5.3l3.5 2")
    }
    val Camera by icon("Camera") {
        both("M6 7h1.7a2 2 0 0 0 1.7-.9l.6-1a2 2 0 0 1 1.7-.9h.6a2 2 0 0 1 1.7.9l.6 1a2 2 0 0 0 1.7.9H18a2.5 2.5 0 0 1 2.5 2.5V17a2.5 2.5 0 0 1-2.5 2.5H6A2.5 2.5 0 0 1 3.5 17V9.5A2.5 2.5 0 0 1 6 7z")
        line("M8.7 13a3.3 3.3 0 1 1 6.6 0a3.3 3.3 0 1 1 -6.6 0z")
    }
    val CameraAdd by icon("CameraAdd") {
        tone("M6 7h1.7a2 2 0 0 0 1.7-.9l.6-1a2 2 0 0 1 1.7-.9h1.3V9h3.5v1.5h4V17a2.5 2.5 0 0 1-2.5 2.5H6A2.5 2.5 0 0 1 3.5 17V9.5A2.5 2.5 0 0 1 6 7z")
        line("M12.5 4.2h-.8a2 2 0 0 0-1.7.9l-.6 1A2 2 0 0 1 7.7 7H6a2.5 2.5 0 0 0-2.5 2.5V17A2.5 2.5 0 0 0 6 19.5h12a2.5 2.5 0 0 0 2.5-2.5v-5.5M18.5 3v6M15.5 6h6")
        line("M8.7 13a3.3 3.3 0 1 1 6.6 0a3.3 3.3 0 1 1 -6.6 0z")
    }
    val Flash by icon("Flash") {
        both("M13 2.8L5.5 13.5H11l-1 7.7 7.5-10.7H12z")
    }
    val FlashOff by icon("FlashOff") {
        line("M13 2.8L9.7 7.5M7.6 10.5l-2.1 3H11l-1 7.7 4.2-6M15.7 13l1.8-2.5h-3.8M4 4l16 16")
    }
    val Fullscreen by icon("Fullscreen") {
        line("M4 9V6.5A2.5 2.5 0 0 1 6.5 4H9M15 4h2.5A2.5 2.5 0 0 1 20 6.5V9M20 15v2.5a2.5 2.5 0 0 1-2.5 2.5H15M9 20H6.5A2.5 2.5 0 0 1 4 17.5V15")
    }
    val FitWidth by icon("FitWidth") {
        line("M3 4v16M21 4v16M6.5 12h11M9 9.3L6.3 12 9 14.7M15 9.3l2.7 2.7-2.7 2.7")
    }
    val FitPage by icon("FitPage") {
        both("M9.1 6.5h5.8a1.6 1.6 0 0 1 1.6 1.6v7.8a1.6 1.6 0 0 1 -1.6 1.6h-5.8a1.6 1.6 0 0 1 -1.6 -1.6v-7.8a1.6 1.6 0 0 1 1.6 -1.6z")
        line("M4 8V5.5A2 2 0 0 1 5.5 3.5H7M17 3.5h1.5A2 2 0 0 1 20 5.5V8M20 16v2.5a2 2 0 0 1-1.5 2H17M7 20.5H5.5a2 2 0 0 1-1.5-2V16")
    }
    val ActualSize by icon("ActualSize") {
        line("M5.5 5h13a2.5 2.5 0 0 1 2.5 2.5v9a2.5 2.5 0 0 1 -2.5 2.5h-13a2.5 2.5 0 0 1 -2.5 -2.5v-9a2.5 2.5 0 0 1 2.5 -2.5z")
        line("M7 9.8l1.5-1v6.4M15.5 9.8l1.5-1v6.4M12 10.3v.1M12 13.8v.1")
    }
    val SwapHoriz by icon("SwapHoriz") {
        line("M4 8.5h15M15.5 5L19 8.5 15.5 12M20 15.5H5M8.5 12L5 15.5 8.5 19")
    }
    val SwapVert by icon("SwapVert") {
        line("M8.5 4v15M5 15.5L8.5 19l3.5-3.5M15.5 20V5M12 8.5L15.5 5 19 8.5")
    }
    val Contents by icon("Contents", true) {
        line("M8.5 6h12M8.5 12h12M8.5 18h12")
        solid("M3.2 6a1.3 1.3 0 1 1 2.6 0a1.3 1.3 0 1 1 -2.6 0zM3.2 12a1.3 1.3 0 1 1 2.6 0a1.3 1.3 0 1 1 -2.6 0zM3.2 18a1.3 1.3 0 1 1 2.6 0a1.3 1.3 0 1 1 -2.6 0z")
    }
    val Pages by icon("Pages") {
        both("M9.5 4h5a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-5a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z")
        line("M3 7v10M21 7v10")
    }
    val Tune by icon("Tune") {
        line("M4 7.5h7M17 7.5h3M4 16.5h3M13 16.5h7")
        both("M11.4 7.5a2.6 2.6 0 1 1 5.2 0a2.6 2.6 0 1 1 -5.2 0zM7.4 16.5a2.6 2.6 0 1 1 5.2 0a2.6 2.6 0 1 1 -5.2 0z")
    }
    val Language by icon("Language") {
        both("M3.2 12a8.8 8.8 0 1 1 17.6 0a8.8 8.8 0 1 1 -17.6 0z")
        line("M3.5 12h17M12 3.2c2.5 2.5 3.7 5.4 3.7 8.8S14.5 18.3 12 20.8c-2.5-2.5-3.7-5.4-3.7-8.8S9.5 5.7 12 3.2z")
    }
    val Shield by icon("Shield") {
        both("M12 3l7 2.6v5.6c0 4.5-2.9 7.8-7 9.8-4.1-2-7-5.3-7-9.8V5.6z")
        line("M8.7 11.8l2.4 2.4 4.3-4.7")
    }
    val Licence by icon("Licence") {
        page()
        line("M9 12h6M9 15h6M9 18h3")
    }
    val Campaign by icon("Campaign") {
        both("M4.5 10v4a1.5 1.5 0 0 0 1.5 1.5h2.5L17 19.5v-15L8.5 8.5H6A1.5 1.5 0 0 0 4.5 10z")
        line("M8 15.5l1 4.3M19.8 9.8a4 4 0 0 1 0 4.4")
    }
    val Drag by icon("Drag") {
        solid("M7.5 6a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0zM13.5 6a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0zM7.5 12a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0zM13.5 12a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0zM7.5 18a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0zM13.5 18a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0z")
    }
    val RotateLeft by icon("RotateLeft") {
        line("M4.5 11.5A7.7 7.7 0 1 1 7 18.3M4 6.5v5h5")
    }
    val RotateRight by icon("RotateRight") {
        line("M19.5 11.5A7.7 7.7 0 1 0 17 18.3M20 6.5v5h-5")
    }
    val Range by icon("Range") {
        line("M9.8 4.5L8 19.5M16 4.5l-1.8 15M4.8 9h15M4.2 15h15")
    }
    val MoveTo by icon("MoveTo") {
        line("M4 6h16M4 18h16M12 9v6M9.7 12.7L12 15l2.3-2.3")
    }
    val Replace by icon("Replace") {
        both("M5.5 8h5a2 2 0 0 1 2 2v8.5a2 2 0 0 1 -2 2h-5a2 2 0 0 1 -2 -2v-8.5a2 2 0 0 1 2 -2z")
        line("M9 4.5h7.5A3.5 3.5 0 0 1 20 8v6M17.2 11.5L20 14.3l2.8-2.8")
    }
    val InsertPdf by icon("InsertPdf") {
        page()
        line("M12 17.5v-6M9.5 14L12 11.5l2.5 2.5")
    }
    val Wand by icon("Wand") {
        tone("M13 8.5l2.5 2.5L6.5 20a1.77 1.77 0 0 1-2.5-2.5z")
        line("M13 8.5l2.5 2.5L6.5 20A1.77 1.77 0 0 1 4 17.5zM17.5 3v3M16 4.5h3M20 10v2M19 11h2M10 3.5v2M9 4.5h2")
    }
    val Reverse by icon("Reverse") {
        line("M4 7h12M4 12h8M4 17h12M19.5 9v8M17 14.7l2.5 2.5 2.5-2.5")
    }
    val Scissors by icon("Scissors") {
        line("M3.8 6.5a2.7 2.7 0 1 1 5.4 0a2.7 2.7 0 1 1 -5.4 0zM3.8 17.5a2.7 2.7 0 1 1 5.4 0a2.7 2.7 0 1 1 -5.4 0z")
        line("M8.8 8l11.2 8.5M8.8 16L20 7.5")
    }
    val Protected by icon("Protected") {
        page()
        line("M10 13.8v-1.2a2 2 0 0 1 4 0v1.2")
        solid("M10 13.7h4a1 1 0 0 1 1 1v2.2a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-2.2a1 1 0 0 1 1 -1z")
    }
    val Document by icon("Document") {
        page()
        line("M9 12.5h6M9 16h4")
    }
    val Zip by icon("Zip") {
        page()
        line("M12 10.5v.1M12 13v.1M12 15.5v2")
    }

    // -------------------- Annotation tools
    val Hand by icon("Hand") {
        both("M8 12.5V6a1.5 1.5 0 0 1 3 0v5-6.5a1.5 1.5 0 0 1 3 0V11 6a1.5 1.5 0 0 1 3 0v8.5a6.5 6.5 0 0 1-6.5 6.5c-2.4 0-3.8-1-5-2.9L3.7 14a1.5 1.5 0 0 1 2.5-1.6L8 14.8z")
    }
    val Cursor by icon("Cursor") {
        both("M5.3 4.2l13.6 5.4a.8.8 0 0 1-.1 1.5l-5.4 1.7-2.1 5.5a.8.8 0 0 1-1.5-.1L4.2 5.3a.8.8 0 0 1 1.1-1.1z")
        line("M14 13.5l5.5 5.5")
    }
    val Text by icon("Text") {
        line("M5 7.5V5h14v2.5M12 5v14M9 19h6")
    }
    val Pen by icon("Pen") {
        both("M14.5 5.5l4 4L9 19l-5 1 1-5z")
        line("M12 20c2.5 0 2.5-1.8 4.5-1.8S19 20 21 20")
    }
    val Highlighter by icon("Highlighter") {
        both("M10 13.5l-1.5 3 1 1 3-1.5L20 8.5a1.8 1.8 0 0 0 0-2.5l-1-1a1.8 1.8 0 0 0-2.5 0z")
        line("M4 20.5h9")
        tone("M4 18.8h9a1 1 0 0 1 1 1v1a1 1 0 0 1 -1 1h-9a1 1 0 0 1 -1 -1v-1a1 1 0 0 1 1 -1z")
    }
    val Underline by icon("Underline") {
        line("M7 4v6.5a5 5 0 0 0 10 0V4M5 20h14")
    }
    val Strike by icon("Strike") {
        line("M4 12h16M16.5 7.5C16 5.7 14.3 4.5 12 4.5c-2.6 0-4.5 1.4-4.5 3.5 0 1.9 1.4 2.9 3 3.5M7.3 16c.5 2.1 2.3 3.5 4.9 3.5 2.7 0 4.6-1.4 4.6-3.7 0-.9-.3-1.6-.8-2.2")
    }
    val Eraser by icon("Eraser") {
        both("M8.5 19.5l-4.3-4.3a2 2 0 0 1 0-2.8l7.9-7.9a2 2 0 0 1 2.8 0l4.6 4.6a2 2 0 0 1 0 2.8l-7.6 7.6z")
        line("M8.2 8.5l7.3 7.3M8.5 19.5h11.5")
    }
    val Picture by icon("Picture") {
        both("M6.1 4.5h11.8a2.6 2.6 0 0 1 2.6 2.6v9.8a2.6 2.6 0 0 1 -2.6 2.6h-11.8a2.6 2.6 0 0 1 -2.6 -2.6v-9.8a2.6 2.6 0 0 1 2.6 -2.6z")
        line("M3.8 16.5l4.7-4.7 4 3.8 2.8-2.8 5 4.7")
        solid("M14 9a1.5 1.5 0 1 1 3 0a1.5 1.5 0 1 1 -3 0z")
    }
    val Note by icon("Note") {
        both("M6 3.5h12A2.5 2.5 0 0 1 20.5 6v8.5l-6 6H6A2.5 2.5 0 0 1 3.5 18V6A2.5 2.5 0 0 1 6 3.5z")
        line("M20.3 14.5H17a2.5 2.5 0 0 0-2.5 2.5v3.3M7.5 8.5h9M7.5 12h5")
    }
    val Rectangle by icon("Rectangle") {
        line("M5 5.5h14a1.5 1.5 0 0 1 1.5 1.5v10a1.5 1.5 0 0 1 -1.5 1.5h-14a1.5 1.5 0 0 1 -1.5 -1.5v-10a1.5 1.5 0 0 1 1.5 -1.5z")
    }
    val Circle by icon("Circle") {
        line("M3.7 12a8.3 8.3 0 1 1 16.6 0a8.3 8.3 0 1 1 -16.6 0z")
    }
    val Arrow by icon("Arrow") {
        line("M5 19L19 5M10 5h9v9")
    }
    val Line by icon("Line") {
        line("M5 19L19 5")
    }

    // -------------------- Settings
    val Sun by icon("Sun") {
        both("M8 12a4 4 0 1 1 8 0a4 4 0 1 1 -8 0z")
        line("M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M18.7 5.3l-1.4 1.4M6.7 17.3l-1.4 1.4")
    }
    val Moon by icon("Moon") {
        both("M20 14.5A8.5 8.5 0 0 1 9.5 4 8.5 8.5 0 1 0 20 14.5z")
    }
    val Auto by icon("Auto") {
        line("M3.2 12a8.8 8.8 0 1 1 17.6 0a8.8 8.8 0 1 1 -17.6 0z")
        solid("M12 3.2a8.8 8.8 0 0 1 0 17.6z")
    }
    val Paper by icon("Paper") {
        page()
    }
    val Margins by icon("Margins") {
        line("M6.5 3h11a2.5 2.5 0 0 1 2.5 2.5v13a2.5 2.5 0 0 1 -2.5 2.5h-11a2.5 2.5 0 0 1 -2.5 -2.5v-13a2.5 2.5 0 0 1 2.5 -2.5z")
        tone("M8.5 6.5h7a1 1 0 0 1 1 1v9a1 1 0 0 1 -1 1h-7a1 1 0 0 1 -1 -1v-9a1 1 0 0 1 1 -1z")
        line("M7.5 3.2v17.6M16.5 3.2v17.6")
    }
    val Border by icon("Border") {
        line("M6 3.5h12a2.5 2.5 0 0 1 2.5 2.5v12a2.5 2.5 0 0 1 -2.5 2.5h-12a2.5 2.5 0 0 1 -2.5 -2.5v-12a2.5 2.5 0 0 1 2.5 -2.5z")
        both("M8.5 7.5h7a1 1 0 0 1 1 1v7a1 1 0 0 1 -1 1h-7a1 1 0 0 1 -1 -1v-7a1 1 0 0 1 1 -1z")
    }
    val Palette by icon("Palette") {
        both("M12 3.2a8.8 8.8 0 1 0 0 17.6c1.2 0 1.8-.8 1.8-1.7 0-1.3-1.1-1.5-1.1-2.7 0-.9.7-1.5 1.7-1.5h1.9c2.6 0 4.5-1.8 4.5-4.3C20.8 6.3 16.9 3.2 12 3.2z")
        solid("M6.3 11a1.2 1.2 0 1 1 2.4 0a1.2 1.2 0 1 1 -2.4 0zM9.3 7.3a1.2 1.2 0 1 1 2.4 0a1.2 1.2 0 1 1 -2.4 0zM13.8 7.5a1.2 1.2 0 1 1 2.4 0a1.2 1.2 0 1 1 -2.4 0z")
    }
    val Key by icon("Key") {
        both("M3.7 15.5a4.3 4.3 0 1 1 8.6 0a4.3 4.3 0 1 1 -8.6 0z")
        line("M11.2 12.4L19.5 4M16 7.5l2.5 2.5M19 4.5l1.2 1.2")
    }
    val Quality by icon("Quality") {
        both("M12 3.5l1.9 5.1 5.1 1.9-5.1 1.9L12 17.5l-1.9-5.1L5 10.5l5.1-1.9z")
        line("M19 15.5v4M17 17.5h4")
    }
    val Compare by icon("Compare") {
        line("M6 4.5h12a2.5 2.5 0 0 1 2.5 2.5v10a2.5 2.5 0 0 1 -2.5 2.5h-12a2.5 2.5 0 0 1 -2.5 -2.5v-10a2.5 2.5 0 0 1 2.5 -2.5z")
        tone("M12 4.5H6A2.5 2.5 0 0 0 3.5 7v10A2.5 2.5 0 0 0 6 19.5h6z")
        line("M12 2.5v19M7.7 10L5.8 12l1.9 2M16.3 10l1.9 2-1.9 2")
    }
}
