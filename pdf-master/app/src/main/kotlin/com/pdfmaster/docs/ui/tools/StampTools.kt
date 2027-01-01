package com.pdfmaster.docs.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.Anchor
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.HeaderFooterSettings
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.PageNumberSettings
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.StampText
import com.pdfmaster.core.domain.WatermarkSettings
import com.pdfmaster.core.engine.ImagePipeline
import com.pdfmaster.core.engine.StampFactory
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceChip
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ColorRow
import com.pdfmaster.docs.ui.components.Group
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.work.NewJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

fun today(): String = DateFormat.getDateInstance(DateFormat.LONG).format(Date())

private val anchorNames = mapOf(
    Anchor.TOP_LEFT to "Top left", Anchor.TOP_CENTER to "Top center", Anchor.TOP_RIGHT to "Top right",
    Anchor.MIDDLE_LEFT to "Middle left", Anchor.CENTER to "Center", Anchor.MIDDLE_RIGHT to "Middle right",
    Anchor.BOTTOM_LEFT to "Bottom left", Anchor.BOTTOM_CENTER to "Bottom center", Anchor.BOTTOM_RIGHT to "Bottom right",
)

/** Small page with nine places to choose from. */
@Composable
private fun AnchorPicker(value: Anchor, onChange: (Anchor) -> Unit, middle: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column {
                for (row in Anchor.entries.chunked(3)) {
                    if (!middle && row[0] == Anchor.MIDDLE_LEFT) continue
                    Row {
                        for (a in row) Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).selectable(a == value, role = Role.RadioButton) { onChange(a) }
                                .semantics { contentDescription = anchorNames.getValue(a) },
                            Alignment.Center,
                        ) {
                            Surface(
                                Modifier.size(if (a == value) 24.dp else 12.dp), RoundedCornerShape(if (a == value) 7.dp else 4.dp),
                                if (a == value) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ) {}
                        }
                    }
                }
            }
        }
        Column {
            Text("Position", style = MaterialTheme.typography.bodyMedium)
            Text(anchorNames.getValue(value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun WatermarkPanel(s: WatermarkSettings, onChange: (WatermarkSettings) -> Unit, vm: ToolViewModel) {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.run({ path: String -> onChange(s.copy(imagePath = path, rotation = 0f)) }) { vm.adoptPicture(uri).path }
    }
    Group("Watermark") {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            ChoiceChip("Text", s.imagePath == null) { onChange(s.copy(imagePath = null)) }
            ChoiceChip("Picture", s.imagePath != null) { if (s.imagePath == null) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        }
        if (s.imagePath == null) {
            AppTextField(s.text, { onChange(s.copy(text = it)) }, "Text", error = if (s.text.isBlank()) "Enter a text" else null)
            SliderRow("Font size", s.fontSize, 12f..160f, { onChange(s.copy(fontSize = it.roundToInt().toFloat())) }, { "${it.roundToInt()} pt" })
            ToggleRow("Bold", s.bold, { onChange(s.copy(bold = it)) })
            ColorRow(s.color, { onChange(s.copy(color = it)) })
        } else {
            TonalButton("Choose another picture", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Icons.Rounded.Image)
            SliderRow("Width", s.imageScale, 0.05f..1f, { onChange(s.copy(imageScale = it)) }, { "${(it * 100).roundToInt()} % of the page" })
        }
        SliderRow("Opacity", s.opacity, 0.05f..1f, { onChange(s.copy(opacity = it)) }, { "${(it * 100).roundToInt()} %" })
        SliderRow("Rotation", ((s.rotation + 180) % 360) - 180, -180f..180f, { v -> onChange(s.copy(rotation = ((v / 5).roundToInt() * 5 + 360) % 360f)) }, { "${it.roundToInt()}°" })
        AnchorPicker(s.anchor, { onChange(s.copy(anchor = it)) })
        ToggleRow("Place behind the page content", s.behindContent, { onChange(s.copy(behindContent = it)) }, "Scans and pages with a filled background would hide it.")
    }
}

@Composable
fun NumbersPanel(s: PageNumberSettings, onChange: (PageNumberSettings) -> Unit) {
    Group("Page numbers") {
        var start by rememberSaveable { mutableStateOf(s.start.toString()) }
        LaunchedEffect(s.start) { if (start.toIntOrNull() != s.start) start = s.start.toString() }
        AppTextField(
            start, { t -> start = t; t.toIntOrNull()?.takeIf { it in 0..1_000_000 }?.let { onChange(s.copy(start = it)) } }, "First number", number = true,
            error = if (start.toIntOrNull()?.takeIf { it in 0..1_000_000 } == null) "Enter a whole number" else null,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            AppTextField(s.prefix, { onChange(s.copy(prefix = it)) }, "Text before", Modifier.weight(1f), placeholder = "Page ")
            AppTextField(s.suffix, { onChange(s.copy(suffix = it)) }, "Text after", Modifier.weight(1f))
        }
        AnchorPicker(s.anchor, { onChange(s.copy(anchor = it)) }, middle = false)
        SliderRow("Font size", s.fontSize, 6f..36f, { onChange(s.copy(fontSize = it.roundToInt().toFloat())) }, { "${it.roundToInt()} pt" })
        LengthSlider("Distance from the edge", s.margin, 40f) { onChange(s.copy(margin = it)) }
        ColorRow(s.color, { onChange(s.copy(color = it)) })
    }
}

@Composable
fun HeaderFooterPanel(s: HeaderFooterSettings, onChange: (HeaderFooterSettings) -> Unit) {
    val tokens = listOf("Page" to StampText.PAGE, "Total pages" to StampText.TOTAL, "Date" to StampText.DATE)

    @Composable
    fun part(title: String, text: String, align: HAlign, set: (String, HAlign) -> Unit) = Group(title) {
        AppTextField(text, { set(it, align) }, "Text")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            for ((label, token) in tokens) ChoiceChip("+ $label", false) { set((if (text.isEmpty() || text.endsWith(" ")) text else "$text ") + token, align) }
        }
        ChoiceRow(HAlign.entries, align, { it.label }, { set(text, it) })
    }
    part("Header", s.header, s.headerAlign) { t, a -> onChange(s.copy(header = t, headerAlign = a)) }
    part("Footer", s.footer, s.footerAlign) { t, a -> onChange(s.copy(footer = t, footerAlign = a)) }
    Group("Style") {
        SliderRow("Font size", s.fontSize, 6f..36f, { onChange(s.copy(fontSize = it.roundToInt().toFloat())) }, { "${it.roundToInt()} pt" })
        LengthSlider("Margins", s.margin, 40f) { onChange(s.copy(margin = it)) }
        ColorRow(s.color, { onChange(s.copy(color = it)) })
    }
}

@Composable
private fun StampScreen(
    vm: ToolViewModel, doc: WorkingDoc, sizes: List<SizePt>, suffix: String, valid: Boolean,
    spec: (pages: List<Int>?, name: String) -> JobSpec.Stamp, remember: () -> Unit, panel: @Composable () -> Unit,
) {
    val nav = LocalNavigator.current
    var range by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_$suffix") }
    val (pages, error) = remember(range, sizes.size) { pagesOf(range, sizes.size) }
    val job = spec(pages?.distinct()?.sorted() ?: emptyList(), name)
    val chosen = job.pages.orEmpty()
    PdfToolScaffold(
        vm, doc, if (error == null) "Applied to ${chosen.size} of ${sizes.size} pages" else error, "Create PDF", valid && error == null && name.isNotBlank(),
        {
            remember()
            vm.submit(NewJob(name, job), nav::job)
        },
        preview = {
            PreviewPager(sizes.size, { sizes[it].run { width / height } }, { "Page ${it + 1} of ${sizes.size}" }, rememberPagerState { sizes.size }) { i ->
                val elements = if (i in chosen) StampFactory.elements(job, sizes[i], chosen.indexOf(i), i, sizes.size) else emptyList()
                Box(Modifier.fillMaxSize()) {
                    SourcePage(doc.file, i)
                    StampOverlay(elements, sizes[i])
                }
            }
        },
    ) {
        panel()
        Group("Apply to") { PageRangeField(range, { range = it }, sizes.size, error) }
        NameField(name, { name = it })
    }
}

@Composable
private fun StampOverlay(elements: List<OverlayElement>, page: SizePt) {
    val path = elements.filterIsInstance<com.pdfmaster.core.domain.ImageElement>().firstOrNull()?.path
    val picture by produceState<android.graphics.Bitmap?>(null, path) { value = path?.let { withContext(Dispatchers.IO) { ImagePipeline.decode(File(it), 900) } } }
    OverlayCanvas(elements, page, Modifier.fillMaxSize()) { picture }
}

@Composable
fun WatermarkScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val f = vm.form("watermark", WatermarkSettings.serializer(), WatermarkSettings())
    StampScreen(vm, doc, sizes, "watermark", f.value.imagePath != null || f.value.text.isNotBlank(), { p, n -> JobSpec.Stamp(doc.source, p, watermark = f.value, outputName = n) }, {
        vm.remember("watermark", WatermarkSettings.serializer(), f.value.copy(imagePath = null))
    }) { WatermarkPanel(f.value, { f.value = it }, vm) }
}

@Composable
fun NumbersScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val f = vm.form("numbers", PageNumberSettings.serializer(), PageNumberSettings())
    StampScreen(vm, doc, sizes, "numbered", true, { p, n -> JobSpec.Stamp(doc.source, p, numbers = f.value, outputName = n) }, {
        vm.remember("numbers", PageNumberSettings.serializer(), f.value)
    }) { NumbersPanel(f.value) { f.value = it } }
}

@Composable
fun HeaderFooterScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val f = vm.form("header", HeaderFooterSettings.serializer(), HeaderFooterSettings())
    val date = remember { today() }
    StampScreen(vm, doc, sizes, "header", f.value.header.isNotBlank() || f.value.footer.isNotBlank(), { p, n -> JobSpec.Stamp(doc.source, p, headerFooter = f.value, dateText = date, outputName = n) }, {
        vm.remember("header", HeaderFooterSettings.serializer(), f.value)
    }) { HeaderFooterPanel(f.value) { f.value = it } }
}
