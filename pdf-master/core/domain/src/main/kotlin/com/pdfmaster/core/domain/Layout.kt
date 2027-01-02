package com.pdfmaster.core.domain

import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

@Serializable
enum class ReadingOrder { LEFT_TO_RIGHT, RIGHT_TO_LEFT, TOP_TO_BOTTOM, REVERSE, CUSTOM }

@Serializable
data class SheetText(
    val header: String = "",
    val footer: String = "",
    val numberSheets: Boolean = false,
    val align: HAlign = HAlign.CENTER,
    val fontSize: Float = 10f,
)

@Serializable
data class NupSettings(
    val paper: PaperSize = PaperSize.A4,
    val orientation: Orientation = Orientation.PORTRAIT,
    val rows: Int = 2,
    val columns: Int = 2,
    val gapX: Float = 8f,
    val gapY: Float = 8f,
    val margins: Margins = Margins.all(18f),
    val border: Boolean = true,
    val borderWidth: Float = 0.75f,
    val borderColor: Int = 0xFF8A94A6.toInt(),
    val background: Int = 0xFFFFFFFF.toInt(),
    val scaleMode: ScaleMode = ScaleMode.FIT,
    val order: ReadingOrder = ReadingOrder.LEFT_TO_RIGHT,
    /** Order typed by the user, used when [order] is CUSTOM. Zero-based pages. */
    val customOrder: List<Int> = emptyList(),
    val centerInCell: Boolean = true,
    /** Turns a page by 90° when that lets it fill noticeably more of its cell. */
    val autoRotate: Boolean = false,
    val text: SheetText = SheetText(),
) {
    val perSheet: Int get() = rows * columns
}

/** One source page drawn on a sheet. [content] is the rectangle covered by the page after [rotation]. */
@Serializable
data class Placement(
    val pageIndex: Int,
    val cell: RectPt,
    val content: RectPt,
    val rotation: Int,
    val clipToCell: Boolean,
)

@Serializable
data class SheetPlan(
    val size: SizePt,
    val cells: List<RectPt>,
    val placements: List<Placement>,
    val contentArea: RectPt,
)

class LayoutException(message: String) : IllegalArgumentException(message)

object GridMath {
    /** Splits [area] into equally sized cells in row-major order. */
    fun cells(area: RectPt, rows: Int, cols: Int, gapX: Float, gapY: Float): List<RectPt> {
        if (rows < 1 || cols < 1) throw LayoutException("Rows and columns must be at least 1")
        val w = (area.width - gapX * (cols - 1)) / cols
        val h = (area.height - gapY * (rows - 1)) / rows
        if (w < MIN_CELL || h < MIN_CELL) {
            throw LayoutException("Margins and spacing leave no room for the pages")
        }
        return List(rows * cols) { i ->
            val r = i / cols
            val c = i % cols
            RectPt.ofSize(area.left + c * (w + gapX), area.top + r * (h + gapY), w, h)
        }
    }

    const val MIN_CELL = 10f
}

object NupPlanner {
    const val MAX_SIDE = 12
    val PRESETS = listOf(1, 2, 4, 6, 8, 9, 12, 16)
    private const val TEXT_BAND = 1.9f

    /**
     * Rows × columns for a pages-per-sheet preset. Portrait sheets get at least as many rows as columns and landscape
     * sheets the reverse, which keeps cells close to page shape.
     */
    fun presetGrid(perSheet: Int, orientation: Orientation): Pair<Int, Int> {
        val (long, short) = when (perSheet) {
            1 -> 1 to 1
            2 -> 2 to 1
            4 -> 2 to 2
            6 -> 3 to 2
            8 -> 4 to 2
            9 -> 3 to 3
            12 -> 4 to 3
            16 -> 4 to 4
            else -> throw LayoutException("Unsupported preset $perSheet")
        }
        return if (orientation == Orientation.PORTRAIT) long to short else short to long
    }

    fun sheetCount(pages: Int, perSheet: Int): Int = if (pages == 0) 0 else (pages + perSheet - 1) / perSheet

    /** Page sequence after applying the reading order. */
    fun sequence(pages: List<Int>, s: NupSettings): List<Int> = when (s.order) {
        ReadingOrder.REVERSE -> pages.asReversed()
        ReadingOrder.CUSTOM -> s.customOrder.ifEmpty { pages }
        else -> pages
    }

    /**
     * @param pages zero-based source pages in the order chosen by the user
     * @param sizeOf displayed size (rotation applied) of a source page
     */
    fun plan(pages: List<Int>, s: NupSettings, sizeOf: (Int) -> SizePt): List<SheetPlan> {
        if (s.rows !in 1..MAX_SIDE || s.columns !in 1..MAX_SIDE) {
            throw LayoutException("Use between 1 and $MAX_SIDE rows and columns")
        }
        val sheet = s.paper.oriented(s.orientation)
        val band = s.text.fontSize * TEXT_BAND
        val hasFooter = s.text.footer.isNotBlank() || s.text.numberSheets
        val area = RectPt(
            s.margins.left,
            s.margins.top + if (s.text.header.isNotBlank()) band else 0f,
            sheet.width - s.margins.right,
            sheet.height - s.margins.bottom - if (hasFooter) band else 0f,
        )
        val cells = GridMath.cells(area, s.rows, s.columns, s.gapX, s.gapY)
        val slots = slotOrder(s.rows, s.columns, s.order)
        return sequence(pages, s).chunked(s.perSheet).map { chunk ->
            SheetPlan(
                size = sheet,
                cells = cells,
                contentArea = area,
                placements = chunk.mapIndexed { i, page -> placePage(page, cells[slots[i]], sizeOf(page), s) },
            )
        }
    }

    /** Cell index (row-major) that receives the i-th page. */
    fun slotOrder(rows: Int, cols: Int, order: ReadingOrder): List<Int> = when (order) {
        ReadingOrder.TOP_TO_BOTTOM -> List(rows * cols) { i -> (i % rows) * cols + i / rows }
        ReadingOrder.RIGHT_TO_LEFT -> List(rows * cols) { i -> (i / cols) * cols + (cols - 1 - i % cols) }
        else -> List(rows * cols) { it }
    }

    private fun placePage(page: Int, cell: RectPt, size: SizePt, s: NupSettings): Placement {
        val rotate = s.autoRotate && fitScale(size.rotated(90), cell) > fitScale(size, cell) * 1.02f
        val shown = if (rotate) size.rotated(90) else size
        val content = Scaling.place(
            shown, cell, s.scaleMode,
            if (s.centerInCell) HAlign.CENTER else HAlign.START,
            if (s.centerInCell) VAlign.CENTER else VAlign.TOP,
        )
        return Placement(page, cell, content, if (rotate) 90 else 0, s.scaleMode == ScaleMode.FILL)
    }

    private fun fitScale(c: SizePt, cell: RectPt) = min(cell.width / c.width, cell.height / c.height)
}

@Serializable
enum class BookletBinding { LEFT, RIGHT }

@Serializable
data class BookletSettings(
    val paper: PaperSize = PaperSize.A4,
    /** LANDSCAPE folds left/right like a book, PORTRAIT stacks two pages and folds at the top like a notepad. */
    val orientation: Orientation = Orientation.LANDSCAPE,
    val binding: BookletBinding = BookletBinding.LEFT,
    val bindingMargin: Float = 18f,
    val outerMargin: Float = 12f,
    val foldLine: Boolean = false,
)

/** Zero-based pages on one side of a sheet; null is an intentionally blank page. */
@Serializable
data class BookletSide(val sheet: Int, val front: Boolean, val first: Int?, val second: Int?)

object BookletPlanner {
    fun paddedCount(pages: Int): Int = if (pages == 0) 0 else ((pages + 3) / 4) * 4

    /**
     * Saddle-stitch imposition. Sheet k (from 0) carries n-2k | 2k+1 on the front and 2k+2 | n-2k-1 on the back
     * (one-based page numbers, n padded to a multiple of four).
     */
    fun sides(pageCount: Int, binding: BookletBinding = BookletBinding.LEFT): List<BookletSide> {
        val n = paddedCount(pageCount)
        fun p(oneBased: Int): Int? = (oneBased - 1).takeIf { it < pageCount }
        val out = ArrayList<BookletSide>()
        for (k in 0 until n / 4) {
            val frontL = p(n - 2 * k)
            val frontR = p(2 * k + 1)
            val backL = p(2 * k + 2)
            val backR = p(n - 2 * k - 1)
            if (binding == BookletBinding.LEFT) {
                out += BookletSide(k, true, frontL, frontR)
                out += BookletSide(k, false, backL, backR)
            } else {
                out += BookletSide(k, true, frontR, frontL)
                out += BookletSide(k, false, backR, backL)
            }
        }
        return out
    }

    fun plan(pages: List<Int>, s: BookletSettings, sizeOf: (Int) -> SizePt): List<SheetPlan> {
        val sheet = s.paper.oriented(s.orientation)
        val half = s.bindingMargin / 2f
        val o = s.outerMargin
        val (a, b) = if (s.orientation == Orientation.LANDSCAPE) {
            RectPt(o, o, sheet.width / 2 - half, sheet.height - o) to
                RectPt(sheet.width / 2 + half, o, sheet.width - o, sheet.height - o)
        } else {
            RectPt(o, o, sheet.width - o, sheet.height / 2 - half) to
                RectPt(o, sheet.height / 2 + half, sheet.width - o, sheet.height - o)
        }
        if (a.width < GridMath.MIN_CELL || a.height < GridMath.MIN_CELL) {
            throw LayoutException("Margins leave no room for the pages")
        }
        // A notepad fold has no left/right side, so the binding choice only applies to book folds.
        val binding = if (s.orientation == Orientation.LANDSCAPE) s.binding else BookletBinding.LEFT
        return sides(pages.size, binding).map { side ->
            val placements = listOf(side.first to a, side.second to b).mapNotNull { (slot, cell) ->
                slot?.let {
                    val page = pages[it]
                    Placement(page, cell, Scaling.place(sizeOf(page), cell, ScaleMode.FIT), 0, false)
                }
            }
            SheetPlan(sheet, listOf(a, b), placements, RectPt(0f, 0f, sheet.width, sheet.height))
        }
    }
}

@Serializable
enum class CardMarks { NONE, CUT_LINES, CROP_MARKS }

@Serializable
data class CardPreset(val id: String, val label: String, val widthMm: Float, val heightMm: Float) {
    companion object {
        val ALL = listOf(
            CardPreset("ID1", "ID card 85.6 × 54 mm", 85.6f, 54f),
            CardPreset("PASSPORT", "Passport photo 35 × 45 mm", 35f, 45f),
            CardPreset("TWO_INCH", "Photo 2 × 2 in", 50.8f, 50.8f),
            CardPreset("STAMP", "Stamp photo 20 × 25 mm", 20f, 25f),
            CardPreset("BUSINESS", "Business card 89 × 51 mm", 89f, 51f),
            CardPreset("PHOTO_4X6", "Photo 4 × 6 in", 101.6f, 152.4f),
        )
    }
}

@Serializable
data class CardSheetSettings(
    val paper: PaperSize = PaperSize.A4,
    val orientation: Orientation = Orientation.PORTRAIT,
    val cardWidth: Float = Units.mmToPt(85.6f),
    val cardHeight: Float = Units.mmToPt(54f),
    val rows: Int = 4,
    val columns: Int = 2,
    val gapX: Float = Units.mmToPt(5f),
    val gapY: Float = Units.mmToPt(5f),
    val margin: Float = Units.mmToPt(10f),
    val scaleMode: ScaleMode = ScaleMode.FILL,
    val marks: CardMarks = CardMarks.CUT_LINES,
    /** Repeat the images until the last sheet is full, for example for a page of passport photos. */
    val repeatToFill: Boolean = false,
) {
    val perSheet: Int get() = rows * columns
}

data class LineSeg(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

object CardPlanner {
    val PRESET_COUNTS = listOf(1, 2, 4, 6, 8, 10, 12)

    fun capacity(s: CardSheetSettings): Pair<Int, Int> {
        val sheet = s.paper.oriented(s.orientation)
        fun fit(avail: Float, item: Float, gap: Float) = max(0, floor((avail + gap + 0.01f) / (item + gap)).toInt())
        return fit(sheet.height - 2 * s.margin, s.cardHeight, s.gapY) to fit(sheet.width - 2 * s.margin, s.cardWidth, s.gapX)
    }

    fun fits(s: CardSheetSettings): Boolean {
        val (r, c) = capacity(s)
        return s.rows in 1..r && s.columns in 1..c
    }

    /** Grid holding exactly [count] cards that fits the sheet, or null when that many cards do not fit. */
    fun gridFor(count: Int, s: CardSheetSettings): Pair<Int, Int>? {
        val (maxR, maxC) = capacity(s)
        return (1..count).filter { count % it == 0 }.map { r -> r to count / r }
            .filter { (r, c) -> r <= maxR && c <= maxC }
            .minByOrNull { (r, c) -> kotlin.math.abs(r * s.cardHeight - c * s.cardWidth) }
    }

    /** Settings for a cards-per-page preset. [scale] below 1 means the cards had to be made smaller than requested. */
    data class Preset(val settings: CardSheetSettings, val scale: Float)

    /**
     * Arranges [count] cards, in order of preference: with the current spacing, with tighter spacing, and only then
     * with smaller cards. Callers must tell the user when [Preset.scale] is below 1.
     */
    fun preset(count: Int, s: CardSheetSettings): Preset {
        val tight = s.copy(
            gapX = min(s.gapX, Units.mmToPt(1f)), gapY = min(s.gapY, Units.mmToPt(1f)), margin = min(s.margin, Units.mmToPt(5f)),
        )
        for (c in listOf(s, tight)) gridFor(count, c)?.let { (r, col) -> return Preset(c.copy(rows = r, columns = col), 1f) }
        val sheet = tight.paper.oriented(tight.orientation)
        val (grid, scale) = (1..count).filter { count % it == 0 }.map { r ->
            val c = count / r
            (r to c) to min(
                (sheet.width - 2 * tight.margin - (c - 1) * tight.gapX) / (c * tight.cardWidth),
                (sheet.height - 2 * tight.margin - (r - 1) * tight.gapY) / (r * tight.cardHeight),
            )
        }.maxBy { it.second }
        val k = min(1f, scale * 0.999f)
        return Preset(
            tight.copy(rows = grid.first, columns = grid.second, cardWidth = tight.cardWidth * k, cardHeight = tight.cardHeight * k), k,
        )
    }

    /** Cards for each sheet, centred as a block. Values are indexes into the image list. */
    fun plan(images: List<SizePt>, s: CardSheetSettings): List<SheetPlan> {
        if (!fits(s)) {
            throw LayoutException("${s.rows} × ${s.columns} cards of this size do not fit on ${s.paper.label}")
        }
        if (images.isEmpty()) return emptyList()
        val sheet = s.paper.oriented(s.orientation)
        val blockW = s.columns * s.cardWidth + (s.columns - 1) * s.gapX
        val blockH = s.rows * s.cardHeight + (s.rows - 1) * s.gapY
        val x0 = (sheet.width - blockW) / 2f
        val y0 = (sheet.height - blockH) / 2f
        val cells = List(s.perSheet) { i ->
            RectPt.ofSize(
                x0 + (i % s.columns) * (s.cardWidth + s.gapX),
                y0 + (i / s.columns) * (s.cardHeight + s.gapY),
                s.cardWidth, s.cardHeight,
            )
        }
        val total = if (s.repeatToFill) {
            ceil(images.size / s.perSheet.toDouble()).toInt() * s.perSheet
        } else {
            images.size
        }
        return List(total) { it % images.size }.chunked(s.perSheet).map { chunk ->
            SheetPlan(
                sheet, cells,
                chunk.mapIndexed { i, img ->
                    Placement(img, cells[i], Scaling.place(images[img], cells[i], s.scaleMode), 0, s.scaleMode == ScaleMode.FILL)
                },
                RectPt(x0, y0, x0 + blockW, y0 + blockH),
            )
        }
    }

    /** Cut lines or corner crop marks for the occupied cells. */
    fun marks(plan: SheetPlan, kind: CardMarks): List<LineSeg> = when (kind) {
        CardMarks.NONE -> emptyList()
        CardMarks.CUT_LINES -> plan.placements.flatMap { p ->
            val c = p.cell
            listOf(
                LineSeg(c.left, c.top, c.right, c.top), LineSeg(c.right, c.top, c.right, c.bottom),
                LineSeg(c.right, c.bottom, c.left, c.bottom), LineSeg(c.left, c.bottom, c.left, c.top),
            )
        }
        CardMarks.CROP_MARKS -> plan.placements.flatMap { p ->
            val c = p.cell
            val g = 2f
            val l = 8f
            listOf(
                LineSeg(c.left - g - l, c.top, c.left - g, c.top), LineSeg(c.left, c.top - g - l, c.left, c.top - g),
                LineSeg(c.right + g, c.top, c.right + g + l, c.top), LineSeg(c.right, c.top - g - l, c.right, c.top - g),
                LineSeg(c.left - g - l, c.bottom, c.left - g, c.bottom), LineSeg(c.left, c.bottom + g, c.left, c.bottom + g + l),
                LineSeg(c.right + g, c.bottom, c.right + g + l, c.bottom), LineSeg(c.right, c.bottom + g, c.right, c.bottom + g + l),
            ).filter { m ->
                // With tight spacing a mark would be printed onto the neighbouring card.
                plan.placements.none { o ->
                    maxOf(m.x1, m.x2) > o.cell.left && minOf(m.x1, m.x2) < o.cell.right &&
                        maxOf(m.y1, m.y2) > o.cell.top && minOf(m.y1, m.y2) < o.cell.bottom
                }
            }
        }
    }
}

@Serializable
enum class PrintScale { FIT, ACTUAL }

/** Places the pages of a document on the paper chosen for printing, one page on each sheet. */
object PrintPlanner {
    /** Paper that differs by less than this counts as the same size; Letter and A4 are much further apart. */
    private const val SAME = 4f

    /** Most pages are wider than high. Square pages count as upright. */
    fun isLandscape(pages: List<SizePt>): Boolean = pages.count { it.isLandscape } * 2 > pages.size

    /** [margins] is the edge the printer can't print on. */
    fun plan(pages: List<SizePt>, sheet: SizePt, margins: Margins, scale: PrintScale): List<SheetPlan> {
        val whole = RectPt(0f, 0f, sheet.width, sheet.height)
        val area = RectPt(margins.left, margins.top, sheet.width - margins.right, sheet.height - margins.bottom).takeIf { it.width >= GridMath.MIN_CELL && it.height >= GridMath.MIN_CELL } ?: whole
        val landscape = isLandscape(pages)
        return pages.mapIndexed { i, page ->
            // A single page lying the other way is turned, like a sheet of paper. If the user turned the paper instead, all pages stay upright.
            val turn = page.width != page.height && page.isLandscape != landscape && sheet.isLandscape == landscape
            val shown = if (turn) page.rotated(90) else page
            val same = kotlin.math.abs(shown.width - sheet.width) < SAME && kotlin.math.abs(shown.height - sheet.height) < SAME
            val content = when {
                // Made for this paper: shrinking it would only add a second margin.
                scale == PrintScale.ACTUAL || same -> RectPt.ofSize((sheet.width - shown.width) / 2, (sheet.height - shown.height) / 2, shown.width, shown.height)
                else -> Scaling.place(shown, area, ScaleMode.FIT, HAlign.CENTER, VAlign.CENTER)
            }
            SheetPlan(sheet, listOf(whole), listOf(Placement(i, whole, content, if (turn) 90 else 0, true)), area)
        }
    }
}
