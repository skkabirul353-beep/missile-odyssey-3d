package com.pdfmaster.docs.ui.tools

import com.pdfmaster.docs.ui.components.shrink
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.CompressionSettings
import com.pdfmaster.core.domain.DocumentInfo
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.ImageFormat
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.MetadataValues
import com.pdfmaster.core.domain.NamedPages
import com.pdfmaster.core.domain.PageGroups
import com.pdfmaster.core.domain.PageRanges
import com.pdfmaster.core.domain.PermissionSettings
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.Secrets
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.Origin
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.EditedImage
import com.pdfmaster.docs.ui.LanguagesRoute
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.FactRow
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.PasswordField
import com.pdfmaster.docs.ui.components.PdfPageThumbnail
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.components.Workspace
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.glass
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.work.NewJob
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

@Composable
internal fun DocPreview(doc: WorkingDoc, sizes: List<SizePt>, gray: Boolean = false) =
    PreviewPager(sizes.size, { sizes[it].run { width / height } }, { "Page ${it + 1} of ${sizes.size}" }, rememberPagerState { sizes.size }) { PageImage(doc.file, it, Modifier.fillMaxSize(), gray = gray) }

// -------------------------------------------------------------------- split

enum class SplitMode(val label: String) { EVERY("Every page"), RANGES("Page ranges"), FIXED("Every N pages"), EQUAL("Equal parts"), SELECT("Extract pages") }

@Serializable
data class SplitSettings(val mode: SplitMode = SplitMode.EVERY, val ranges: String = "", val number: Int = 2, val single: Boolean = true)

/** Page groups for the chosen mode, or an error the user can act on. */
fun splitGroups(s: SplitSettings, count: Int): Pair<List<List<Int>>, String?> = when (s.mode) {
    SplitMode.EVERY -> List(count) { listOf(it) } to null
    SplitMode.FIXED -> if (s.number < 1) emptyList<List<Int>>() to "Use at least one page per file" else PageGroups.fixedSize(count, s.number) to null
    SplitMode.EQUAL -> if (s.number < 1) emptyList<List<Int>>() to "Use at least one part" else PageGroups.equalParts(count, s.number) to null
    SplitMode.RANGES -> PageRanges.parseGroups(s.ranges, count)
    SplitMode.SELECT -> when (val r = PageRanges.parse(s.ranges, count)) {
        is PageRanges.Result.Ok -> (if (s.single) listOf(r.pages) else r.pages.map { listOf(it) }) to null
        is PageRanges.Result.Error -> emptyList<List<Int>>() to r.message
    }
}

@Composable
fun SplitFields(s: SplitSettings, onChange: (SplitSettings) -> Unit, error: String?, modes: List<SplitMode> = SplitMode.entries) {
    ChoiceRow(modes, s.mode, { it.label }, { onChange(s.copy(mode = it)) })
    when (s.mode) {
        SplitMode.EVERY -> Text("Saves each page as its own PDF.", style = MaterialTheme.typography.bodyMedium)
        SplitMode.RANGES -> AppTextField(s.ranges, { onChange(s.copy(ranges = it)) }, "Ranges", error = error.takeIf { s.ranges.isNotBlank() }, support = "Each range becomes one file, for example 1-3, 4-10, 11-")
        SplitMode.SELECT -> {
            AppTextField(s.ranges, { onChange(s.copy(ranges = it)) }, "Pages to extract", error = error.takeIf { s.ranges.isNotBlank() }, support = "For example 2, 5-8")
            ToggleRow("Save as one PDF", s.single, { onChange(s.copy(single = it)) }, "Turn off to save every page separately.")
        }
        SplitMode.FIXED, SplitMode.EQUAL -> {
            var text by rememberSaveable(s.mode) { mutableStateOf(s.number.toString()) }
            AppTextField(text, { t -> text = t; onChange(s.copy(number = t.toIntOrNull() ?: 0)) }, if (s.mode == SplitMode.FIXED) "Pages per file" else "Number of files", number = true, error = error)
        }
    }
}

/** Starts a new file at [page], or joins it to the file before when one started there already. */
internal fun toggleCut(groups: List<List<Int>>, page: Int, count: Int): String {
    val whole = groups.flatten() == List(count) { it }
    val starts = (if (whole) groups.map { it.first() }.toSet() else setOf(0)).let { if (page in it) it - page else it + page } + 0
    val l = starts.sorted()
    return l.mapIndexed { i, a -> PageRanges.describe((a until (l.getOrNull(i + 1) ?: count)).toList()) }.joinToString(", ")
}

@Composable
private fun groupColors(): List<Color> = Category.entries.map { it.accent(MaterialTheme.extra).ink }

/** All pages at a glance. [mark] tells to which new file a page goes, or null when it is left out. */
@Composable
private fun PageMap(doc: WorkingDoc, sizes: List<SizePt>, hint: String, mark: (Int) -> Int?, caption: (Int) -> String, action: String, onTap: ((Int) -> Unit)?) {
    val colors = groupColors()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyVerticalGrid(
            GridCells.Adaptive(if (LocalConfiguration.current.screenWidthDp >= 840) 140.dp else 104.dp), Modifier.weight(1f).testTag("pagemap"), contentPadding = PaddingValues(Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            items(sizes.size, { it }) { i ->
                val m = mark(i)
                PdfPageThumbnail(
                    doc.file, i, sizes[i], m != null, m?.let { colors[it % colors.size] } ?: MaterialTheme.colorScheme.outline, caption(i),
                    Modifier.then(if (onTap != null) Modifier.clickable(onClickLabel = action) { onTap(i) } else Modifier), dim = m == null,
                )
            }
        }
        Text(hint, Modifier.padding(horizontal = Space.l, vertical = Space.s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NewFiles(names: List<String>, groups: List<List<Int>>) {
    val colors = groupColors()
    names.take(30).forEachIndexed { i, n ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(colors[i % colors.size], CircleShape))
            Text(n, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(pages(groups[i].size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (names.size > 30) Text("and ${names.size - 30} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun SplitScreen(vm: ToolViewModel) = DocGate(vm, { it.extract || it.assemble }) { doc, sizes ->
    val nav = LocalNavigator.current
    val form = vm.form("split", SplitSettings.serializer(), SplitSettings(), remember = false)
    val s = form.value
    var base by rememberSaveable { mutableStateOf(doc.baseName) }
    val (groups, error) = remember(s, sizes.size) { splitGroups(s, sizes.size) }
    val names = remember(groups, base) { FileNames.splitNames(FileNames.sanitize(base), groups) }
    val fileOf = remember(groups) { HashMap<Int, Int>().apply { groups.forEachIndexed { g, l -> l.forEach { putIfAbsent(it, g) } } } }
    PdfToolScaffold(
        vm, doc, if (groups.isNotEmpty()) "Creates ${groups.size} ${if (groups.size == 1) "file" else "files"}" else error, "Split", groups.isNotEmpty() && base.isNotBlank(),
        { vm.submit(NewJob(base, JobSpec.Split(doc.source, groups.mapIndexed { i, g -> NamedPages(names[i], g) }, base)), nav::job) },
        listOf(
            ToolTab("Method", Ic.Scissors) { SplitFields(s, { form.value = it }, error, SplitMode.entries - SplitMode.SELECT) },
            ToolTab("New files", Ic.Files) {
                AppTextField(base, { base = it }, "File names start with", error = if (base.isBlank()) "Enter a name" else null)
                NewFiles(names, groups)
            },
        ),
    ) {
        PageMap(
            doc, sizes, if (s.mode == SplitMode.RANGES) "Tap a page to start a new file there. Tap it again to join the files." else "The colors show which pages go together. Tap a page to cut before it.",
            { fileOf[it] }, { i -> fileOf[i]?.let { "File ${it + 1}" } ?: "Left out" }, "Cut before this page",
        ) { i -> if (i > 0) form.value = s.copy(mode = SplitMode.RANGES, ranges = toggleCut(groups, i, sizes.size)) }
    }
}

@Composable
fun ExtractScreen(vm: ToolViewModel) = DocGate(vm, { it.extract || it.assemble }) { doc, sizes ->
    val nav = LocalNavigator.current
    val form = vm.form("extract", SplitSettings.serializer(), SplitSettings(SplitMode.SELECT), remember = false)
    val s = form.value
    var base by rememberSaveable { mutableStateOf("${doc.baseName}_pages") }
    val (groups, error) = remember(s, sizes.size) { splitGroups(s, sizes.size) }
    val chosen = remember(groups) { groups.flatten() }
    val names = remember(groups, base) { if (groups.size == 1) listOf(FileNames.sanitize(base)) else FileNames.splitNames(FileNames.sanitize(base), groups) }
    PdfToolScaffold(
        vm, doc, when { s.ranges.isBlank() -> "Tap the pages you want to keep"; error != null -> error; else -> "${pages(chosen.size)} in ${groups.size} ${if (groups.size == 1) "file" else "files"}" },
        "Extract", groups.isNotEmpty() && base.isNotBlank(),
        { vm.submit(NewJob(base, JobSpec.Split(doc.source, groups.mapIndexed { i, g -> NamedPages(names[i], g) }, base)), nav::job) },
        listOf(
            ToolTab("Pages", Ic.Pages) {
                AppTextField(s.ranges, { form.value = s.copy(ranges = it) }, "Pages to extract", error = error.takeIf { s.ranges.isNotBlank() }, support = "For example 2, 5-8")
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    SecondaryButton("All", { form.value = s.copy(ranges = PageRanges.describe(List(sizes.size) { it })) })
                    SecondaryButton("None", { form.value = s.copy(ranges = "") }, enabled = s.ranges.isNotEmpty())
                }
                ToggleRow("Save as one PDF", s.single, { form.value = s.copy(single = it) }, "Turn off to save every page separately.")
            },
            saveTab(base, { base = it }),
        ),
    ) {
        PageMap(doc, sizes, "The original keeps all its pages.", { if (it in chosen) 0 else null }, { i -> chosen.indexOf(i).let { if (it < 0) "Page ${i + 1}" else if (s.single) "No. ${it + 1}" else "File ${it + 1}" } }, "Choose this page") { i ->
            form.value = s.copy(ranges = PageRanges.describe(if (i in chosen) chosen - i else (chosen + i).let { l -> if (chosen == chosen.sorted()) l.sorted() else l }))
        }
    }
}

// -------------------------------------------------------------------- compress

private class Level(val name: String, val hint: String, val icon: ImageVector, val settings: CompressionSettings?)
private val levels get() = listOf(
    Level("Low", "Best quality", Ic.Quality, CompressionSettings.LOW), Level("Medium", "Balanced", Ic.Compare, CompressionSettings.MEDIUM),
    Level("High", "Smallest file", Ic.Compress, CompressionSettings.HIGH), Level("Custom", "You decide", Ic.Tune, null),
)

@Composable
fun CompressFields(s: CompressionSettings, onChange: (CompressionSettings) -> Unit) {
    var custom by rememberSaveable { mutableStateOf(levels.none { it.settings == s }) }
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) {
        for (l in levels) {
            val on = if (l.settings == null) custom else !custom && l.settings == s
            Column(
                Modifier.weight(1f).glass(GlassShape.chip, if (on) Glass.TINT else Glass.INSET).clip(GlassShape.chip)
                    .selectable(on, role = Role.RadioButton) { custom = l.settings == null; l.settings?.let(onChange) }.padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(l.icon, null, Modifier.size(24.dp), tint = if (on) c.primary else c.onSurfaceVariant)
                Text(l.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1, autoSize = shrink(MaterialTheme.typography.labelLarge))
                Text(l.hint, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, autoSize = shrink(MaterialTheme.typography.labelSmall))
            }
        }
    }
    if (custom) {
        SliderRow("Picture resolution", s.dpi.toFloat(), 50f..300f, { onChange(s.copy(dpi = (it / 10).roundToInt() * 10)) }, { "${it.roundToInt()} dpi" })
        SliderRow("Picture quality", s.quality.toFloat(), 20f..95f, { onChange(s.copy(quality = it.roundToInt())) }, { "${it.roundToInt()}%" })
    } else {
        Text(
            when (s) {
                CompressionSettings.LOW -> "Pictures keep ${s.dpi} dpi. Good for printing."
                CompressionSettings.MEDIUM -> "Pictures get ${s.dpi} dpi. Good for reading and sharing."
                else -> "Pictures get ${s.dpi} dpi and become visibly softer."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Two bars that compare the size now and afterwards. */
@Composable
fun SizeGauge(before: Long, after: Long?, label: String, pending: Boolean = false, from: String = "Now") {
    val c = MaterialTheme.colorScheme
    val share by animateFloatAsState(if (after == null) 0f else (after / before.toFloat()).coerceIn(0.02f, 1f), label = "size")

    @Composable
    fun bar(name: String, value: String, k: Float, color: Color) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(name, Modifier.width(76.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.surfaceContainerHigh)) { Box(Modifier.fillMaxWidth(k).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(color)) }
        Text(value, Modifier.widthIn(min = 64.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        bar(from, Sizes.format(before), 1f, c.outline)
        bar(label, if (pending) "…" else after?.let { (if (label == "Estimated") "≈ " else "") + Sizes.format(it) } ?: "Unknown", share, MaterialTheme.extra.success)
    }
}

@Composable
fun CompressScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val nav = LocalNavigator.current
    val form = vm.form("compress", CompressionSettings.serializer(), CompressionSettings.MEDIUM)
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_compressed") }
    val original = doc.file.length()
    var estimate by remember { mutableStateOf<Long?>(null) }
    var estimating by remember { mutableStateOf(true) }
    LaunchedEffect(form.value) {
        estimating = true
        delay(350)
        estimate = vm.estimate(doc, form.value)
        estimating = false
    }
    val e = estimate
    PdfToolScaffold(
        vm, doc, when { estimating -> "Estimating the new size…"; e == null -> "${Sizes.format(original)} now"; Sizes.reductionPercent(original, e) < 1 -> "${Sizes.format(original)}. This level won’t make it smaller"; else -> "${Sizes.format(original)} → about ${Sizes.format(e)}, ${Sizes.reductionPercent(original, e).coerceAtLeast(0)}% less" },
        "Compress", name.isNotBlank(),
        {
            vm.remember("compress", CompressionSettings.serializer(), form.value)
            vm.submit(NewJob(name, JobSpec.Compress(doc.source, form.value, name)), nav::job)
        },
        listOf(
            ToolTab("Level", Ic.Compress) { CompressFields(form.value) { form.value = it } },
            ToolTab("Size", Ic.Info) {
                SizeGauge(original, e, "Estimated", estimating)
                if (!estimating && e != null && e > original * 95 / 100) Text("This document is already compact. Further reduction will be limited.", style = MaterialTheme.typography.bodyMedium)
                Notice("Only pictures are compressed. Text, drawings and page sizes stay exactly as they are, so a document without large pictures may hardly get smaller. You can compare the result with the original afterwards.")
            },
            saveTab(name, { name = it }),
        ),
    ) { DocPreview(doc, sizes) }
}

// -------------------------------------------------------------------- images

@Serializable
data class ToImagesSettings(val format: ImageFormat = ImageFormat.JPG, val dpi: Int = 150, val quality: Int = 90, val zip: Boolean = false)

@Composable
fun ToImagesFields(s: ToImagesSettings, onChange: (ToImagesSettings) -> Unit) {
    ChoiceRow(ImageFormat.entries, s.format, { it.name }, { onChange(s.copy(format = it)) })
    val dpis = listOf(72 to "Screen", 150 to "Standard", 300 to "Print", 600 to "Fine print")
    ChoiceRow(dpis, dpis.firstOrNull { it.first == s.dpi }, { "${it.second}, ${it.first} dpi" }, { onChange(s.copy(dpi = it.first)) })
    SliderRow("Resolution", s.dpi.toFloat(), 50f..600f, { onChange(s.copy(dpi = (it / 10).roundToInt() * 10)) }, { "${it.roundToInt()} dpi" })
    if (s.format != ImageFormat.PNG) SliderRow("Quality", s.quality.toFloat(), 30f..100f, { onChange(s.copy(quality = it.roundToInt())) }, { "${it.roundToInt()}%" })
    ToggleRow("Pack into one ZIP file", s.zip, { onChange(s.copy(zip = it)) }, "Otherwise each page is saved as its own picture.")
}

@Composable
fun ToImagesScreen(vm: ToolViewModel) = DocGate(vm, { it.extract }) { doc, sizes ->
    val nav = LocalNavigator.current
    val form = vm.form("toImages", ToImagesSettings.serializer(), ToImagesSettings())
    val s = form.value
    var range by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf(doc.baseName) }
    val (pages, error) = remember(range, sizes.size) { pagesOf(range, sizes.size) }
    val first = pages?.firstOrNull()?.let { sizes[it] }
    PdfToolScaffold(
        vm, doc,
        if (pages != null && first != null) "${pages.distinct().size} ${s.format.name} ${if (pages.size == 1) "picture" else "pictures"}, ${(first.width * s.dpi / 72).roundToInt()} × ${(first.height * s.dpi / 72).roundToInt()} pixels" + (if (s.zip) ", in a ZIP file" else "") else error,
        "Save pictures", pages != null && name.isNotBlank(),
        {
            vm.remember("toImages", ToImagesSettings.serializer(), s)
            vm.submit(NewJob(name, JobSpec.PdfToImages(doc.source, pages!!.distinct(), s.format, s.dpi, s.quality, s.zip, name)), nav::job)
        },
        listOf(
            ToolTab("Format", Ic.Picture) { ToImagesFields(s) { form.value = it } },
            rangeTab(range, { range = it }, sizes.size, error),
            saveTab(name, { name = it }, if (s.zip) "zip" else s.format.ext, "Names start with") { UnprotectedNotice(doc) },
        ),
    ) { DocPreview(doc, sizes) }
}

// -------------------------------------------------------------------- text recognition

@Composable
fun LanguagePanel(selected: List<String>, onChange: (List<String>) -> Unit, vm: ToolViewModel) {
    val nav = LocalNavigator.current
    val installed by produceState(emptyList<String>()) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vm.installedLanguages } }
    Column {
        for (l in installed) {
            val on = l in selected
            Row(
                Modifier.fillMaxWidth().heightIn(min = Space.touch).toggleable(on, role = Role.Checkbox) { onChange(if (it) selected + l else selected - l) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(on, null, Modifier.padding(end = Space.m))
                Text(OcrLanguages.displayName(l), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (selected.isEmpty()) Text("Choose at least one language.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (selected.size > 2) Text("Fewer languages give faster and better results.", style = MaterialTheme.typography.bodySmall)
        SecondaryButton("Manage languages", { nav.open(LanguagesRoute) })
    }
}

private val languageList = ListSerializer(String.serializer())

@Composable
fun SearchableScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, sizes ->
    val nav = LocalNavigator.current
    val langs = vm.form("ocrLanguages", languageList, listOf("eng"))
    var skip by rememberSaveable { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_searchable") }
    PdfToolScaffold(
        vm, doc, "Runs on this device. Longer documents take several minutes.", "Recognize text", langs.value.isNotEmpty() && name.isNotBlank(),
        {
            vm.remember("ocrLanguages", languageList, langs.value)
            vm.submit(NewJob(name, JobSpec.SearchablePdf(doc.source, langs.value, skip, name)), nav::job)
        },
        listOf(
            ToolTab("Language", Ic.Language) { LanguagePanel(langs.value, { langs.value = it }, vm) },
            ToolTab("Options", Ic.Tune) {
                ToggleRow("Skip pages that already have text", skip, { skip = it })
                Notice("Adds invisible text on top of scanned pages, so you can search and copy it. The look of the pages doesn’t change.")
            },
            saveTab(name, { name = it }),
        ),
    ) { DocPreview(doc, sizes) }
}

/** Text of a PDF or of photos. Started as “OCR Text” it begins with photos and always recognizes scans. */
@Composable
fun TextScreen(vm: ToolViewModel) {
    val nav = LocalNavigator.current
    val photosFirst = vm.tool == Tool.OCR
    val langs = vm.form("ocrLanguages", languageList, listOf("eng"))
    val pictures = vm.form("textPictures", ListSerializer(ImageItem.serializer()), emptyList(), remember = false)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris ->
        if (uris.isNotEmpty()) vm.run({ l: List<ImageItem> -> pictures.value = l }) { uris.map { vm.adoptPicture(it) } }
    }
    val choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    if (pictures.value.isNotEmpty()) {
        var name by rememberSaveable { mutableStateOf("Text from pictures") }
        vm.message?.let { MessageDialog(it) { vm.message = null } }
        androidx.activity.compose.BackHandler { pictures.value = emptyList() }
        AppScaffold(vm.tool.title, { pictures.value = emptyList() }, "${pictures.value.size} ${if (pictures.value.size == 1) "picture" else "pictures"}", bottomBar = {
            ExportBar("Runs on this device", "Recognize text", {
                vm.remember("ocrLanguages", languageList, langs.value)
                vm.submit(NewJob(name, JobSpec.ImagesToText(pictures.value, langs.value, name)), nav::job)
            }, langs.value.isNotEmpty() && name.isNotBlank(), vm.busy)
        }) { p ->
            Workspace(listOf(ToolTab("Language", Ic.Language) { LanguagePanel(langs.value, { langs.value = it }, vm) }, saveTab(name, { name = it }, "txt")), Modifier.padding(p).consumeWindowInsets(p)) {
                PreviewPager(pictures.value.size, { pictures.value[it].run { width / height.toFloat() } }, { pictures.value[it].name }) { EditedImage(pictures.value[it], Modifier.fillMaxSize(), 1080) }
            }
        }
        return
    }
    DocGate(vm, { it.extract }, alternative = {
        if (photosFirst) PrimaryButton("Choose photos", choose, icon = Ic.Picture, busy = vm.busy) else SecondaryButton("Choose photos", choose, icon = Ic.Picture, enabled = !vm.busy)
    }) { doc, sizes ->
        var wanted by rememberSaveable { mutableStateOf(true) }
        val ocr = wanted || photosFirst
        var range by rememberSaveable { mutableStateOf("") }
        var name by rememberSaveable { mutableStateOf("${doc.baseName}_text") }
        val (pages, error) = remember(range, sizes.size) { pagesOf(range, sizes.size) }
        PdfToolScaffold(
            vm, doc, error ?: "Saved as a text file you can copy from", if (photosFirst) "Recognize text" else "Extract text", pages != null && name.isNotBlank() && (!ocr || langs.value.isNotEmpty()),
            {
                vm.remember("ocrLanguages", languageList, langs.value)
                vm.submit(NewJob(name, JobSpec.ExtractText(doc.source, pages, if (ocr) langs.value else emptyList(), name)), nav::job)
            },
            listOfNotNull(
                rangeTab(range, { range = it }, sizes.size, error),
                ToolTab("Scans", Ic.Ocr) {
                    if (!photosFirst) ToggleRow("Recognize text on pages without real text", wanted, { wanted = it }, "Pages that contain text are always read directly, without mistakes.")
                    if (ocr) LanguagePanel(langs.value, { langs.value = it }, vm)
                },
                saveTab(name, { name = it }, "txt") { UnprotectedNotice(doc) },
            ),
        ) { DocPreview(doc, sizes) }
    }
}

// -------------------------------------------------------------------- security

@Composable
fun ProtectScreen(vm: ToolViewModel) = DocGate(vm, { it.modify }) { doc, _ ->
    val nav = LocalNavigator.current
    // Passwords live in memory only and are gone after the app was closed.
    var open by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }
    val perms = vm.form("permissions", PermissionSettings.serializer(), PermissionSettings(), remember = false)
    val s = perms.value
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_protected") }
    val mismatch = again.isNotEmpty() && again != open
    val same = owner.isNotEmpty() && owner == open
    val needOwner = !s.isUnrestricted && owner.isEmpty()
    PdfToolScaffold(
        vm, doc, "Encrypted with AES 256-bit on this device", "Protect", open.isNotEmpty() && open == again && !same && !needOwner && name.isNotBlank(),
        {
            val id = vm.holdSecret(Secrets(open, owner))
            vm.submit(NewJob(name, JobSpec.Protect(doc.source, id, s, name)), nav::job)
        },
        listOf(ToolTab("Protection", Ic.Protect) {
            DocHeader(doc)
            SettingsCard("Password to open") {
                PasswordField(open, { open = it }, "Password", support = "Without it nobody can open the document, and it can’t be recovered.")
                PasswordField(again, { again = it }, "Repeat password", error = if (mismatch) "The passwords don’t match" else null)
            }
            SettingsCard("Restrictions") {
                ToggleRow("Allow printing", s.print, { v -> perms.update { it.copy(print = v) } })
                ToggleRow("Allow copying text and pictures", s.copy, { v -> perms.update { it.copy(copy = v) } })
                ToggleRow("Allow changes", s.modify, { v -> perms.update { it.copy(modify = v) } })
                ToggleRow("Allow comments and forms", s.annotate, { v -> perms.update { it.copy(annotate = v) } })
                PasswordField(
                    owner, { owner = it }, "Owner password" + if (s.isUnrestricted) " (optional)" else "",
                    error = if (same) "Must differ from the password to open" else if (needOwner) "Needed for restrictions" else null, support = "Lifts all restrictions.",
                )
                if (!s.isUnrestricted) Notice("Restrictions are a request that PDF apps follow voluntarily. Only the password to open really protects the content.", warning = true)
            }
            NameField(name, { name = it })
        }), null,
    )
}

@Composable
fun UnlockScreen(vm: ToolViewModel) = DocGate(vm) { doc, sizes ->
    val nav = LocalNavigator.current
    LaunchedEffect(doc) { if (doc.wasEncrypted && !doc.ownerAccess) vm.require { it == com.pdfmaster.core.domain.DocumentPermissions.ALL } }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_unlocked") }
    PdfToolScaffold(
        vm, doc, if (doc.wasEncrypted) "The original stays protected" else "Nothing to remove", "Remove password", doc.wasEncrypted && name.isNotBlank(),
        { vm.submit(NewJob(name, JobSpec.Unlock(doc.source, name)), nav::job) },
        if (!doc.wasEncrypted) listOf(ToolTab("Protection", Ic.Shield) { Notice("This document has no password and no restrictions, so there is nothing to remove.") })
        else listOf(ToolTab("Protection", Ic.Shield) {
            FactRow("Encryption", doc.encryption ?: "Unknown")
            Notice("Saves a copy that opens without a password. Only do this with documents you are allowed to unlock.")
        }, saveTab(name, { name = it })),
    ) { DocPreview(doc, sizes) }
}

// -------------------------------------------------------------------- properties and metadata

/** Read-only details of a document, in groups. */
@Composable
fun PropertiesScreen(vm: ToolViewModel) = DocGate(vm) { doc, sizes ->
    val nav = LocalNavigator.current
    val info by produceState<DocumentInfo?>(null, doc) { value = vm.info(doc) }
    val entry by produceState<DocumentEntity?>(null, doc) { value = vm.documents.get(doc.docId) }
    AppScaffold(vm.tool.title, nav::back, actions = { ActionIcon(Ic.Replace, "Use another document", vm::changeDocument) }) { p ->
        val i = info
        if (i == null) {
            LoadingState("Reading details…", Modifier.padding(p))
            return@AppScaffold
        }
        Box(Modifier.fillMaxSize().padding(p), Alignment.TopCenter) {
            Column(Modifier.testTag("properties").verticalScroll(rememberScrollState()).padding(Space.l).widthIn(max = Space.column), Arrangement.spacedBy(Space.m)) {
                DocHeader(doc)
                SettingsCard("File") {
                    FactRow("Size", Sizes.format(entry?.bytes ?: doc.file.length()))
                    FactRow("PDF version", i.version)
                    entry?.let { e ->
                        FactRow("In this app", if (e.origin == Origin.CREATED) "Created here" + (Tool.of(e.tool)?.let { " with ${it.title}" } ?: "") else "Opened from your device")
                        e.openedAt?.let { FactRow("Last opened", DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))) }
                    }
                }
                SettingsCard("Pages") {
                    FactRow("Number", "${i.pageCount}")
                    val kinds = remember(sizes) { sizes.groupingBy { Region.current.text(it.width, it.height) + if (it.width > it.height) ", landscape" else ", portrait" }.eachCount().entries.sortedByDescending { it.value } }
                    kinds.take(4).forEach { (k, n) -> FactRow(if (kinds.size == 1) "Size" else pages(n), k) }
                    if (kinds.size > 4) FactRow("Other sizes", "${kinds.size - 4}")
                }
                SettingsCard("Description") {
                    val m = i.metadata
                    for ((k, v) in listOf("Title" to m.title, "Author" to m.author, "Subject" to m.subject, "Keywords" to m.keywords, "Created with" to m.creator, "PDF producer" to m.producer, "Created" to i.created.orEmpty(), "Modified" to i.modified.orEmpty())) FactRow(k, v.ifBlank { "–" })
                    SecondaryButton("Edit details", { nav.tool(Tool.METADATA, doc.docId) }, icon = Ic.Edit)
                }
                SettingsCard("Security") {
                    FactRow("Encryption", i.encryption ?: "None")
                    if (i.encrypted) {
                        val all = i.ownerAccess
                        for ((k, v) in listOf("Printing" to i.permissions.print, "Copying" to i.permissions.extract, "Changes" to i.permissions.modify, "Comments" to i.permissions.annotate)) FactRow(k, if (v) "Allowed" else if (all) "Restricted, unlocked by you" else "Not allowed")
                    }
                    FactRow("Digital signature", if (i.signed) "Present, not checked" else "None")
                }
            }
        }
    }
}

@Composable
fun MetadataScreen(vm: ToolViewModel) = DocGate(vm) { doc, _ ->
    val nav = LocalNavigator.current
    val info by produceState<DocumentInfo?>(null, doc) { value = vm.info(doc) }
    val i = info
    if (i == null) {
        AppScaffold(vm.tool.title, nav::back) { p -> LoadingState("Reading details…", Modifier.padding(p)) }
        return@DocGate
    }
    val form = vm.form("metadata_${doc.docId}", MetadataValues.serializer(), i.metadata, remember = false)
    val m = form.value
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_details") }
    PdfToolScaffold(
        vm, doc, if (m == i.metadata) "Nothing changed yet" else if (!doc.permissions.modify) "The author doesn’t allow changes" else "Saved as a new PDF", "Save copy",
        m != i.metadata && doc.permissions.modify && name.isNotBlank(),
        { vm.submit(NewJob(name, JobSpec.Metadata(doc.source, m, name)), nav::job) },
        listOf(ToolTab("Details", Ic.Metadata) {
            DocHeader(doc)
            if (i.signed) Notice("This document is digitally signed. A changed copy loses its valid signature.", warning = true)
            SettingsCard("Edit details") {
                AppTextField(m.title, { v -> form.update { it.copy(title = v) } }, "Title")
                AppTextField(m.author, { v -> form.update { it.copy(author = v) } }, "Author")
                AppTextField(m.subject, { v -> form.update { it.copy(subject = v) } }, "Subject")
                AppTextField(m.keywords, { v -> form.update { it.copy(keywords = v) } }, "Keywords", support = "Separate them with commas")
                AppTextField(m.creator, { v -> form.update { it.copy(creator = v) } }, "Created with")
                AppTextField(m.producer, { v -> form.update { it.copy(producer = v) } }, "PDF producer")
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    SecondaryButton("Clear all", { form.value = MetadataValues() }, icon = Ic.Delete, enabled = m != MetadataValues())
                    SecondaryButton("Reset", { form.value = i.metadata }, icon = Ic.Reset, enabled = m != i.metadata)
                }
            }
            NameField(name, { name = it })
        }), null,
    )
}
