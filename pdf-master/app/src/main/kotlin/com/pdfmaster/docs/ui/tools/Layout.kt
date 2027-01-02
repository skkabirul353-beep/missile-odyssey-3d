package com.pdfmaster.docs.ui.tools

import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.PageRanges
import com.pdfmaster.core.domain.PaperSize
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.SheetPlan
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.core.domain.Units
import com.pdfmaster.core.engine.OverlayRenderer
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceChip
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.components.Workspace
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import java.io.File
import kotlin.math.roundToInt

/** Frame shared by every tool that works on one PDF: title, file name, large preview, settings as tabs and one clear export action. */
@Composable
fun PdfToolScaffold(
    vm: ToolViewModel, doc: WorkingDoc, hint: String?, action: String, enabled: Boolean, onExport: () -> Unit, tabs: List<ToolTab>, preview: (@Composable () -> Unit)?,
) {
    val nav = LocalNavigator.current
    AppScaffold(
        vm.tool.title, nav::back, "${doc.name} · ${pages(doc.pageCount)}",
        actions = { ActionIcon(Ic.Replace, "Use another document", vm::changeDocument) },
        bottomBar = { ExportBar(hint, action, onExport, enabled, vm.busy) },
    ) { p -> Workspace(tabs, Modifier.padding(p).consumeWindowInsets(p), preview) }
}

internal fun pages(n: Int) = "$n ${if (n == 1) "page" else "pages"}"

/** The last tab of every tool. */
fun saveTab(name: String, onChange: (String) -> Unit, ext: String = "pdf", label: String = "File name", more: @Composable () -> Unit = {}) = ToolTab("Save as", Ic.Save) {
    NameField(name, onChange, ext, label)
    Text("The result appears in Files. From there you can save it to your device or share it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    more()
}

/** Said before pictures or text leave a protected document, because those files can't be protected. */
@Composable
fun UnprotectedNotice(doc: WorkingDoc) {
    if (doc.wasEncrypted) Notice("This document is protected, but the new files won’t be. Anyone who gets them can read them.", warning = true)
}

fun rangeTab(text: String, onChange: (String) -> Unit, count: Int, error: String?) = ToolTab("Pages", Ic.Pages) {
    PageRangeField(text, onChange, count, error)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        ChoiceChip("All", text.isBlank()) { onChange("") }
        if (count > 1) {
            val odd = PageRanges.describe((0 until count step 2).toList())
            val even = PageRanges.describe((1 until count step 2).toList())
            ChoiceChip("Odd", text == odd) { onChange(odd) }
            ChoiceChip("Even", text == even) { onChange(even) }
            ChoiceChip("All but the first", text == "2-") { onChange("2-") }
        }
    }
}

/** Which document a form without a preview is about. */
@Composable
fun DocHeader(doc: WorkingDoc) = Row(Modifier.fillMaxWidth().glass(GlassShape.card).padding(Space.m), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
    Box(Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))) { PageImage(doc.file, 0, Modifier.fillMaxSize(), description = null) }
    Column {
        Text(doc.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${pages(doc.pageCount)} · ${Sizes.format(doc.file.length())}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NameField(name: String, onChange: (String) -> Unit, ext: String = "pdf", label: String = "File name") =
    AppTextField(name, onChange, label, suffix = ".$ext", error = if (name.isBlank()) "Enter a name" else null)

/** Pages chosen by the user as text. An empty text means all pages. */
fun pagesOf(text: String, count: Int): Pair<List<Int>?, String?> = if (text.isBlank()) {
    List(count) { it } to null
} else {
    when (val r = PageRanges.parse(text, count)) {
        is PageRanges.Result.Ok -> r.pages to null
        is PageRanges.Result.Error -> null to r.message
    }
}

@Composable
fun PageRangeField(text: String, onChange: (String) -> Unit, count: Int, error: String?, label: String = "Pages") {
    AppTextField(text, onChange, label, error = error, placeholder = "All pages", support = "For example 1-3, 7, 10-. Leave empty for all $count.")
}

@Composable
fun PaperPicker(paper: PaperSize, onChange: (PaperSize) -> Unit, allowNone: Boolean = false, none: Boolean = false, noneLabel: String = "", onNone: () -> Unit = {}) {
    val options = (if (allowNone) listOf("NONE") else emptyList()) + PaperSize.PRESETS.map { it.id } + "CUSTOM"
    val selected = if (none) "NONE" else paper.id
    ChoiceRow(options, selected, { id -> when (id) { "NONE" -> noneLabel; "CUSTOM" -> "Custom"; else -> PaperSize.PRESETS.first { it.id == id }.label } }, { id ->
        when (id) {
            "NONE" -> onNone()
            "CUSTOM" -> onChange(PaperSize.custom(paper.widthPt, paper.heightPt))
            else -> onChange(PaperSize.PRESETS.first { it.id == id })
        }
    })
    if (!none && paper.id == "CUSTOM") {
        val region = Region.current
        var w by rememberSaveable { mutableStateOf(region.number(paper.widthPt)) }
        var h by rememberSaveable { mutableStateOf(region.number(paper.heightPt)) }
        fun check(t: String) = region.parse(t, PaperSize.MIN_PT, PaperSize.MAX_PT)
        fun apply() {
            val a = check(w)
            val b = check(h)
            if (a != null && b != null) onChange(PaperSize.custom(a, b))
        }
        val range = "${region.number(PaperSize.MIN_PT)}–${region.text(PaperSize.MAX_PT)}"
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            AppTextField(w, { w = it; apply() }, "Short side", Modifier.weight(1f), number = true, suffix = region.unit, error = if (check(w) == null) range else null)
            AppTextField(h, { h = it; apply() }, "Long side", Modifier.weight(1f), number = true, suffix = region.unit, error = if (check(h) == null) range else null)
        }
    }
}

/** A distance on paper, shown in the unit of the region and kept in points. */
@Composable
fun LengthSlider(title: String, pt: Float, maxMm: Float, onChange: (Float) -> Unit) {
    val region = Region.current
    fun snap(v: Float) = (v / region.step).roundToInt() * region.step
    SliderRow(title, region.fromPt(pt), 0f..snap(region.fromPt(Units.mmToPt(maxMm))), { onChange(region.toPt(snap(it))) }, { region.text(region.toPt(snap(it))) })
}

// -------------------------------------------------------------------- previews

@Composable
fun OverlayCanvas(elements: List<OverlayElement>, page: SizePt, modifier: Modifier = Modifier, image: (com.pdfmaster.core.domain.ImageElement) -> android.graphics.Bitmap? = { null }) {
    Canvas(modifier) {
        drawIntoCanvas { c ->
            val n = c.nativeCanvas
            n.save()
            n.scale(size.width / page.width, size.height / page.height)
            for (e in elements) OverlayRenderer.draw(n, e, image)
            n.restore()
        }
    }
}

/** A planned sheet with real page pictures, exactly where the export will place them. */
@Composable
fun SheetPreview(
    plan: SheetPlan, background: Int, overlay: List<OverlayElement>, border: Pair<Int, Float>?, item: @Composable (pageIndex: Int, rotation: Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(background)).clipToBounds()) {
        val k = maxWidth / plan.size.width
        for (p in plan.placements) {
            val box = if (p.clipToCell) p.cell else p.content
            Box(Modifier.offset(k * box.left, k * box.top).size(k * box.width, k * box.height).clipToBounds()) {
                Box(
                    Modifier.offset(k * (p.content.left - box.left), k * (p.content.top - box.top))
                        .exactSize(k * p.content.width, k * p.content.height),
                ) { item(p.pageIndex, p.rotation) }
            }
        }
        if (border != null) Canvas(Modifier.fillMaxSize()) {
            val s = size.width / plan.size.width
            for (p in plan.placements) {
                val r = p.cell
                drawRect(Color(border.first), androidx.compose.ui.geometry.Offset(r.left * s, r.top * s), androidx.compose.ui.geometry.Size(r.width * s, r.height * s), style = androidx.compose.ui.graphics.drawscope.Stroke((border.second * s).coerceAtLeast(1f)))
            }
        }
        if (overlay.isNotEmpty()) OverlayCanvas(overlay, plan.size, Modifier.fillMaxSize())
    }
}

/** Exact size measured from the top-left corner, even when larger than the parent. */
private fun Modifier.exactSize(w: Dp, h: Dp): Modifier = layout { m, c ->
    val p = m.measure(Constraints.fixed(w.roundToPx(), h.roundToPx()))
    layout(p.width.coerceAtMost(c.maxWidth), p.height.coerceAtMost(c.maxHeight)) { p.place(0, 0) }
}

@Composable
fun SourcePage(file: File, page: Int, rotation: Int = 0) = PageImage(file, page, Modifier.fillMaxSize(), rotation)
