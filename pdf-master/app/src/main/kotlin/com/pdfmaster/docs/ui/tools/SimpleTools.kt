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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.Region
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
import com.pdfmaster.core.domain.Secrets
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.EditedImage
import com.pdfmaster.docs.ui.LanguagesRoute
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.Group
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PasswordField
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.work.NewJob
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlin.math.roundToInt

@Composable
private fun DocPreview(doc: WorkingDoc, sizes: List<SizePt>) =
    PreviewPager(sizes.size, { sizes[it].run { width / height } }, { "Page ${it + 1} of ${sizes.size}" }, rememberPagerState { sizes.size }) { SourcePage(doc.file, it) }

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
fun SplitPanel(s: SplitSettings, onChange: (SplitSettings) -> Unit, error: String?) {
    Group("How to split") {
        ChoiceRow(SplitMode.entries, s.mode, { it.label }, { onChange(s.copy(mode = it)) })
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
}

@Composable
fun SplitScreen(vm: ToolViewModel) = DocGate(vm, { it.extract || it.assemble }) { doc, sizes ->
    val nav = LocalNavigator.current
    val form = vm.form("split", SplitSettings.serializer(), SplitSettings(), remember = false)
    var base by rememberSaveable { mutableStateOf(doc.baseName) }
    val (groups, error) = remember(form.value, sizes.size) { splitGroups(form.value, sizes.size) }
    val names = remember(groups, base) { FileNames.splitNames(FileNames.sanitize(base), groups) }
    PdfToolScaffold(
        vm, doc, if (groups.isNotEmpty()) "Creates ${groups.size} ${if (groups.size == 1) "file" else "files"}" else error, if (groups.size == 1) "Extract" else "Split",
        groups.isNotEmpty() && base.isNotBlank(),
        { vm.submit(NewJob(base, JobSpec.Split(doc.source, groups.mapIndexed { i, g -> NamedPages(names[i], g) }, base)), nav::job) },
        preview = { DocPreview(doc, sizes) },
    ) {
        SplitPanel(form.value, { form.value = it }, error)
        AppTextField(base, { base = it }, "File names start with", error = if (base.isBlank()) "Enter a name" else null)
        if (names.isNotEmpty()) Group("New files") {
            names.take(6).forEachIndexed { i, n ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    Text(n, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                    Text("${groups[i].size} ${if (groups[i].size == 1) "page" else "pages"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (names.size > 6) Text("and ${names.size - 6} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// -------------------------------------------------------------------- compress

private val levels = listOf("Low" to CompressionSettings.LOW, "Medium" to CompressionSettings.MEDIUM, "High" to CompressionSettings.HIGH)

@Composable
fun CompressPanel(s: CompressionSettings, onChange: (CompressionSettings) -> Unit) {
    var custom by rememberSaveable { mutableStateOf(levels.none { it.second == s }) }
    Group("Compression") {
        ChoiceRow(levels.map { it.first } + "Custom", if (custom) "Custom" else levels.firstOrNull { it.second == s }?.first ?: "Custom", { it }, { l ->
            custom = l == "Custom"
            levels.firstOrNull { it.first == l }?.let { onChange(it.second) }
        })
        Text(
            when {
                custom -> "Choose resolution and quality of the pictures yourself."
                s == CompressionSettings.LOW -> "Best quality, good for printing."
                s == CompressionSettings.MEDIUM -> "Good balance for reading and sharing."
                else -> "Smallest file. Pictures become visibly softer."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (custom) {
            SliderRow("Picture resolution", s.dpi.toFloat(), 50f..300f, { onChange(s.copy(dpi = (it / 10).roundToInt() * 10)) }, { "${it.roundToInt()} dpi" })
            SliderRow("Picture quality", s.quality.toFloat(), 20f..95f, { onChange(s.copy(quality = it.roundToInt())) }, { "${it.roundToInt()} %" })
        }
    }
    Notice("Only pictures are compressed. Text, drawings and page sizes stay exactly as they are, so a document without large pictures may hardly get smaller.")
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
    PdfToolScaffold(
        vm, doc, null, "Compress", name.isNotBlank(),
        {
            vm.remember("compress", CompressionSettings.serializer(), form.value)
            vm.submit(NewJob(name, JobSpec.Compress(doc.source, form.value, name)), nav::job)
        },
        preview = { DocPreview(doc, sizes) },
    ) {
        CompressPanel(form.value) { form.value = it }
        Group("Size") {
            Row(Modifier.fillMaxWidth()) {
                SizeFact("Now", Sizes.format(original), Modifier.weight(1f))
                val e = estimate
                SizeFact("Estimated", if (estimating) "Calculating…" else if (e == null) "Unknown" else "≈ ${Sizes.format(e)}", Modifier.weight(1f))
                SizeFact("Saving", if (estimating || e == null) "–" else "≈ ${Sizes.reductionPercent(original, e).coerceAtLeast(0)} %", Modifier.weight(1f))
            }
            if (!estimating && estimate != null && estimate!! > original * 95 / 100) Text("This document is already compact. Further reduction will be limited.", style = MaterialTheme.typography.bodySmall)
        }
        NameField(name, { name = it })
    }
}

@Composable
fun SizeFact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

// -------------------------------------------------------------------- images

@Serializable
data class ToImagesSettings(val format: ImageFormat = ImageFormat.JPG, val dpi: Int = 150, val quality: Int = 90, val zip: Boolean = false)

@Composable
fun ToImagesPanel(s: ToImagesSettings, onChange: (ToImagesSettings) -> Unit) {
    Group("Pictures") {
        ChoiceRow(ImageFormat.entries, s.format, { it.name }, { onChange(s.copy(format = it)) })
        val dpis = listOf(72, 150, 200, 300)
        ChoiceRow(dpis, s.dpi.takeIf { it in dpis }, { "$it dpi" }, { onChange(s.copy(dpi = it)) })
        SliderRow("Resolution", s.dpi.toFloat(), 50f..600f, { onChange(s.copy(dpi = (it / 10).roundToInt() * 10)) }, { "${it.roundToInt()} dpi" })
        if (s.format != ImageFormat.PNG) SliderRow("Quality", s.quality.toFloat(), 30f..100f, { onChange(s.copy(quality = it.roundToInt())) }, { "${it.roundToInt()} %" })
        ToggleRow("Pack into one ZIP file", s.zip, { onChange(s.copy(zip = it)) }, "Otherwise each page is saved as its own picture.")
    }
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
        vm, doc, if (pages != null) "${pages.distinct().size} ${s.format.name} ${if (pages.size == 1) "picture" else "pictures"}" + (if (s.zip) " in a ZIP file" else "") else error,
        "Save pictures", pages != null && name.isNotBlank(),
        {
            vm.remember("toImages", ToImagesSettings.serializer(), s)
            vm.submit(NewJob(name, JobSpec.PdfToImages(doc.source, pages!!.distinct(), s.format, s.dpi, s.quality, s.zip, name)), nav::job)
        },
        preview = { DocPreview(doc, sizes) },
    ) {
        ToImagesPanel(s) { form.value = it }
        if (first != null) Text(
            "A page becomes ${(first.width * s.dpi / 72).roundToInt()} × ${(first.height * s.dpi / 72).roundToInt()} pixels.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Group("Pages") { PageRangeField(range, { range = it }, sizes.size, error) }
        NameField(name, { name = it }, if (s.zip) "zip" else s.format.ext, "Names start with")
        Text("You choose the folder after the pictures are ready.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// -------------------------------------------------------------------- text recognition

@Composable
fun LanguagePanel(selected: List<String>, onChange: (List<String>) -> Unit, vm: ToolViewModel) {
    val nav = LocalNavigator.current
    val installed by produceState(emptyList<String>()) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vm.installedLanguages } }
    Group("Language of the text") {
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
        TonalButton("Manage languages", { nav.open(LanguagesRoute) })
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
        preview = { DocPreview(doc, sizes) },
    ) {
        Notice("Adds invisible text on top of scanned pages, so you can search and copy it. The look of the pages doesn’t change.")
        LanguagePanel(langs.value, { langs.value = it }, vm)
        Group("Options") { ToggleRow("Skip pages that already have text", skip, { skip = it }) }
        NameField(name, { name = it })
    }
}

@Composable
fun TextScreen(vm: ToolViewModel) {
    val nav = LocalNavigator.current
    val langs = vm.form("ocrLanguages", languageList, listOf("eng"))
    val pictures = vm.form("textPictures", ListSerializer(ImageItem.serializer()), emptyList(), remember = false)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris ->
        if (uris.isNotEmpty()) vm.run({ l: List<ImageItem> -> pictures.value = l }) { uris.map { vm.adoptPicture(it) } }
    }
    if (pictures.value.isNotEmpty()) {
        var name by rememberSaveable { mutableStateOf("Text from pictures") }
        vm.message?.let { MessageDialog(it) { vm.message = null } }
        AppScaffold("Extract text", { pictures.value = emptyList() }, "${pictures.value.size} ${if (pictures.value.size == 1) "picture" else "pictures"}", bottomBar = {
            ExportBar("Runs on this device", "Recognize text", {
                vm.remember("ocrLanguages", languageList, langs.value)
                vm.submit(NewJob(name, JobSpec.ImagesToText(pictures.value, langs.value, name)), nav::job)
            }, langs.value.isNotEmpty() && name.isNotBlank(), vm.busy)
        }) { p ->
            SplitLayout(Modifier.padding(p), {
                PreviewPager(pictures.value.size, { pictures.value[it].run { width / height.toFloat() } }, { pictures.value[it].name }) { EditedImage(pictures.value[it], Modifier.fillMaxSize(), 1080) }
            }) {
                LanguagePanel(langs.value, { langs.value = it }, vm)
                NameField(name, { name = it }, "txt")
            }
        }
        return
    }
    DocGate(vm, { it.extract }, alternative = {
        TonalButton("Choose photos", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Icons.Rounded.PhotoLibrary, enabled = !vm.busy)
    }) { doc, sizes ->
        var ocr by rememberSaveable { mutableStateOf(true) }
        var range by rememberSaveable { mutableStateOf("") }
        var name by rememberSaveable { mutableStateOf("${doc.baseName}_text") }
        val (pages, error) = remember(range, sizes.size) { pagesOf(range, sizes.size) }
        PdfToolScaffold(
            vm, doc, error ?: "Saved as a text file you can copy from", "Extract text", pages != null && name.isNotBlank() && (!ocr || langs.value.isNotEmpty()),
            {
                vm.remember("ocrLanguages", languageList, langs.value)
                vm.submit(NewJob(name, JobSpec.ExtractText(doc.source, pages, if (ocr) langs.value else emptyList(), name)), nav::job)
            },
            preview = { DocPreview(doc, sizes) },
        ) {
            Group("Scanned pages") { ToggleRow("Recognize text on pages without real text", ocr, { ocr = it }, "Pages that contain text are always read directly, without mistakes.") }
            if (ocr) LanguagePanel(langs.value, { langs.value = it }, vm)
            Group("Pages") { PageRangeField(range, { range = it }, sizes.size, error) }
            NameField(name, { name = it }, "txt")
        }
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
        }, null,
    ) {
        Group("Password to open") {
            PasswordField(open, { open = it }, "Password", support = "Without it nobody can open the document, and it can’t be recovered.")
            PasswordField(again, { again = it }, "Repeat password", error = if (mismatch) "The passwords don’t match" else null)
        }
        Group("Restrictions") {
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
    }
}

@Composable
fun UnlockScreen(vm: ToolViewModel) = DocGate(vm) { doc, sizes ->
    val nav = LocalNavigator.current
    LaunchedEffect(doc) { if (doc.wasEncrypted && !doc.ownerAccess) vm.require { it == com.pdfmaster.core.domain.DocumentPermissions.ALL } }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_unlocked") }
    PdfToolScaffold(
        vm, doc, if (doc.wasEncrypted) "The original stays protected" else null, "Remove password", doc.wasEncrypted && name.isNotBlank(),
        { vm.submit(NewJob(name, JobSpec.Unlock(doc.source, name)), nav::job) }, { DocPreview(doc, sizes) },
    ) {
        if (doc.wasEncrypted) {
            Group("Protection") { SizeFact("Encryption", doc.encryption ?: "Unknown") }
            Notice("Saves a copy that opens without a password. Only do this with documents you are allowed to unlock.")
            NameField(name, { name = it })
        } else {
            Notice("This document has no password and no restrictions, so there is nothing to remove.")
        }
    }
}

// -------------------------------------------------------------------- metadata

@Composable
fun MetadataScreen(vm: ToolViewModel) = DocGate(vm) { doc, sizes ->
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
        { vm.submit(NewJob(name, JobSpec.Metadata(doc.source, m, name)), nav::job) }, null,
    ) {
        Group("About this document") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                SizeFact("Pages", "${i.pageCount}", Modifier.weight(1f))
                SizeFact("Size", Sizes.format(doc.file.length()), Modifier.weight(1f))
                SizeFact("PDF version", i.version, Modifier.weight(1f))
            }
            sizes.firstOrNull()?.let { SizeFact("First page", Region.current.text(it.width, it.height)) }
            i.created?.let { SizeFact("Created", it) }
            i.modified?.let { SizeFact("Modified", it) }
            SizeFact("Encryption", i.encryption ?: "None")
            if (i.encrypted && !i.ownerAccess) SizeFact("Allowed", listOfNotNull(
                "printing".takeIf { i.permissions.print }, "copying".takeIf { i.permissions.extract }, "changes".takeIf { i.permissions.modify },
                "comments".takeIf { i.permissions.annotate },
            ).joinToString().ifEmpty { "reading only" })
            if (i.signed) Notice("This document is digitally signed. A changed copy loses its valid signature.", warning = true)
        }
        Group("Edit details") {
            AppTextField(m.title, { v -> form.update { it.copy(title = v) } }, "Title")
            AppTextField(m.author, { v -> form.update { it.copy(author = v) } }, "Author")
            AppTextField(m.subject, { v -> form.update { it.copy(subject = v) } }, "Subject")
            AppTextField(m.keywords, { v -> form.update { it.copy(keywords = v) } }, "Keywords")
            AppTextField(m.creator, { v -> form.update { it.copy(creator = v) } }, "Created with")
            AppTextField(m.producer, { v -> form.update { it.copy(producer = v) } }, "PDF producer")
        }
        NameField(name, { name = it })
    }
}
