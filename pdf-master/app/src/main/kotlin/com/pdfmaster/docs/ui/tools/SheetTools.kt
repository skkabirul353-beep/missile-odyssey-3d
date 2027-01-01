package com.pdfmaster.docs.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pdfmaster.core.domain.BookletBinding
import com.pdfmaster.core.domain.BookletPlanner
import com.pdfmaster.core.domain.BookletSettings
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.LayoutException
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.NupPlanner
import com.pdfmaster.core.domain.NupSettings
import com.pdfmaster.core.domain.Orientation
import com.pdfmaster.core.domain.PageRanges
import com.pdfmaster.core.domain.ReadingOrder
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.ScaleMode
import com.pdfmaster.core.domain.SheetPlan
import com.pdfmaster.core.engine.SheetDecorations
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceChip
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ColorRow
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.Stepper
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.work.NewJob
import kotlin.math.roundToInt
import kotlinx.serialization.builtins.serializer

private fun plans(block: () -> List<SheetPlan>): Pair<List<SheetPlan>, String?> = try {
    block() to null
} catch (e: LayoutException) {
    emptyList<SheetPlan>() to e.message
}

private fun sheets(n: Int) = "$n ${if (n == 1) "sheet" else "sheets"}"
internal val Orientation.label get() = if (this == Orientation.PORTRAIT) "Portrait" else "Landscape"
internal val HAlign.label get() = when (this) { HAlign.START -> "Left"; HAlign.CENTER -> "Center"; HAlign.END -> "Right" }
internal val ScaleMode.label get() = when (this) { ScaleMode.FIT -> "Fit"; ScaleMode.FILL -> "Fill"; ScaleMode.ORIGINAL -> "Original size" }

@Composable
fun NupScreen(vm: ToolViewModel) = DocGate(vm, { it.extract || it.modify }) { doc, sizes ->
    val nav = LocalNavigator.current
    // The free layout is the same engine, but it starts with the rows and columns and remembers its own settings.
    val free = vm.tool == Tool.LAYOUT
    val key = if (free) "layout" else "nup"
    val form = vm.form(key, NupSettings.serializer(), NupSettings(paper = Region.current.paper).let { if (free) it.copy(rows = 3, columns = 2) else it })
    val s = form.value
    var range by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_${s.perSheet}up") }
    var nameEdited by rememberSaveable { mutableStateOf(false) }
    val (pages, rangeError) = remember(range, sizes.size) { pagesOf(range, sizes.size) }
    val (custom, orderError) = remember(order, sizes.size) { pagesOf(order, sizes.size) }
    val effective = if (s.order == ReadingOrder.CUSTOM) s.copy(customOrder = custom.orEmpty()) else s.copy(customOrder = emptyList())
    val (plan, planError) = remember(effective, pages, sizes) { plans { NupPlanner.plan(pages.orEmpty(), effective) { sizes[it] } } }
    val source = if (s.order == ReadingOrder.CUSTOM) custom?.size ?: 0 else pages?.size ?: 0
    val ok = plan.isNotEmpty() && rangeError == null && (s.order != ReadingOrder.CUSTOM || orderError == null)
    val fileName = if (nameEdited) name else "${doc.baseName}_${s.perSheet}up"

    fun grid(r: Int, c: Int) = form.update { it.copy(rows = r, columns = c) }
    PdfToolScaffold(
        vm, doc, if (ok) "$source pages → ${sheets(plan.size)}" else planError, "Create PDF", ok && fileName.isNotBlank(),
        {
            vm.remember(key, NupSettings.serializer(), s.copy(customOrder = emptyList()))
            vm.submit(NewJob(fileName, JobSpec.Nup(doc.source, pages!!, effective, fileName)), nav::job)
        },
        listOf(
            ToolTab("Grid", Ic.Nup) {
                val preset = NupPlanner.PRESETS.firstOrNull { NupPlanner.presetGrid(it, s.orientation) == s.rows to s.columns }
                var custom by rememberSaveable { mutableStateOf(free) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    for (n in NupPlanner.PRESETS) ChoiceChip("$n", !custom && n == preset) { custom = false; NupPlanner.presetGrid(n, s.orientation).let { (r, c) -> grid(r, c) } }
                    ChoiceChip("Custom", custom || preset == null, icon = Ic.Tune) { custom = true }
                }
                if (custom || preset == null) {
                    Stepper("Rows", s.rows, 1..8) { grid(it, s.columns) }
                    Stepper("Columns", s.columns, 1..8) { grid(s.rows, it) }
                }
            },
            ToolTab("Paper", Ic.Paper) {
                PaperPicker(s.paper, { p -> form.update { it.copy(paper = p) } })
                ChoiceRow(Orientation.entries, s.orientation, { it.label }, { o ->
                    // Turning the paper turns the grid with it, which keeps the cells in page shape.
                    if (o != s.orientation) form.update { it.copy(orientation = o, rows = it.columns, columns = it.rows) }
                })
            },
            ToolTab("Spacing", Ic.Margins) {
                LengthSlider("Between columns", s.gapX, 30f) { v -> form.update { it.copy(gapX = v) } }
                LengthSlider("Between rows", s.gapY, 30f) { v -> form.update { it.copy(gapY = v) } }
                LengthSlider("Outer margins", s.margins.left, 40f) { v -> form.update { it.copy(margins = Margins.all(v)) } }
            },
            ToolTab("Order", Ic.ReorderPages) {
                ChoiceRow(ReadingOrder.entries, s.order, {
                    when (it) {
                        ReadingOrder.LEFT_TO_RIGHT -> "Left to right"
                        ReadingOrder.RIGHT_TO_LEFT -> "Right to left"
                        ReadingOrder.TOP_TO_BOTTOM -> "Top to bottom"
                        ReadingOrder.REVERSE -> "Reverse"
                        ReadingOrder.CUSTOM -> "Custom"
                    }
                }, { o ->
                    if (o == ReadingOrder.CUSTOM && order.isBlank()) order = PageRanges.describe(pages ?: List(sizes.size) { it })
                    form.update { it.copy(order = o) }
                })
                if (s.order == ReadingOrder.CUSTOM) AppTextField(order, { order = it }, "Page order", error = orderError, support = "For example 4, 1, 3, 2. A page can appear more than once.")
            },
            rangeTab(range, { range = it }, sizes.size, rangeError),
            ToolTab("Scale", Ic.Fullscreen) {
                ChoiceRow(ScaleMode.entries, s.scaleMode, { it.label }, { m -> form.update { it.copy(scaleMode = m) } })
                Text(
                    when (s.scaleMode) {
                        ScaleMode.FIT -> "Shows each page completely."
                        ScaleMode.FILL -> "Fills each cell and crops what doesn’t fit."
                        ScaleMode.ORIGINAL -> "Keeps the original size, and shrinks only pages that are too large."
                    } + " Pages are never stretched.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ToggleRow("Center pages in their cells", s.centerInCell, { v -> form.update { it.copy(centerInCell = v) } })
                ToggleRow("Turn pages to fit better", s.autoRotate, { v -> form.update { it.copy(autoRotate = v) } })
            },
            ToolTab("Border", Ic.Border) {
                ToggleRow("Border around each page", s.border, { v -> form.update { it.copy(border = v) } })
                if (s.border) {
                    SliderRow("Thickness", s.borderWidth, 0.25f..6f, { v -> form.update { it.copy(borderWidth = (v * 4).roundToInt() / 4f) } }, { "$it pt" })
                    ColorRow(s.borderColor, { c -> form.update { it.copy(borderColor = c) } })
                }
                Text("Paper color", style = MaterialTheme.typography.bodyMedium)
                ColorRow(s.background, { c -> form.update { it.copy(background = c) } })
            },
            ToolTab("Text", Ic.HeaderFooter) {
                AppTextField(s.text.header, { v -> form.update { it.copy(text = it.text.copy(header = v)) } }, "Header")
                AppTextField(s.text.footer, { v -> form.update { it.copy(text = it.text.copy(footer = v)) } }, "Footer")
                ToggleRow("Number the sheets", s.text.numberSheets, { v -> form.update { it.copy(text = it.text.copy(numberSheets = v)) } })
                ChoiceRow(HAlign.entries, s.text.align, { it.label }, { a -> form.update { it.copy(text = it.text.copy(align = a)) } })
            },
            saveTab(fileName, { name = it; nameEdited = true }),
        ),
        preview = {
            if (plan.isEmpty()) EmptyState(Ic.Grid, "No preview", planError ?: rangeError ?: orderError ?: "Select at least one page.")
            else PreviewPager(plan.size, { plan[it].size.run { width / height } }, { "Sheet ${it + 1} of ${plan.size}" }, rememberPagerState { plan.size }) { i ->
                val p = plan.getOrNull(i) ?: return@PreviewPager
                SheetPreview(p, s.background, SheetDecorations.of(s, p, i, plan.size), if (s.border) s.borderColor to s.borderWidth else null) { page, rot -> SourcePage(doc.file, page, rot) }
            }
        },
    )
}

@Composable
fun BookletScreen(vm: ToolViewModel) = DocGate(vm, { it.extract || it.modify }) { doc, sizes ->
    val nav = LocalNavigator.current
    val form = vm.form("booklet", BookletSettings.serializer(), BookletSettings(paper = Region.current.paper))
    val s = form.value
    var range by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_booklet") }
    val (pages, rangeError) = remember(range, sizes.size) { pagesOf(range, sizes.size) }
    val (plan, planError) = remember(s, pages, sizes) { plans { BookletPlanner.plan(pages.orEmpty(), s) { sizes[it] } } }
    val blanks = pages?.let { BookletPlanner.paddedCount(it.size) - it.size } ?: 0
    PdfToolScaffold(
        vm, doc, if (plan.isNotEmpty()) "${sheets(plan.size / 2)} of paper, printed on both sides" else planError ?: rangeError, "Create booklet",
        plan.isNotEmpty() && name.isNotBlank(),
        {
            vm.remember("booklet", BookletSettings.serializer(), s)
            vm.submit(NewJob(name, JobSpec.Booklet(doc.source, pages!!, s, name)), nav::job)
        },
        listOf(
            ToolTab("Format", Ic.Booklet) {
                PaperPicker(s.paper, { p -> form.update { it.copy(paper = p) } })
                ChoiceRow(listOf(Orientation.LANDSCAPE, Orientation.PORTRAIT), s.orientation, { if (it == Orientation.LANDSCAPE) "Book, folded left to right" else "Notepad, folded at the top" }, { o -> form.update { it.copy(orientation = o) } })
                if (s.orientation == Orientation.LANDSCAPE) {
                    ChoiceRow(BookletBinding.entries, s.binding, { if (it == BookletBinding.LEFT) "Opens left to right" else "Opens right to left" }, { b -> form.update { it.copy(binding = b) } })
                }
            },
            ToolTab("Margins", Ic.Margins) {
                LengthSlider("Space at the fold", s.bindingMargin, 40f) { v -> form.update { it.copy(bindingMargin = v) } }
                LengthSlider("Outer margin", s.outerMargin, 30f) { v -> form.update { it.copy(outerMargin = v) } }
                ToggleRow("Print a fold line", s.foldLine, { v -> form.update { it.copy(foldLine = v) } })
            },
            ToolTab("Pages", Ic.Pages) {
                PageRangeField(range, { range = it }, sizes.size, rangeError)
                if (blanks > 0) Notice("A booklet needs a multiple of four pages, so $blanks blank ${if (blanks == 1) "page is" else "pages are"} added at the end.")
            },
            ToolTab("How to print", Ic.Info) {
                Text(
                    "1. Print on both sides at 100% (“actual size”).\n" +
                        "2. Choose “flip on ${if (s.orientation == Orientation.LANDSCAPE) "short" else "long"} edge”.\n" +
                        "3. Stack the sheets, fold them in the middle and staple the fold.\n\n" +
                        "No two-sided printer? Print the odd pages, put the stack back in, then print the even pages. Try one sheet first.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            saveTab(name, { name = it }),
        ),
        preview = {
            if (plan.isEmpty()) EmptyState(Ic.Grid, "No preview", planError ?: rangeError ?: "Select at least one page.")
            else PreviewPager(plan.size, { plan[it].size.run { width / height } }, { "Paper ${it / 2 + 1}, ${if (it % 2 == 0) "front" else "back"}" }, rememberPagerState { plan.size }) { i ->
                plan.getOrNull(i)?.let { p -> SheetPreview(p, 0xFFFFFFFF.toInt(), emptyList(), null) { page, rot -> SourcePage(doc.file, page, rot) } }
            }
        },
    )
}
