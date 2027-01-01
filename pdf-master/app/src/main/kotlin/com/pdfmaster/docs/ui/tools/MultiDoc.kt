package com.pdfmaster.docs.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.Region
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
import com.pdfmaster.docs.ui.components.Group
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.work.NewJob
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import javax.inject.Inject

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
            Box(Modifier.size(40.dp, 54.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp)), Alignment.Center) {
                when (val s = item.state) {
                    is ItemState.Ready -> PageImage(s.doc.file, 0, Modifier.fillMaxSize(), description = null)
                    ItemState.Loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    is ItemState.Locked -> Icon(Icons.Rounded.Lock, null)
                    is ItemState.Failed -> Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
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
                if (item.state is ItemState.Locked) TonalButton("Enter password", onUnlock, Modifier.padding(top = Space.xs))
            }
            if (details != null && item.state is ItemState.Ready) ActionIcon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (open) "Hide pages" else "Choose pages", { open = !open })
            ActionIcon(Icons.Rounded.Close, "Remove ${item.name}", { vm.remove(item.key) })
        }
        if (open && details != null) (item.state as? ItemState.Ready)?.let { details(it) }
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
    AppScaffold("Merge PDF", nav::back, if (vm.items.isEmpty()) null else "${vm.items.size} files", bottomBar = {
        if (vm.items.isNotEmpty()) ExportBar(problem ?: if (vm.items.size < 2) "Add at least one more file" else "$pages pages in total", "Merge", {
            val refs = parsed.flatMapIndexed { n, (_, _, p) -> p.first!!.map { PageRef.Source(n, it) } }
            tool.submit(NewJob(name, JobSpec.Assemble(parsed.map { it.second.doc.source }, refs, name)), nav::job)
        }, problem == null && vm.items.size > 1 && name.isNotBlank(), tool.busy)
    }) { p ->
        if (vm.items.isEmpty()) {
            EmptyState(tool.tool.icon, "Join PDFs in any order", "Add two or more documents. You can pick single pages from each of them.", Modifier.padding(p).padding(top = 48.dp)) {
                PrimaryButton("Choose PDFs", add, icon = Icons.Rounded.Add)
            }
            return@AppScaffold
        }
        val list = rememberLazyListState()
        val reorder = rememberReorderableLazyListState(list) { from, to -> vm.move(from.index, to.index) }
        Box(Modifier.fillMaxSize().padding(p), Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = Space.column), list, PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                items(vm.items, key = { it.key }) { item ->
                    ReorderableItem(reorder, item.key) {
                        DocItemRow(item, vm, {
                            Box(Modifier.draggableHandle().size(Space.touch).semantics { contentDescription = "Drag to reorder ${item.name}" }, Alignment.Center) { Icon(Icons.Rounded.DragHandle, null) }
                        }, { unlocking = item }) { s -> PageChooser(item, s, vm) }
                    }
                }
                item(key = "add") { TonalButton("Add more files", add, Modifier.fillMaxWidth(), Icons.Rounded.Add) }
                item(key = "name") { NameField(name, { name = it }) }
                if (pages > 0) {
                    item(key = "preview") { SectionHeader("Result") }
                    item(key = "strip") {
                        val all = parsed.flatMap { (_, s, pp) -> pp.first.orEmpty().map { s to it } }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            itemsIndexed(all) { n, (s, page) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.height(112.dp), Alignment.Center) {
                                        PageImage(s.doc.file, page, Modifier.height(108.dp).aspectRatio(s.sizes[page].run { width / height }.coerceIn(.2f, 4f)).border(1.dp, MaterialTheme.colorScheme.outlineVariant))
                                    }
                                    Text("${n + 1}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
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
    NUMBERS("Page numbers", "numbered"), PICTURES("Pictures to PDF", "")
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
            BatchOp.PICTURES -> error("handled above")
        })
    }
    val count = if (op == BatchOp.PICTURES) pictures.value.size else vm.items.size
    AppScaffold("Batch processing", nav::back, bottomBar = {
        ExportBar(problem ?: "$count ${if (count == 1) "job" else "jobs"}, one after another", "Start", { tool.submit(jobs(), nav::job) }, problem == null, tool.busy)
    }) { p ->
        SplitLayout(Modifier.padding(p), null) {
            Group("What should be done?") { ChoiceRow(BatchOp.entries, op, { it.label }, { op = it }) }
            when (op) {
                BatchOp.COMPRESS -> CompressPanel(compress.value) { compress.value = it }
                BatchOp.IMAGES -> ToImagesPanel(images.value) { images.value = it }
                BatchOp.EXTRACT -> SplitPanel(split.value, { split.value = it }, splits.firstOrNull { it.second.second != null }?.second?.second)
                BatchOp.WATERMARK -> WatermarkPanel(mark.value, { mark.value = it }, tool)
                BatchOp.NUMBERS -> NumbersPanel(numbers.value) { numbers.value = it }
                BatchOp.PICTURES -> Notice("Each picture becomes its own ${Region.current.paper.label} document. Use “Images to PDF” to put several pictures into one file.")
            }
            SectionHeader("Files", action = { TonalButton("Add", if (op == BatchOp.PICTURES) ::pickPictures else add, icon = Icons.Rounded.Add) })
            if (op == BatchOp.PICTURES) {
                for (i in pictures.value) Panel {
                    Row(Modifier.padding(start = Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Text(i.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        ActionIcon(Icons.Rounded.Close, "Remove ${i.name}", { pictures.update { l -> l.filter { it.id != i.id } } })
                    }
                }
            } else if (vm.items.isEmpty()) {
                EmptyState(Icons.Rounded.PictureAsPdf, "No files yet", "Add the PDFs you want to process together.")
            } else for (item in vm.items) DocItemRow(item, vm, null, { unlocking = item })
        }
    }
}
