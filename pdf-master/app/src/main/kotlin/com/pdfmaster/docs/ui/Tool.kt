package com.pdfmaster.docs.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Accent
import com.pdfmaster.docs.ui.theme.ExtraColors
import com.pdfmaster.docs.ui.theme.extra

/** Tool families as the Home screen shows them. [short] fits on a chip. */
enum class Category(val title: String, val short: String, private val glyph: () -> ImageVector, val accent: (ExtraColors) -> Accent) {
    CREATE("Create & Convert", "Create", { Ic.Add }, { it.create }),
    EDIT("Edit & Organize", "Edit", { Ic.Edit }, { it.edit }),
    MANAGE("PDF Management", "Manage", { Ic.Batch }, { it.manage }),
    SECURE("Security & Protection", "Security", { Ic.Shield }, { it.secure }),
    ENHANCE("Document Enhancement", "Enhance", { Ic.Wand }, { it.enhance }),
    ADVANCED("Advanced", "Advanced", { Ic.Tune }, { it.advanced });

    val icon: ImageVector get() = glyph()
}

/**
 * Every function of the app that can be started on its own. Several of them share an editor, but each opens it set up
 * for that one task, so what a name promises is what the first tap does.
 */
enum class Tool(val title: String, val summary: String, private val glyph: () -> ImageVector, val category: Category, val keywords: String) {
    IMAGES("Image to PDF", "Turn photos and pictures into a document", { Ic.ImagesToPdf }, Category.CREATE, "jpg jpeg png photo photos pictures images convert create crop gallery"),
    TO_IMAGES("PDF to Images", "Save pages as JPG or PNG", { Ic.PdfToImages }, Category.CREATE, "jpg jpeg png export picture photo zip convert images"),
    SCAN("Scan Document", "Use the camera as a scanner", { Ic.ScanDoc }, Category.CREATE, "camera photo paper scan to pdf scanner receipt"),
    BLANK("Blank PDF", "Start with empty pages", { Ic.BlankPdf }, Category.CREATE, "create new empty document write notes"),
    CARDS("ID Card Layout", "Print ID cards or photos at their true size", { Ic.IdCard }, Category.CREATE, "passport photo print identity driver license licence business card"),
    TEXT("Extract Text", "Save the text of a PDF as a text file", { Ic.ExtractText }, Category.CREATE, "txt copy convert word words"),

    ANNOTATE("Annotate", "Write, draw, highlight and add pictures", { Ic.Annotate }, Category.EDIT, "edit text pen note highlighter shape comment draw write mark underline strikethrough arrow"),
    FORM("Fill Form", "Fill in text fields, boxes and lists", { Ic.Form }, Category.EDIT, "fill form forms field fields checkbox radio dropdown acroform application flatten complete answer"),
    ORGANIZE("Organize Pages", "All page tools in one editor", { Ic.Organize }, Category.EDIT, "remove duplicate blank move reverse replace insert rotate delete pages arrange"),
    ROTATE("Rotate Pages", "Turn pages that lie on their side", { Ic.RotatePdf }, Category.EDIT, "turn sideways landscape portrait upside down orientation"),
    DELETE("Delete Pages", "Remove pages you don’t need", { Ic.DeletePages }, Category.EDIT, "remove erase cut out pages"),
    EXTRACT("Extract Pages", "Save chosen pages as a new PDF", { Ic.ExtractPages }, Category.EDIT, "take out pull export select save pages"),
    DUPLICATE("Duplicate Pages", "Repeat pages in the document", { Ic.DuplicatePages }, Category.EDIT, "copy repeat clone pages"),
    REORDER("Reorder Pages", "Drag pages into a new order", { Ic.ReorderPages }, Category.EDIT, "sort arrange move order sequence rearrange pages"),
    CROP("Crop Pages", "Trim margins and edges", { Ic.CropPdf }, Category.EDIT, "cut trim margins white border edges pdf"),
    ADD_BLANK("Add Blank Pages", "Insert empty pages where you need them", { Ic.AddBlank }, Category.EDIT, "insert empty white page"),

    MERGE("Merge PDF", "Join several documents into one", { Ic.Merge }, Category.MANAGE, "combine join append put together unite"),
    SPLIT("Split PDF", "Cut a document into separate files", { Ic.Split }, Category.MANAGE, "extract separate divide pages break"),
    COMPRESS("Compress PDF", "Shrink documents with large pictures", { Ic.Compress }, Category.MANAGE, "reduce size smaller optimize optimise shrink email"),
    NUP("Pages per Sheet", "Put 2 to 16 pages on one sheet", { Ic.Nup }, Category.MANAGE, "n-up nup layout print handout grid 4 in 1 save paper"),
    PRINT("Print PDF", "Send a document to a printer", { Ic.Print }, Category.MANAGE, "printer paper wifi copies hard copy printout"),
    BOOKLET("Booklet Maker", "Order pages for folding and stapling", { Ic.Booklet }, Category.MANAGE, "book print duplex imposition brochure"),
    BATCH("Batch Processing", "Run one tool on many files", { Ic.Batch }, Category.MANAGE, "multiple bulk many files at once"),

    PROTECT("Protect PDF", "Add a password and restrictions", { Ic.Protect }, Category.SECURE, "encrypt password security lock secure"),
    UNLOCK("Remove Password", "Save a copy without a password you know", { Ic.Unlock }, Category.SECURE, "decrypt unlock security open"),
    SIGN("Add Signature", "Draw your signature and place it", { Ic.Sign }, Category.SECURE, "sign signature autograph contract handwriting initials"),
    PROPERTIES("Document Properties", "Size, security and details of a file", { Ic.Properties }, Category.SECURE, "info information details version encryption page size permissions"),

    WATERMARK("Watermark", "Stamp text or a picture on pages", { Ic.Watermark }, Category.ENHANCE, "add stamp logo confidential draft copyright"),
    NUMBERS("Page Numbers", "Number all or some pages", { Ic.PageNumbers }, Category.ENHANCE, "add numbering pagination"),
    HEADER("Header & Footer", "Repeat a line of text on pages", { Ic.HeaderFooter }, Category.ENHANCE, "add date title top bottom"),
    GRAYSCALE("Grayscale PDF", "Turn colors into shades of gray", { Ic.Grayscale }, Category.ENHANCE, "black and white gray grey monochrome colour color print ink"),
    SEARCHABLE("Searchable PDF", "Make scanned pages searchable", { Ic.Searchable }, Category.ENHANCE, "ocr scan recognize recognise text layer find"),
    OCR("OCR Text", "Read text from photos and scans", { Ic.Ocr }, Category.ENHANCE, "ocr recognize recognise image to text photo picture scan copy"),

    LAYOUT("Custom Page Layout", "Free grid, margins, borders and order", { Ic.CustomLayout }, Category.ADVANCED, "n-up nup rows columns poster grid sheet print spacing"),
    METADATA("Metadata Editor", "Change title, author and keywords", { Ic.Metadata }, Category.ADVANCED, "properties subject keywords creator producer remove details"),
    REPAIR("Repair PDF", "Rebuild a file other apps can’t open", { Ic.Repair }, Category.ADVANCED, "fix broken damaged corrupt corrupted recover restore");

    val icon: ImageVector get() = glyph()

    /** Tools that can start from one existing PDF. */
    val takesPdf: Boolean get() = this !in setOf(IMAGES, CARDS, SCAN, BLANK, MERGE, BATCH)

    /** How well this tool fits a search, or 0 when it does not. Words in the title count most. */
    fun score(query: String): Int {
        val words = query.trim().lowercase().split(Regex("[\\s&]+")).filter { it.isNotEmpty() && (it !in FILLERS || query.trim().length < 5) }
        if (words.isEmpty()) return 0
        val name = title.lowercase()
        val more = "$summary $keywords ${category.title}".lowercase()
        return words.sumOf { w ->
            when {
                name.startsWith(w) -> 40
                name.split(' ').any { it.startsWith(w) } -> 30
                more.split(' ', ',').any { it.startsWith(w) } -> 12
                w.length > 2 && (w in name || w in more) -> 5
                // “images” should also find “image”, “merging” also “merge”.
                w.length > 4 && (w.dropLast(1) in "$name $more" || w.removeSuffix("ing") in "$name $more") -> 4
                else -> return 0
            }
        }
    }

    companion object {
        private val FILLERS = setOf("a", "an", "the", "to", "my", "pdf", "pdfs", "file", "files", "how", "i", "of", "in", "into")
        fun of(name: String?): Tool? = entries.firstOrNull { it.name == name }
        fun search(query: String): List<Tool> = entries.map { it to it.score(query) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
}

@Composable
internal fun Tool.accent(): Accent = category.accent(MaterialTheme.extra)
