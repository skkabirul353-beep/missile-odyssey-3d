package com.pdfmaster.docs.ui.tools

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.Orientation
import com.pdfmaster.core.domain.PageRef
import com.pdfmaster.core.domain.PaperSize
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.docs.data.DamagedFile
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.FactRow
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.PdfPreviewCanvas
import com.pdfmaster.docs.ui.components.Pill
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.Stepper
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.components.Workspace
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.work.NewJob
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

// -------------------------------------------------------------------- crop

private val FULL = RectPt(0f, 0f, 1f, 1f)
private enum class CropScope(val label: String) { ALL("All pages"), THIS("This page"), ODD("Odd pages"), EVEN("Even pages") }

/**
 * White margins of a page picture as the frame that remains without them, or null for an empty page. Almost-white
 * pixels count as paper, and a small rim is kept.
 */
internal fun contentFrame(b: Bitmap): RectPt? {
    val w = b.width
    val h = b.height
    val row = IntArray(w)
    var l = w
    var t = h
    var r = -1
    var bottom = -1
    for (y in 0 until h) {
        b.getPixels(row, 0, w, 0, y, w, 1)
        for (x in 0 until w) {
            val c = row[x]
            if ((c shr 16 and 255) < 235 || (c shr 8 and 255) < 235 || (c and 255) < 235) {
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > bottom) bottom = y
            }
        }
    }
    if (r < 0) return null
    val rim = w * 0.015f
    return RectPt(((l - rim) / w).coerceAtLeast(0f), ((t - rim) / h).coerceAtLeast(0f), ((r + 1 + rim) / w).coerceAtMost(1f), ((bottom + 1 + rim) / h).coerceAtMost(1f))
}

@Composable
fun CropScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val nav = LocalNavigator.current
    val pdf = LocalPdf.current
    val scope = rememberCoroutineScope()
    val form = vm.form("crop", MapSerializer(Int.serializer(), RectPt.serializer()), emptyMap(), remember = false)
    val frames = form.value
    var target by rememberSaveable { mutableStateOf(CropScope.ALL) }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_cropped") }
    var trimming by remember { mutableIntStateOf(-1) }
    val pager = rememberPagerState { sizes.size }
    val page = pager.currentPage
    fun targets() = when (target) {
        CropScope.ALL -> sizes.indices.toList()
        CropScope.THIS -> listOf(page)
        CropScope.ODD -> sizes.indices.filter { it % 2 == 0 }
        CropScope.EVEN -> sizes.indices.filter { it % 2 == 1 }
    }
    fun set(f: RectPt) = form.update { m -> m + targets().plus(page).distinct().associateWith { f } }
    val real = frames.filterValues { it != FULL }
    PdfToolScaffold(
        vm, doc, if (trimming >= 0) "Checking page ${trimming + 1} of ${sizes.size}…" else if (real.isEmpty()) "Drag the corners or edges of the frame" else "${pages(real.size)} will be cropped", "Crop", real.isNotEmpty() && name.isNotBlank() && trimming < 0,
        { vm.submit(NewJob(name, JobSpec.Crop(doc.source, real, name)), nav::job) },
        listOf(
            ToolTab("Area", Ic.CropPdf) {
                ChoiceRow(if (sizes.size == 1) listOf(CropScope.THIS) else CropScope.entries, if (sizes.size == 1) CropScope.THIS else target, { it.label }, { target = it })
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    SecondaryButton("Trim white margins", {
                        scope.launch {
                            val found = HashMap<Int, RectPt>()
                            for (i in targets()) {
                                trimming = i
                                val b = pdf.page(doc.file, i, 320) ?: continue
                                withContext(Dispatchers.Default) { contentFrame(b) }?.let { found[i] = it }
                            }
                            trimming = -1
                            form.update { it + found }
                        }
                    }, icon = Ic.Wand, enabled = trimming < 0)
                    SecondaryButton("Reset", { form.update { m -> m - targets().toSet() } }, icon = Ic.Reset, enabled = real.isNotEmpty())
                }
            },
            ToolTab("Margins", Ic.Margins) {
                val f = frames[page] ?: FULL
                val s = sizes[page]
                Text("Cut from page ${page + 1}", style = MaterialTheme.typography.bodyMedium)
                CutSlider("Left", f.left, s.width) { set(f.copy(left = it.coerceAtMost(f.right - 0.05f))) }
                CutSlider("Right", 1 - f.right, s.width) { set(f.copy(right = (1 - it).coerceAtLeast(f.left + 0.05f))) }
                CutSlider("Top", f.top, s.height) { set(f.copy(top = it.coerceAtMost(f.bottom - 0.05f))) }
                CutSlider("Bottom", 1 - f.bottom, s.height) { set(f.copy(bottom = (1 - it).coerceAtLeast(f.top + 0.05f))) }
            },
            ToolTab("Save as", Ic.Save) {
                NameField(name, { name = it })
                Notice("The cut parts are no longer shown or printed, but they stay inside the file. Don’t use cropping to remove confidential content.", warning = true)
            },
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(pager, Modifier.fillMaxSize().padding(bottom = 44.dp), userScrollEnabled = false, key = { it }) { i ->
                CropCanvas(sizes[i].run { width / height }, frames[i] ?: FULL, { set(it) }) { SourcePage(doc.file, i) }
            }
            Row(Modifier.align(Alignment.BottomCenter), Arrangement.Center, Alignment.CenterVertically) {
                if (sizes.size > 1) ActionIcon(Ic.ChevronLeft, "Previous preview", { scope.launch { pager.animateScrollToPage(page - 1) } }, enabled = page > 0)
                val f = frames[page] ?: FULL
                Pill("Page ${page + 1} of ${sizes.size} · ${Region.current.text(f.width * sizes[page].width, f.height * sizes[page].height)}")
                if (sizes.size > 1) ActionIcon(Ic.ChevronRight, "Next preview", { scope.launch { pager.animateScrollToPage(page + 1) } }, enabled = page < sizes.size - 1)
            }
        }
    }
}

@Composable
private fun CutSlider(title: String, share: Float, side: Float, onChange: (Float) -> Unit) =
    SliderRow(title, share, 0f..0.9f, onChange, { Region.current.text(it * side) })

/** The page with a frame that can be dragged at its corners, its edges, or as a whole. */
@Composable
private fun CropCanvas(ratio: Float, frame: RectPt, onChange: (RectPt) -> Unit, content: @Composable () -> Unit) {
    val current by rememberUpdatedState(frame)
    val change by rememberUpdatedState(onChange)
    val color = MaterialTheme.colorScheme.primary
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
        val w = minOf(maxWidth - 40.dp, (maxHeight - 32.dp) * ratio).coerceAtLeast(40.dp)
        Box(Modifier.size(w, w / ratio).shadow(3.dp).background(Color.White)) { content() }
        // The touch area reaches beyond the page, so that corners at the page edge are easy to grab.
        Canvas(
            Modifier.size(w + 40.dp, w / ratio + 32.dp).testTag("crop").pointerInput(ratio) {
                val px = 20.dp.toPx()
                val py = 16.dp.toPx()
                val grip = 30.dp.toPx()
                var l = false
                var r = false
                var t = false
                var b = false
                // Several movements can arrive before the screen is drawn again, so the frame is carried along here.
                var f = current
                detectDragGestures(onDragStart = { o ->
                    val pw = size.width - 2 * px
                    val ph = size.height - 2 * py
                    f = current
                    val x = o.x - px
                    val y = o.y - py
                    l = abs(x - f.left * pw) < grip
                    r = !l && abs(x - f.right * pw) < grip
                    t = abs(y - f.top * ph) < grip
                    b = !t && abs(y - f.bottom * ph) < grip
                }) { c, d ->
                    c.consume()
                    val dx = d.x / (size.width - 2 * px)
                    val dy = d.y / (size.height - 2 * py)
                    f = if (!l && !r && !t && !b) {
                        val mx = dx.coerceIn(-f.left, 1 - f.right)
                        val my = dy.coerceIn(-f.top, 1 - f.bottom)
                        RectPt(f.left + mx, f.top + my, f.right + mx, f.bottom + my)
                    } else RectPt(
                        if (l) (f.left + dx).coerceIn(0f, f.right - 0.05f) else f.left, if (t) (f.top + dy).coerceIn(0f, f.bottom - 0.05f) else f.top,
                        if (r) (f.right + dx).coerceIn(f.left + 0.05f, 1f) else f.right, if (b) (f.bottom + dy).coerceIn(f.top + 0.05f, 1f) else f.bottom,
                    )
                    change(f)
                }
            }.semantics { contentDescription = "Crop frame. Exact values are in Margins." },
        ) {
            val px = 20.dp.toPx()
            val py = 16.dp.toPx()
            val pw = size.width - 2 * px
            val ph = size.height - 2 * py
            val f = Rect(px + frame.left * pw, py + frame.top * ph, px + frame.right * pw, py + frame.bottom * ph)
            val shade = Color.Black.copy(alpha = 0.5f)
            drawRect(shade, Offset(px, py), Size(pw, f.top - py))
            drawRect(shade, Offset(px, f.bottom), Size(pw, py + ph - f.bottom))
            drawRect(shade, Offset(px, f.top), Size(f.left - px, f.height))
            drawRect(shade, Offset(f.right, f.top), Size(px + pw - f.right, f.height))
            drawRect(color, f.topLeft, f.size, style = Stroke(2.dp.toPx()))
            for (k in 1..2) {
                drawLine(color.copy(alpha = 0.35f), Offset(f.left + f.width * k / 3, f.top), Offset(f.left + f.width * k / 3, f.bottom), 1.dp.toPx())
                drawLine(color.copy(alpha = 0.35f), Offset(f.left, f.top + f.height * k / 3), Offset(f.right, f.top + f.height * k / 3), 1.dp.toPx())
            }
            for (c in listOf(f.topLeft, f.topRight, f.bottomLeft, f.bottomRight)) {
                drawCircle(Color.White, 9.dp.toPx(), c)
                drawCircle(color, 7.dp.toPx(), c)
            }
            for (c in listOf(f.topCenter, f.bottomCenter)) drawRoundRect(color, c - Offset(12.dp.toPx(), 3.dp.toPx()), Size(24.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx()))
            for (c in listOf(f.centerLeft, f.centerRight)) drawRoundRect(color, c - Offset(3.dp.toPx(), 12.dp.toPx()), Size(6.dp.toPx(), 24.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
    }
}

// -------------------------------------------------------------------- grayscale

@Composable
fun GrayscaleScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val nav = LocalNavigator.current
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_gray") }
    var gray by rememberSaveable { mutableStateOf(true) }
    PdfToolScaffold(
        vm, doc, "All ${pages(sizes.size)} become gray", "Convert", name.isNotBlank(), { vm.submit(NewJob(name, JobSpec.Grayscale(doc.source, name)), nav::job) },
        listOf(
            ToolTab("Look", Ic.Grayscale) {
                ChoiceRow(listOf(true, false), gray, { if (it) "After" else "Before" }, { gray = it })
                Text("Text stays text, drawings stay sharp, and brightness doesn’t change. The colors remain in the file below a neutral layer, so it doesn’t get smaller.", style = MaterialTheme.typography.bodyMedium)
            },
            saveTab(name, { name = it }),
        ),
    ) { DocPreview(doc, sizes, gray) }
}

// -------------------------------------------------------------------- blank document

@Serializable
data class BlankSettings(val paper: PaperSize = PaperSize.A4, val orientation: Orientation = Orientation.PORTRAIT, val count: Int = 1)

@Composable
fun BlankScreen(vm: ToolViewModel) {
    val nav = LocalNavigator.current
    val form = vm.form("blank", BlankSettings.serializer(), BlankSettings(Region.current.paper), remember = false)
    val s = form.value
    val size = s.paper.oriented(s.orientation)
    var name by rememberSaveable { mutableStateOf("Blank document") }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    AppScaffold(vm.tool.title, nav::back, bottomBar = {
        ExportBar("${pages(s.count)}, ${Region.current.text(size.width, size.height)}", "Create PDF", { vm.submit(NewJob(name, JobSpec.Assemble(emptyList(), List(s.count) { PageRef.Blank(size) }, name)), nav::job) }, name.isNotBlank(), vm.busy)
    }) { p ->
        Workspace(
            listOf(
                ToolTab("Paper", Ic.Paper) {
                    PaperPicker(s.paper, { v -> form.update { it.copy(paper = v) } })
                    ChoiceRow(Orientation.entries, s.orientation, { it.label }, { o -> form.update { it.copy(orientation = o) } })
                    Stepper("Pages", s.count, 1..500) { n -> form.update { it.copy(count = n) } }
                },
                saveTab(name, { name = it }) { Text("Afterwards you can write and draw on it with Annotate.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            ),
            Modifier.padding(p).consumeWindowInsets(p),
        ) { PdfPreviewCanvas(size.width / size.height) { Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(Ic.BlankPdf, null, Modifier.size(48.dp), tint = Color(0xFFC6D0E0)) } } }
    }
}

// -------------------------------------------------------------------- repair

/** A file that may be too damaged to be opened, so it is never shown through the normal document gate. */
@Composable
fun RepairScreen(vm: ToolViewModel) {
    val nav = LocalNavigator.current
    var found by remember { mutableStateOf<DamagedFile?>(null) }
    val recent by vm.recent.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    fun show(d: DamagedFile) { found = d; name = FileNames.baseName(d.name) + "_repaired" }
    val pick = rememberPdfPicker { u -> vm.run(::show) { vm.documents.importDamaged(u) } }
    val start = vm.startDocument
    LaunchedEffect(start) { if (start != null && found == null) vm.run(::show) { vm.documents.examine(start) } }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    val d = found
    AppScaffold(vm.tool.title, if (d == null) nav::back else ({ found = null }), bottomBar = {
        if (d != null) ExportBar("Your original isn’t changed", "Repair", { vm.submit(NewJob(name, JobSpec.Repair(SourceFile(d.file.path, d.name), name)), nav::job) }, name.isNotBlank(), vm.busy)
    }) { p ->
        if (d == null) {
            LazyColumn(Modifier.fillMaxSize().padding(p), contentPadding = PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                item { ToolIntro(vm.tool) { PrimaryButton("Choose a PDF", pick, icon = Ic.FolderOpen, busy = vm.busy) } }
                item { Notice("Helps when the index of a file is missing or wrong, for example after an interrupted download or copy. Content that is no longer in the file can’t be brought back.") }
                if (recent.isNotEmpty()) item { SectionHeader("Recent documents", Modifier.padding(top = Space.s)) }
                items(recent, { it.id }) { r -> DocumentRow(r, vm.documents, { vm.run(::show) { vm.documents.examine(r.id) } }) }
            }
        } else Workspace(listOf(ToolTab("File", Ic.Repair) {
            SettingsCard("Condition") {
                Text(d.name, style = MaterialTheme.typography.titleSmall)
                FactRow("Size", Sizes.format(d.file.length()))
                FactRow("File index", if (d.indexOk) "Intact" else "Damaged or missing")
                FactRow("Opens now", if (d.pages > 0) "Yes, ${pages(d.pages)}" else "No")
            }
            if (d.indexOk && d.pages > 0) Notice("This file looks healthy. Repairing only writes it again in a clean form.")
            NameField(name, { name = it })
        }), Modifier.padding(p).consumeWindowInsets(p), null)
    }
}
