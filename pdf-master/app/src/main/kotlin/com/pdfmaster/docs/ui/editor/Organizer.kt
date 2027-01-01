package com.pdfmaster.docs.ui.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.LowPriority
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.History
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.OrganizeState
import com.pdfmaster.core.domain.PageList
import com.pdfmaster.core.domain.PageRanges
import com.pdfmaster.core.domain.PageRef
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.ProjectKind
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.LabeledAction
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocGate
import com.pdfmaster.docs.ui.tools.PageRangeField
import com.pdfmaster.docs.ui.tools.pagesOf
import com.pdfmaster.docs.ui.tools.rememberPdfPicker
import com.pdfmaster.docs.work.JobQueue
import com.pdfmaster.docs.work.NewJob
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import java.io.File
import javax.inject.Inject

/** Saves after a short pause in editing, and immediately when the editor closes. */
class AutoSaver(private val scope: CoroutineScope, private val onError: (Throwable) -> Unit, private val save: suspend () -> Unit) {
    private var pending: Job? = null
    private var dirty = false

    fun changed() {
        dirty = true
        pending?.cancel()
        pending = scope.launch {
            delay(700)
            write()
        }
    }

    private suspend fun write() {
        dirty = false
        try {
            save()
        } catch (e: CancellationException) {
            dirty = true
            throw e
        } catch (e: Exception) {
            dirty = true
            onError(e)
        }
    }

    fun flush(appScope: CoroutineScope) {
        if (!dirty) return
        pending?.cancel()
        appScope.launch { write() }
    }

    fun drop() {
        pending?.cancel()
        dirty = false
    }
}

/** A second document on its way into an editor. */
sealed interface Adding {
    data object Loading : Adding
    data class Password(val docId: String, val name: String, val error: String?) : Adding
    data class Pages(val doc: WorkingDoc, val sizes: List<SizePt>) : Adding
}

@HiltViewModel
class OrganizerViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val projects: ProjectStore,
    private val documents: DocumentRepository,
    private val sessions: PdfSessions,
    private val queue: JobQueue,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val projectId: String = saved["project"] ?: saved["created"] ?: projects.newId().also { saved["created"] = it }
    var sources by mutableStateOf<List<SourceFile>>(emptyList())
        private set
    /** Files used for display. They stay the same when the project adopts its sources, so nothing flickers. */
    private val shown = ArrayList<File>()
    private var sizes by mutableStateOf<List<List<SizePt>>>(emptyList())
    var history by mutableStateOf(History(PageList.of(emptyList())))
        private set
    /** List shown while a page is being dragged, before the move is final. */
    var dragged by mutableStateOf<PageList?>(null)
        private set
    var selection by mutableStateOf<Set<Long>>(emptySet())
    var outputName by mutableStateOf("")
        private set
    var ready by mutableStateOf(false)
        private set
    var failure by mutableStateOf<UserMessage?>(null)
        private set
    var message by mutableStateOf<UserMessage?>(null)
    var adding by mutableStateOf<Adding?>(null)
    var busy by mutableStateOf(false)
        private set
    val pages: PageList get() = dragged ?: history.present
    private var insertAt = 0
    private var replaceId: Long? = null
    private val saver = AutoSaver(viewModelScope, { message = Errors.describe(it) }) { persist() }

    init {
        if (saved.get<String>("project") != null || saved.get<Boolean>("stored") == true) viewModelScope.launch {
            try {
                val s = projects.load(projectId, OrganizeState.serializer())
                sizes = s.sources.map { sessions.sizes(File(it.path)) }
                shown += s.sources.map { File(it.path) }
                sources = s.sources
                outputName = s.outputName
                history = History(s.list)
                ready = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                failure = Errors.describe(e)
            }
        }
    }

    fun start(doc: WorkingDoc, pageSizes: List<SizePt>) {
        if (ready || sources.isNotEmpty() || saved.get<Boolean>("stored") == true) return
        shown += doc.file
        sources = listOf(doc.source)
        sizes = listOf(pageSizes)
        outputName = "${doc.baseName}_edited"
        history = History(PageList.ofSource(0, pageSizes.size))
        ready = true
    }

    fun fileOf(r: PageRef.Source): File = shown[r.source]

    fun sizeOf(r: PageRef): SizePt = when (r) {
        is PageRef.Blank -> r.size
        is PageRef.Source -> sizes.getOrNull(r.source)?.getOrNull(r.page) ?: SizePt(595f, 842f)
    }.rotated(r.rotation)

    private suspend fun persist() {
        // The project keeps its own copies, so moving or deleting the original cannot break it.
        val dir = "/$projectId/"
        sources = sources.map { s -> if (dir in s.path) s else projects.adopt(projectId, File(s.path), s.name) }
        projects.save(projectId, ProjectKind.ORGANIZE, sources.first().name, history.present.size, OrganizeState.serializer(), OrganizeState(sources, history.present, outputName))
        saved["stored"] = true
    }

    private fun change(next: PageList) {
        history = history.push(next)
        selection = selection.intersect(next.pages.mapTo(HashSet()) { it.id })
        saver.changed()
    }

    fun undo() { history = history.undo(); clean() }
    fun redo() { history = history.redo(); clean() }
    private fun clean() {
        selection = selection.intersect(history.present.pages.mapTo(HashSet()) { it.id })
        saver.changed()
    }

    fun rename(n: String) { outputName = n; saver.changed() }
    fun toggle(id: Long) { selection = if (id in selection) selection - id else selection + id }
    fun selectAll() { selection = pages.pages.map { it.id }.toSet() }
    fun selectRange(text: String) {
        (PageRanges.parse(text, pages.size) as? PageRanges.Result.Ok)?.let { r -> selection = r.pages.map { pages.pages[it].id }.toSet() }
    }

    fun rotate(degrees: Int) = change(history.present.rotate(selection, degrees))
    fun duplicate() = change(history.present.duplicate(selection))
    fun reverse() = change(history.present.reverse())
    fun moveTo(position: Int) = change(history.present.moveAll(selection, position))
    fun delete() {
        if (selection.size >= history.present.size) {
            message = UserMessage("A PDF needs at least one page", "Deselect at least one page before deleting.")
        } else change(history.present.delete(selection))
    }

    fun drag(from: Int, to: Int) { dragged = pages.move(from, to) }
    fun dropped() {
        dragged?.let { change(it) }
        dragged = null
    }

    /** Position behind the last selected page, or the end. */
    private fun insertPosition(): Int = history.present.pages.indexOfLast { it.id in selection }.let { if (it < 0) history.present.size else it + 1 }

    fun insertBlank() {
        val at = insertPosition()
        val near = history.present.pages.getOrNull((at - 1).coerceAtLeast(0))?.ref?.let(::sizeOf) ?: SizePt(595.276f, 841.89f)
        change(history.present.insert(at, listOf(PageRef.Blank(near))))
    }

    fun beginInsert(replace: Boolean) {
        insertAt = insertPosition()
        replaceId = if (replace) selection.singleOrNull() else null
    }

    fun import(uri: Uri) {
        adding = Adding.Loading
        viewModelScope.launch {
            try {
                prepare(documents.importPdf(uri).id, null)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                adding = null
                message = Errors.describe(e)
            }
        }
    }

    fun password(docId: String, pw: String) {
        adding = Adding.Loading
        viewModelScope.launch { prepare(docId, pw) }
    }

    private suspend fun prepare(docId: String, pw: String?) {
        try {
            val d = documents.prepare(docId, pw)
            if (!d.permissions.extract && !d.permissions.assemble) {
                adding = Adding.Password(docId, d.name, "The author restricted copying pages. Enter the owner password.")
                return
            }
            adding = Adding.Pages(d, sessions.sizes(d.file))
        } catch (e: CancellationException) {
            throw e
        } catch (e: PdfMasterException) {
            when (e.code) {
                ErrorCode.PASSWORD_REQUIRED -> adding = Adding.Password(docId, documents.get(docId)?.name.orEmpty(), null)
                ErrorCode.WRONG_PASSWORD -> adding = Adding.Password(docId, documents.get(docId)?.name.orEmpty(), "Wrong password. Try again.")
                else -> {
                    adding = null
                    message = Errors.describe(e)
                }
            }
        }
    }

    fun insert(a: Adding.Pages, chosen: List<Int>) {
        shown += a.doc.file
        sources = sources + a.doc.source
        sizes = sizes + listOf(a.sizes)
        val refs = chosen.map { PageRef.Source(sources.lastIndex, it) }
        val r = replaceId
        change(if (r != null) history.present.replace(r, refs) else history.present.insert(insertAt, refs))
        adding = null
        replaceId = null
    }

    fun export(selectedOnly: Boolean, started: (String) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                saver.drop()
                persist()
                val refs = history.present.refs(if (selectedOnly) selection else null)
                // Only documents that are really used go into the job.
                val used = refs.filterIsInstance<PageRef.Source>().map { it.source }.distinct()
                val mapped = refs.map { if (it is PageRef.Source) it.copy(source = used.indexOf(it.source)) else it }
                val name = if (selectedOnly) FileNames.baseName(sources.first().name) + "_selected" else outputName
                started(queue.submit("ORGANIZE", listOf(NewJob(name, JobSpec.Assemble(used.map { sources[it] }, mapped, name))), projectId))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = Errors.describe(e)
            } finally {
                busy = false
            }
        }
    }

    fun discard() {
        saver.drop()
        appScope.launch { projects.delete(projectId) }
    }

    override fun onCleared() = saver.flush(appScope)
}

@Composable
fun OrganizerScreen(tool: ToolViewModel, fromProject: Boolean, vm: OrganizerViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    vm.failure?.let { f ->
        AppScaffold("Organize pages", nav::back) { p ->
            ErrorState(UserMessage("This project can’t be opened", f.body), Modifier.padding(p)) {
                PrimaryButton("Delete project", { vm.discard(); nav.back() })
            }
        }
        return
    }
    if (fromProject || vm.ready) {
        if (vm.ready) Organizer(vm) else AppScaffold("Organize pages", nav::back) { p -> LoadingState("Opening project…", Modifier.padding(p)) }
    } else {
        DocGate(tool, { it.assemble || it.modify }) { doc, sizes ->
            LaunchedEffect(doc) { vm.start(doc, sizes) }
            LoadingState()
        }
    }
}

@Composable
private fun Organizer(vm: OrganizerViewModel) {
    val nav = LocalNavigator.current
    var dialog by rememberSaveable { mutableStateOf("") }
    val pick = rememberPdfPicker(vm::import)
    val list = vm.pages
    val selected = vm.selection
    BackHandler(selected.isNotEmpty()) { vm.selection = emptySet() }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    AddingDialogs(vm)
    when (dialog) {
        "range" -> TextDialog("Select pages", "Pages", "", "Select", { vm.selectRange(it); dialog = "" }, { dialog = "" }, support = "For example 1-3, 7, 10-", validate = { t ->
            (PageRanges.parse(t, list.size) as? PageRanges.Result.Error)?.message
        })
        "move" -> TextDialog(
            "Move ${selected.size} ${if (selected.size == 1) "page" else "pages"}", "New position of the first page", "", "Move",
            { t -> vm.moveTo(t.toInt() - 1); dialog = "" }, { dialog = "" }, number = true,
            validate = { t -> if (t.toIntOrNull()?.takeIf { it in 1..list.size } == null) "Enter a number from 1 to ${list.size}" else null },
        )
        "name" -> TextDialog("Create PDF", "File name", vm.outputName, "Create", { vm.rename(it); dialog = ""; vm.export(false, nav::job) }, { dialog = "" })
    }
    AppScaffold(
        if (selected.isEmpty()) "Organize pages" else "${selected.size} selected",
        if (selected.isEmpty()) nav::back else ({ vm.selection = emptySet() }), if (selected.isEmpty()) "${list.size} pages · changes are saved automatically" else null,
        actions = {
            ActionIcon(Icons.AutoMirrored.Rounded.Undo, "Undo", vm::undo, vm.history.canUndo)
            ActionIcon(Icons.AutoMirrored.Rounded.Redo, "Redo", vm::redo, vm.history.canRedo)
            if (selected.size == list.size) ActionIcon(Icons.Rounded.Deselect, "Select none", { vm.selection = emptySet() })
            else ActionIcon(Icons.Rounded.SelectAll, "Select all", vm::selectAll)
        },
        bottomBar = {
            Column {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Space.s, vertical = Space.xs)) {
                        if (selected.isNotEmpty()) {
                            LabeledAction(Icons.AutoMirrored.Rounded.RotateLeft, "Left", { vm.rotate(-90) })
                            LabeledAction(Icons.AutoMirrored.Rounded.RotateRight, "Right", { vm.rotate(90) })
                            LabeledAction(Icons.Rounded.Delete, "Delete", vm::delete)
                            LabeledAction(Icons.Rounded.ContentCopy, "Duplicate", vm::duplicate)
                            LabeledAction(Icons.Rounded.LowPriority, "Move to", { dialog = "move" })
                            LabeledAction(Icons.Rounded.SaveAlt, "Extract", { vm.export(true, nav::job) }, !vm.busy)
                            if (selected.size == 1) LabeledAction(Icons.Rounded.FindReplace, "Replace", { vm.beginInsert(true); pick() })
                        }
                        LabeledAction(Icons.AutoMirrored.Rounded.NoteAdd, "Blank page", vm::insertBlank)
                        LabeledAction(Icons.Rounded.FileOpen, "From PDF", { vm.beginInsert(false); pick() })
                        LabeledAction(Icons.Rounded.SwapVert, "Reverse", vm::reverse, list.size > 1)
                        LabeledAction(Icons.Rounded.Tag, "Range", { dialog = "range" })
                    }
                }
                ExportBar("Tap to select. Hold and drag to move.", "Create PDF", { dialog = "name" }, busy = vm.busy)
            }
        },
    ) { padding ->
        val grid = rememberLazyGridState()
        val reorder = rememberReorderableLazyGridState(grid) { from, to -> vm.drag(from.index, to.index) }
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.fillMaxSize().padding(padding).background(MaterialTheme.extra.canvas).testTag("pages"), grid,
            contentPadding = PaddingValues(Space.m), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            itemsIndexed(list.pages, key = { _, p -> p.id }) { i, p ->
                ReorderableItem(reorder, p.id) { dragging ->
                    PageTile(vm, p.ref, i, p.id in selected, dragging, Modifier.longPressDraggableHandle(onDragStopped = vm::dropped)) { vm.toggle(p.id) }
                }
            }
        }
    }
}

@Composable
private fun PageTile(vm: OrganizerViewModel, ref: PageRef, index: Int, selected: Boolean, dragging: Boolean, handle: Modifier, onClick: () -> Unit) {
    val size = vm.sizeOf(ref)
    val color = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            handle.fillMaxWidth().aspectRatio(0.74f).clip(RoundedCornerShape(12.dp))
                .background(if (selected) color.primary.copy(alpha = 0.18f) else if (dragging) color.primaryContainer else color.surface.copy(alpha = 0.5f))
                .border(if (selected) 2.5.dp else 0.dp, if (selected) color.primary else Color.Transparent, RoundedCornerShape(12.dp))
                .selectable(selected, onClick = onClick).semantics { contentDescription = "Page ${index + 1}" }.padding(8.dp),
            Alignment.Center,
        ) {
            val shape = Modifier.aspectRatio((size.width / size.height).coerceIn(0.1f, 10f), matchHeightConstraintsFirst = size.width / size.height < 0.74f)
            when (ref) {
                is PageRef.Blank -> Box(shape.background(Color.White), Alignment.Center) { Text("Blank", style = MaterialTheme.typography.labelSmall, color = Color.Gray) }
                is PageRef.Source -> PageImage(vm.fileOf(ref), ref.page, shape, ref.rotation, null)
            }
            if (selected) Box(Modifier.align(Alignment.TopEnd).size(24.dp).clip(CircleShape).background(color.primary), Alignment.Center) {
                Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = color.onPrimary)
            }
        }
        Text("${index + 1}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun AddingDialogs(vm: OrganizerViewModel) {
    when (val a = vm.adding) {
        null -> Unit
        Adding.Loading -> AlertDialog({}, confirmButton = {}, text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            CircularProgressIndicator(Modifier.size(28.dp))
            Text("Opening document…")
        } })
        is Adding.Password -> PasswordDialog("Enter password", "“${a.name}” is protected.", a.error, { vm.password(a.docId, it) }, { vm.adding = null })
        is Adding.Pages -> {
            var text by rememberSaveable(a.doc.docId) { mutableStateOf("") }
            val (pages, error) = remember(text, a.sizes.size) { pagesOf(text, a.sizes.size) }
            AlertDialog(
                { vm.adding = null }, title = { Text("Insert from “${a.doc.name}”") },
                text = { PageRangeField(text, { text = it }, a.sizes.size, error) },
                confirmButton = { TextButton({ vm.insert(a, pages!!) }, enabled = pages != null) { Text("Insert ${pages?.size ?: 0} ${if (pages?.size == 1) "page" else "pages"}") } },
                dismissButton = { TextButton({ vm.adding = null }) { Text("Cancel") } },
            )
        }
    }
}
