package com.pdfmaster.docs.ui.tools

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdfmaster.docs.ui.components.formWidth
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.CompressionSettings
import com.pdfmaster.core.domain.DocumentPermissions
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.ImagePdfSettings
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.NamedPages
import com.pdfmaster.core.domain.PageNumberSettings
import com.pdfmaster.core.domain.PageRanges
import com.pdfmaster.core.domain.PageRef
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.core.domain.WatermarkSettings
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PdfPageThumbnail
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.components.Workspace
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.work.NewJob
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

sealed interface ItemState {
    data object Loading : ItemState
    data class Locked(val wrong: Boolean, val owner: Boolean = false) : ItemState
    data class Failed(val message: UserMessage) : ItemState
    data class Ready(val doc: WorkingDoc, val sizes: List<SizePt>) : ItemState
}

data class DocItem(val key: Long, val docId: String?, val name: String, val state: ItemState, val range: String = "")

/** List of documents for merging and batch work. Files with problems stay visible instead of being skipped. */
@HiltViewModel
class DocListViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val documents: DocumentRepository,
    private val sessions: PdfSessions,
) : ViewModel() {
    var items by mutableStateOf<List<DocItem>>(emptyList())
        private set
    private var next = 0L
    var need: (DocumentPermissions) -> Boolean = { true }

    init {
        val ids = saved.get<ArrayList<String>>("ids") ?: saved.get<String>("doc")?.let { arrayListOf(it) }
        val ranges = saved.get<ArrayList<String>>("ranges")
        ids?.forEachIndexed { i, id -> addKnown(id, ranges?.getOrNull(i).orEmpty()) }
    }

    private fun store() {
        val l = items.filter { it.docId != null }
        saved["ids"] = ArrayList(l.map { it.docId!! })
        saved["ranges"] = ArrayList(l.map { it.range })
    }

    private fun update(key: Long, f: (DocItem) -> DocItem) {
        items = items.map { if (it.key == key) f(it) else it }
        store()
    }

    fun add(uris: List<Uri>) {
        val added = uris.map { next++ to it }
        items = items + added.map { (k, _) -> DocItem(k, null, "Opening…", ItemState.Loading) }
        viewModelScope.launch {
            for ((k, u) in added) try {
                val d = documents.importPdf(u)
                update(k) { it.copy(docId = d.id, name = d.name) }
                load(k, d.id, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                update(k) { it.copy(name = u.lastPathSegment?.substringAfterLast('/') ?: "File", state = ItemState.Failed(Errors.describe(e))) }
            }
        }
    }

    /** Adds a document that the app already has. */
    fun add(id: String) = addKnown(id, "").also { store() }

    private fun addKnown(id: String, range: String) {
        val k = next++
        items = items + DocItem(k, id, "Opening…", ItemState.Loading, range)
        viewModelScope.launch {
            documents.get(id)?.let { d -> update(k) { it.copy(name = d.name) } }
            load(k, id, null)
        }
    }

    fun unlock(item: DocItem, password: String) {
        val id = item.docId ?: return
        update(item.key) { it.copy(state = ItemState.Loading) }
        viewModelScope.launch { load(item.key, id, password) }
    }

    private suspend fun load(key: Long, id: String, pw: String?) {
        val state = try {
            val d = documents.prepare(id, pw)
            if (need(d.permissions)) ItemState.Ready(d, sessions.sizes(d.file)) else ItemState.Locked(pw != null, owner = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when ((e as? PdfMasterException)?.code) {
                ErrorCode.PASSWORD_REQUIRED -> ItemState.Locked(false)
                ErrorCode.WRONG_PASSWORD -> ItemState.Locked(pw != null)
                else -> ItemState.Failed(Errors.describe(e))
            }
        }
        update(key) { it.copy(state = state) }
    }

    fun remove(key: Long) {
        items = items.filter { it.key != key }
        store()
    }

    fun move(from: Int, to: Int) {
        if (from !in items.indices || to !in items.indices) return
        items = items.toMutableList().apply { add(to, removeAt(from)) }
        store()
    }

    fun range(key: Long, text: String) = update(key) { it.copy(range = text) }
}

private fun status(items: List<DocItem>): String? {
    val locked = items.count { it.state is ItemState.Locked }
    val failed = items.count { it.state is ItemState.Failed }
    return when {
        items.any { it.state is ItemState.Loading } -> "Opening files…"
        locked > 0 -> "$locked ${if (locked == 1) "file needs" else "files need"} a password"
        failed > 0 -> "Remove the ${if (failed == 1) "file" else "files"} that can’t be opened"
        else -> null
    }
}

@Composable
private fun UnlockDialog(item: DocItem?, vm: DocListViewModel, onDone: () -> Unit) {
    val s = item?.state as? ItemState.Locked ?: return
    PasswordDialog(
        if (s.owner) "Owner password required" else "Enter password",
        if (s.owner) "The author of “${item.name}” restricted this. Enter the owner password." else "“${item.name}” is protected. The password isn’t stored.",
        if (s.wrong) "Wrong password. Try again." else null, { onDone(); vm.unlock(item, it) }, onDone,
    )
}

@Composable
private fun DocItemRow(item: DocItem, vm: DocListViewModel, handle: (@Composable () -> Unit)?, onUnlock: () -> Unit, modifier: Modifier = Modifier, details: (@Composable (ItemState.Ready) -> Unit)? = null) {
    var open by rememberSaveable(item.key) { mutableStateOf(false) }
    Panel(modifier) {
        Row(Modifier.padding(start = if (handle == null) Space.m else 0.dp, top = Space.s, bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
            handle?.invoke()
            Box(Modifier.size(56.dp, 76.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)), Alignment.Center) {
                when (val s = item.state) {
                    is ItemState.Ready -> PageImage(s.doc.file, 0, Modifier.fillMaxSize(), description = null)
                    ItemState.Loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    is ItemState.Locked -> Icon(Ic.Protected, null)
                    is ItemState.Failed -> Icon(Ic.Warning, null, tint = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val (text, error) = when (val s = item.state) {
                    is ItemState.Ready -> "${s.doc.pageCount} ${if (s.doc.pageCount == 1) "page" else "pages"} · ${Sizes.format(s.doc.file.length())}" to false
                    ItemState.Loading -> "Opening…" to false
                    is ItemState.Locked -> "Password required" to true
                    is ItemState.Failed -> "${s.message.title}. ${s.message.body}" to true
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.state is ItemState.Locked) SecondaryButton("Enter password", onUnlock, Modifier.padding(top = Space.xs))
            }
            if (details != null && item.state is ItemState.Ready) ActionIcon(if (open) Ic.ChevronUp else Ic.ChevronDown, if (open) "Hide pages" else "Choose pages", { open = !open })
            ActionIcon(Ic.Close, "Remove ${item.name}", { vm.remove(item.key) })
        }
        if (open && details != null) (item.state as? ItemState.Ready)?.let { details(it) }
    }
}

/** Documents of the app that aren’t in the list yet; one tap adds each of them. */
@Composable
private fun RecentDocs(tool: ToolViewModel, vm: DocListViewModel) {
    val recent by tool.recent.collectAsStateWithLifecycle()
    val left = recent.filter { d -> vm.items.none { it.docId == d.id } }.take(6)
    if (left.isNotEmpty()) Column(Modifier.formWidth(), Arrangement.spacedBy(Space.s)) {
        SectionHeader("Add from recent documents")
        for (d in left) DocumentRow(d, tool.documents, { vm.add(d.id) }) { Icon(Ic.Add, null, Modifier.padding(end = Space.m), tint = MaterialTheme.colorScheme.primary) }
    }
}

// -------------------------------------------------------------------- merge

@Composable
fun MergeScreen(tool: ToolViewModel, vm: DocListViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val add = rememberPdfsPicker(vm::add)
    remember { vm.need = { it.extract || it.assemble }; 0 }
    var unlocking by remember { mutableStateOf<DocItem?>(null) }
    var name by rememberSaveable { mutableStateOf("Merged") }
    UnlockDialog(unlocking, vm) { unlocking = null }
    tool.message?.let { MessageDialog(it) { tool.message = null } }
    val ready = vm.items.mapNotNull { i -> (i.state as? ItemState.Ready)?.let { i to it } }
    val parsed = ready.map { (i, s) -> Triple(i, s, pagesOf(i.range, s.sizes.size)) }
    val problem = status(vm.items) ?: parsed.firstOrNull { it.third.second != null }?.let { "${it.first.name}: ${it.third.second}" }
    val pages = parsed.sumOf { it.third.first?.size ?: 0 }
    val result = parsed.flatMap { (_, s, pp) -> pp.first.orEmpty().map { s to it } }
    var viewing by rememberSaveable { mutableIntStateOf(-1) }
    if (viewing in result.indices) PagesDialog("Result", result.size, viewing, { result[it].let { (s, page) -> s.sizes[page].run { width / height } } }, { viewing = -1 }) { i -> result.getOrNull(i)?.let { (s, page) -> SourcePage(s.doc.file, page) } }
    AppScaffold(tool.tool.title, nav::back, if (vm.items.isEmpty()) null else "${vm.items.size} ${if (vm.items.size == 1) "file" else "files"}", bottomBar = {
        if (vm.items.isNotEmpty()) ExportBar(problem ?: if (vm.items.size < 2) "Add at least one more file" else "$pages pages in total", "Merge", {
            val refs = parsed.flatMapIndexed { n, (_, _, p) -> p.first!!.map { PageRef.Source(n, it) } }
            tool.submit(NewJob(name, JobSpec.Assemble(parsed.map { it.second.doc.source }, refs, name)), nav::job)
        }, problem == null && vm.items.size > 1 && name.isNotBlank(), tool.busy)
    }) { p ->
        if (vm.items.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState()).padding(Space.l).navigationBarsPadding()) {
                ToolIntro(tool.tool) { PrimaryButton("Choose PDFs", add, icon = Ic.Add) }
                Text("Add two or more documents. Put them in any order, and pick single pages from each of them if you like.", Modifier.fillMaxWidth().padding(Space.l), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                RecentDocs(tool, vm)
            }
            return@AppScaffold
        }
        val list = rememberLazyListState()
        val reorder = rememberReorderableLazyListState(list) { from, to -> vm.move(from.index, to.index) }

        @Composable
        fun tile(n: Int, modifier: Modifier) {
            val (s, page) = result[n]
            PdfPageThumbnail(s.doc.file, page, s.sizes[page], true, MaterialTheme.extra.manage.ink, "${n + 1}", modifier.clickable(onClickLabel = "Enlarge") { viewing = n })
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(p)) {
            val wide = maxWidth >= 700.dp
            Row {
                LazyColumn(Modifier.weight(1f), list, PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    itemsIndexed(vm.items, key = { _, i -> i.key }) { n, item ->
                        ReorderableItem(reorder, item.key) {
                            DocItemRow(item, vm, {
                                Box(Modifier.draggableHandle().size(Space.touch).semantics {
                                    contentDescription = "Drag to reorder ${item.name}"
                                    customActions = listOfNotNull(
                                        if (n > 0) CustomAccessibilityAction("Move up") { vm.move(n, n - 1); true } else null,
                                        if (n < vm.items.lastIndex) CustomAccessibilityAction("Move down") { vm.move(n, n + 1); true } else null,
                                    )
                                }, Alignment.Center) { Icon(Ic.Drag, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }, { unlocking = item }) { s -> PageChooser(item, s, vm) }
                        }
                    }
                    item(key = "add") { SecondaryButton("Add more files", add, Modifier.fillMaxWidth(), Ic.Add) }
                    item(key = "recent") { RecentDocs(tool, vm) }
                    item(key = "name") { NameField(name, { name = it }) }
                    if (!wide && result.isNotEmpty()) {
                        item(key = "preview") { SectionHeader("Result", icon = Ic.Merge) { Text("Tap to enlarge", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        item(key = "strip") { LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) { items(result.size) { n -> tile(n, Modifier.width(124.dp)) } } }
                    }
                }
                if (wide) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LazyVerticalGrid(
                        GridCells.Adaptive(132.dp), Modifier.weight(1.1f).fillMaxHeight().background(MaterialTheme.extra.canvas), contentPadding = PaddingValues(Space.l),
                        horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
                    ) { items(result.size) { n -> tile(n, Modifier) } }
                }
            }
        }
    }
}

/** Large pages over the whole screen. */
@Composable
fun PagesDialog(title: String, count: Int, start: Int, ratio: (Int) -> Float, onClose: () -> Unit, page: @Composable (Int) -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        AppScaffold(title, onClose) { p ->
            Box(Modifier.fillMaxSize().padding(p).background(MaterialTheme.extra.canvas)) { PreviewPager(count, ratio, { "Page ${it + 1} of $count" }, rememberPagerState(start) { count }, page) }
        }
    }

@Composable
private fun PageChooser(item: DocItem, s: ItemState.Ready, vm: DocListViewModel) {
    val count = s.sizes.size
    val (pages, error) = remember(item.range, count) { pagesOf(item.range, count) }
    Column(Modifier.padding(start = Space.m, end = Space.m, bottom = Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        PageRangeField(item.range, { vm.range(item.key, it) }, count, error)
        val set = pages.orEmpty().toSet()
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            items(count) { i ->
                val on = i in set
                Column(
                    Modifier.width(64.dp).toggleable(on) { add ->
                        val next = if (add) (set + i).sorted() else (pages.orEmpty() - i)
                        // An empty field means all pages, so the last page cannot be deselected.
                        if (next.isNotEmpty()) vm.range(item.key, if (next == List(count) { it }) "" else PageRanges.describe(next))
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PageImage(
                        s.doc.file, i,
                        Modifier.fillMaxWidth().aspectRatio(s.sizes[i].run { width / height }.coerceIn(.4f, 2f)).alpha(if (on) 1f else .35f)
                            .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    )
                    Text("${i + 1}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

// -------------------------------------------------------------------- batch

enum class BatchOp(val label: String, val suffix: String) {
    COMPRESS("Compress", "compressed"), IMAGES("To pictures", ""), EXTRACT("Extract pages", "pages"), WATERMARK("Watermark", "watermark"),
    NUMBERS("Page numbers", "numbered"), GRAYSCALE("Grayscale", "gray"), PICTURES("Pictures to PDF", "")
}

@Composable
fun BatchScreen(tool: ToolViewModel, vm: DocListViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    var op by rememberSaveable { mutableStateOf(BatchOp.COMPRESS) }
    remember(op) {
        vm.need = { p -> if (op == BatchOp.IMAGES || op == BatchOp.EXTRACT) p.extract else p.modify }
        0
    }
    var unlocking by remember { mutableStateOf<DocItem?>(null) }
    val add = rememberPdfsPicker(vm::add)
    val compress = tool.form("batch_compress", CompressionSettings.serializer(), CompressionSettings.MEDIUM)
    val images = tool.form("batch_images", ToImagesSettings.serializer(), ToImagesSettings())
    val split = tool.form("batch_split", SplitSettings.serializer(), SplitSettings(SplitMode.SELECT, "1"), remember = false)
    val mark = tool.form("batch_mark", WatermarkSettings.serializer(), WatermarkSettings(), remember = false)
    val numbers = tool.form("batch_numbers", PageNumberSettings.serializer(), PageNumberSettings(), remember = false)
    val pictures = tool.form("batch_pictures", ListSerializer(ImageItem.serializer()), emptyList(), remember = false)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(100)) { uris ->
        if (uris.isNotEmpty()) tool.run({ l: List<ImageItem> -> pictures.value = pictures.value + l }) { uris.map { tool.adoptPicture(it) } }
    }
    fun pickPictures() = pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    UnlockDialog(unlocking, vm) { unlocking = null }
    tool.message?.let { MessageDialog(it) { tool.message = null } }

    val ready = vm.items.mapNotNull { (it.state as? ItemState.Ready) }
    val restricted = if (op == BatchOp.PICTURES) emptyList() else ready.filter { !vm.need(it.doc.permissions) }
    val splits = if (op == BatchOp.EXTRACT) ready.map { it to splitGroups(split.value, it.sizes.size) } else emptyList()
    val problem = when {
        op == BatchOp.PICTURES -> if (pictures.value.isEmpty()) "Add pictures" else null
        vm.items.isEmpty() -> "Add files"
        else -> status(vm.items)
            ?: restricted.firstOrNull()?.let { "“${it.doc.name}” doesn’t allow this" }
            ?: splits.firstOrNull { it.second.second != null }?.let { "${it.first.doc.name}: ${it.second.second}" }
            ?: if (op == BatchOp.WATERMARK && mark.value.imagePath == null && mark.value.text.isBlank()) "Enter a watermark text" else null
    }

    fun jobs(): List<NewJob> = if (op == BatchOp.PICTURES) pictures.value.map {
        val n = FileNames.baseName(it.name)
        NewJob(it.name, JobSpec.ImagesToPdf(listOf(it), ImagePdfSettings(paper = Region.current.paper, autoOrientation = true), n))
    } else ready.mapIndexed { i, s ->
        val d = s.doc
        val n = d.baseName + if (op.suffix.isEmpty()) "" else "_${op.suffix}"
        NewJob(d.name, when (op) {
            BatchOp.COMPRESS -> JobSpec.Compress(d.source, compress.value, n)
            BatchOp.IMAGES -> images.value.let { JobSpec.PdfToImages(d.source, null, it.format, it.dpi, it.quality, it.zip, n) }
            BatchOp.EXTRACT -> splits[i].second.first.let { g -> FileNames.splitNames(FileNames.sanitize(d.baseName), g).zip(g) { a, b -> NamedPages(a, b) } }.let { JobSpec.Split(d.source, it, n) }
            BatchOp.WATERMARK -> JobSpec.Stamp(d.source, null, watermark = mark.value, outputName = n)
            BatchOp.NUMBERS -> JobSpec.Stamp(d.source, null, numbers = numbers.value, outputName = n)
            BatchOp.GRAYSCALE -> JobSpec.Grayscale(d.source, n)
            BatchOp.PICTURES -> error("handled above")
        })
    }
    val count = if (op == BatchOp.PICTURES) pictures.value.size else vm.items.size
    AppScaffold(tool.tool.title, nav::back, bottomBar = {
        ExportBar(problem ?: "$count ${if (count == 1) "job" else "jobs"}, one after another", "Start", { tool.submit(jobs(), nav::job) }, problem == null, tool.busy)
    }) { p ->
        Workspace(listOf(ToolTab("", Ic.Batch) {
            SettingsCard("What should be done?") { ChoiceRow(BatchOp.entries, op, { it.label }, { op = it }) }
            when (op) {
                BatchOp.COMPRESS -> SettingsCard("Compression") { CompressFields(compress.value) { compress.value = it } }
                BatchOp.IMAGES -> SettingsCard("Pictures") { ToImagesFields(images.value) { images.value = it } }
                BatchOp.EXTRACT -> SettingsCard("How to split") { SplitFields(split.value, { split.value = it }, splits.firstOrNull { it.second.second != null }?.second?.second) }
                BatchOp.WATERMARK -> for (t in watermarkParts(mark.value, { mark.value = it }, tool)) SettingsCard(t.title) { t.content(this) }
                BatchOp.NUMBERS -> for (t in numbersParts(numbers.value) { numbers.value = it }) SettingsCard(t.title) { t.content(this) }
                BatchOp.GRAYSCALE -> Notice("All colors become shades of gray. Text stays text.")
                BatchOp.PICTURES -> Notice("Each picture becomes its own ${Region.current.paper.label} document. Use “Image to PDF” to put several pictures into one file.")
            }
            SectionHeader("Files", action = { SecondaryButton("Add", if (op == BatchOp.PICTURES) ::pickPictures else add, icon = Ic.Add) })
            if (op == BatchOp.PICTURES) {
                for (i in pictures.value) Panel {
                    Row(Modifier.padding(start = Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Text(i.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        ActionIcon(Ic.Close, "Remove ${i.name}", { pictures.update { l -> l.filter { it.id != i.id } } })
                    }
                }
            } else if (vm.items.isEmpty()) {
                EmptyState(Ic.Document, "No files yet", "Add the PDFs you want to process together.")
            } else for (item in vm.items) DocItemRow(item, vm, null, { unlocking = item })
        }), Modifier.padding(p).consumeWindowInsets(p), null)
    }
}
