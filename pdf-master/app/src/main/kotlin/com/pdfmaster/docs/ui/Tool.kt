package com.pdfmaster.docs.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.pdfmaster.docs.ui.theme.ExtraColors
import com.pdfmaster.docs.ui.theme.extra

enum class Category(val title: String, val color: (ExtraColors) -> Color) {
    CREATE("Create PDF", { it.create }),
    EDIT("Edit PDF", { it.edit }),
    ORGANIZE("Organize PDF", { it.organize }),
    CONVERT("Convert PDF", { it.convert }),
    COMPRESS("Compress PDF", { it.organize }),
    SCAN("Scan document", { it.create }),
    ADVANCED("Advanced tools", { it.secure }),
}

enum class Tool(val title: String, val summary: String, val icon: ImageVector, val category: Category, val keywords: String) {
    IMAGES("Images to PDF", "Turn photos and pictures into a document", Icons.Rounded.PhotoLibrary, Category.CREATE, "jpg png photo picture convert create crop"),
    CARDS("ID card layout", "Print ID cards or photos at their true size", Icons.Rounded.Badge, Category.CREATE, "passport photo print identity driver license business card"),
    ANNOTATE("Annotate", "Write, draw, highlight, sign and add pictures", Icons.Rounded.Draw, Category.EDIT, "signature sign edit text pen note highlighter shape"),
    WATERMARK("Watermark", "Stamp text or a picture on pages", Icons.Rounded.BrandingWatermark, Category.EDIT, "stamp logo confidential draft"),
    NUMBERS("Page numbers", "Number all or some pages", Icons.Rounded.FormatListNumbered, Category.EDIT, "numbering pagination"),
    HEADER("Header & footer", "Repeat a line of text on pages", Icons.Rounded.VerticalSplit, Category.EDIT, "date title"),
    ORGANIZE("Organize pages", "Reorder, rotate, delete, insert and extract", Icons.Rounded.Dashboard, Category.ORGANIZE, "remove duplicate blank move reverse replace pages"),
    MERGE("Merge PDF", "Join several documents into one", Icons.AutoMirrored.Rounded.MergeType, Category.ORGANIZE, "combine join append"),
    SPLIT("Split PDF", "Cut a document into separate files", Icons.AutoMirrored.Rounded.CallSplit, Category.ORGANIZE, "extract separate divide pages"),
    NUP("Pages per sheet", "Put 2 to 16 pages or more on one sheet", Icons.Rounded.GridView, Category.ORGANIZE, "n-up nup layout print handout grid 4 in 1"),
    BOOKLET("Booklet", "Order pages for folding and stapling", Icons.AutoMirrored.Rounded.MenuBook, Category.ORGANIZE, "book print duplex imposition"),
    TO_IMAGES("PDF to images", "Save pages as JPG or PNG", Icons.Rounded.Collections, Category.CONVERT, "jpg png export picture zip"),
    TEXT("Extract text", "Copy text from PDFs, scans and photos", Icons.Rounded.TextSnippet, Category.CONVERT, "ocr txt copy recognize recognise image to text"),
    SEARCHABLE("Searchable PDF", "Make scanned pages searchable", Icons.Rounded.FindInPage, Category.CONVERT, "ocr scan recognize recognise text layer"),
    COMPRESS("Compress PDF", "Shrink documents with large pictures", Icons.Rounded.Compress, Category.COMPRESS, "reduce size smaller optimize optimise"),
    SCAN("Scan document", "Use the camera as a scanner", Icons.Rounded.DocumentScanner, Category.SCAN, "camera photo paper"),
    PROTECT("Protect PDF", "Add a password and restrictions", Icons.Rounded.Lock, Category.ADVANCED, "encrypt password security lock"),
    UNLOCK("Remove password", "Save a copy without a password you know", Icons.Rounded.LockOpen, Category.ADVANCED, "decrypt unlock security"),
    METADATA("Document properties", "View and edit title, author and more", Icons.Rounded.Info, Category.ADVANCED, "metadata properties subject keywords"),
    BATCH("Batch processing", "Run one tool on many files", Icons.Rounded.DynamicFeed, Category.ADVANCED, "multiple bulk many files");

    /** Tools that start from one existing PDF. */
    val takesPdf: Boolean get() = this !in setOf(IMAGES, CARDS, SCAN, MERGE, BATCH)

    fun matches(query: String): Boolean {
        val words = query.trim().lowercase().split(Regex("\\s+"))
        val text = "$title $summary $keywords ${category.title}".lowercase()
        return words.all { it in text }
    }

    companion object {
        fun of(name: String?): Tool? = entries.firstOrNull { it.name == name }
    }
}

@Composable
internal fun Tool.tint(): Color = category.color(MaterialTheme.extra)
