package com.pdfmaster.docs.ui.editor

import com.pdfmaster.docs.ui.components.GlassDialog
import androidx.compose.foundation.layout.widthIn
import com.pdfmaster.docs.ui.components.Capsule
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.ui.platform.LocalConfiguration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.pdfmaster.core.domain.rotated
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.Tool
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
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocGate
import com.pdfmaster.docs.ui.tools.PageRangeField
import com.pdfmaster.docs.ui.tools.pages
import com.pdfmaster.docs.ui.tools.pagesOf
import com.pdfmaster.docs.ui.tools.rememberPdfPicker
import com.pdfmaster.docs.work.JobQueue
import com.pdfmaster.docs.work.NewJob
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.serializer
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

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
    data class Password(val docId: String, val name: String, val error: String?, val owner: Boolean = false) : Adding {
        companion object {
            /** The question that follows from a failure, or null when no password would help. */
            fun of(path: String, name: String, code: ErrorCode): Password? = when (code) {
                ErrorCode.PASSWORD_REQUIRED -> Password(path, name, null)
                ErrorCode.WRONG_PASSWORD -> Password(path, name, "Wrong password. Try again.")
                ErrorCode.PERMISSION_RESTRICTED -> Password(path, name, null, owner = true)
                else -> null
            }
        }
    }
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
    /** Readable files the work is done with. */
    private var sources: List<SourceFile> = emptyList()
    /** What the project keeps of them. A protected document stays encrypted there. Null until it was copied. */
    private var kept: List<SourceFile?> = emptyList()
    /** A project that waits for the password of one of its documents. [Adding.Password.docId] is the path of the file. */
    var locked by mutableStateOf<Adding.Password?>(null)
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
        if (saved.get<String>("project") != null || saved.get<Boolean>("stored") == true) resume(null)
    }

    fun resume(password: String?) {
        val asked = locked?.docId
        locked = null
        viewModelScope.launch {
            try {
                val s = projects.load(projectId, OrganizeState.serializer())
                val files = ArrayList<File>()
                for (k in s.sources) try {
                    files += documents.openKept(File(k.path), password.takeIf { k.path == asked }) { it.assemble || it.modify || it.extract }
                } catch (e: PdfMasterException) {
                    locked = Adding.Password.of(k.path, k.name, e.code) ?: throw e
                    return@launch
                }
                sizes = files.map { sessions.sizes(it) }
                shown += files
                sources = files.zip(s.sources) { f, k -> SourceFile(f.path, k.name) }
                kept = s.sources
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
        kept = listOf(null)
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
        for (i in sources.indices) if (kept[i] == null) {
            val s = sources[i]
            val own = projects.adopt(projectId, documents.protectedOriginal(File(s.path)) ?: File(s.path), s.name)
            sources = sources.toMutableList().also { it[i] = SourceFile(documents.openKept(File(own.path), like = File(s.path)).path, s.name) }
            kept = kept.toMutableList().also { it[i] = own }
        }
        val own = kept.filterNotNull()
        projects.save(projectId, ProjectKind.ORGANIZE, own.first().name, history.present.size, OrganizeState.serializer(), OrganizeState(own, history.present, outputName))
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

    fun rotate(degrees: Int, ids: Set<Long> = selection) = change(history.present.rotate(ids, degrees))
    fun rotateAll(degrees: Int) = rotate(degrees, history.present.pages.mapTo(HashSet()) { it.id })
    fun duplicate(id: Long) = change(history.present.duplicate(setOf(id)))

    /** Adds an empty page behind position [after], or at the start for -1, in the size of its neighbour. */
    fun blankAfter(after: Int) {
        val near = history.present.pages.getOrNull(after.coerceAtLeast(0))?.ref?.let(::sizeOf) ?: SizePt(595.276f, 841.89f)
        change(history.present.insert(after + 1, listOf(PageRef.Blank(near))))
    }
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
        kept = kept + null
        sizes = sizes + listOf(a.sizes)
        val refs = chosen.map { PageRef.Source(sources.lastIndex, it) }
        val r = replaceId
        change(if (r != null) history.present.replace(r, refs) else history.present.insert(insertAt, refs))
        adding = null
        replaceId = null
    }

    fun export(tool: Tool, selectedOnly: Boolean, started: (String) -> Unit) {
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
                started(queue.submit(tool.name, listOf(NewJob(name, JobSpec.Assemble(used.map { sources[it] }, mapped, name))), projectId))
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
        AppScaffold(tool.tool.title, nav::back) { p ->
            ErrorState(UserMessage("This project can’t be opened", f.body), Modifier.padding(p)) {
                PrimaryButton("Delete project", { vm.discard(); nav.back() })
            }
        }
        return
    }
    vm.locked?.let { return LockedProject(tool.tool.title, it, vm::resume) }
    if (fromProject || vm.ready) {
        if (vm.ready) Organizer(vm, tool.tool) else AppScaffold(tool.tool.title, nav::back) { p -> LoadingState("Opening project…", Modifier.padding(p)) }
    } else {
        DocGate(tool, { it.assemble || it.modify }) { doc, sizes ->
            LaunchedEffect(doc) { vm.start(doc, sizes) }
            LoadingState()
        }
    }
}

/** Unfinished work on a protected document. It opens only with the password, like the document itself. */
@Composable
internal fun LockedProject(title: String, ask: Adding.Password, open: (String) -> Unit) {
    val nav = LocalNavigator.current
    AppScaffold(title, nav::back) { p -> ErrorState(UserMessage(ask.name, "This document is protected."), Modifier.padding(p)) {} }
    PasswordDialog(
        if (ask.owner) "Owner password required" else "Enter password",
        if (ask.owner) "The author restricted this kind of change. Enter the owner password to continue." else "“${ask.name}” is protected. Enter its password to continue your work.",
        ask.error, open, nav::back,
    )
}

private val tileSizes = listOf(168.dp, 112.dp, 78.dp)

/** What a tap on a page does, and the sentence that says so. */
private fun hint(t: Tool) = when (t) {
    Tool.ROTATE -> "Tap a page to turn it"
    Tool.DELETE -> "Tap the pages you want to remove"
    Tool.DUPLICATE -> "Tap a page to repeat it"
    Tool.ADD_BLANK -> "Tap a page to add a blank page after it"
    Tool.REORDER -> "Hold a page and drag it to its new place"
    else -> "Tap to select. Hold and drag to move."
}

/**
 * Page grid with undo. As “Organize Pages” it offers every action on a selection; started as one of the focused tools,
 * a tap does exactly that one thing, and only matching actions are shown.
 */
@Composable
private fun Organizer(vm: OrganizerViewModel, mode: Tool) {
    val nav = LocalNavigator.current
    var dialog by rememberSaveable { mutableStateOf("") }
    var density by rememberSaveable { mutableIntStateOf(1) }
    val pick = rememberPdfPicker(vm::import)
    val list = vm.pages
    val selected = vm.selection
    val selects = mode in setOf(Tool.ORGANIZE, Tool.DELETE, Tool.REORDER)
    BackHandler(selected.isNotEmpty()) { vm.selection = emptySet() }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    AddingDialogs(vm)
    when (dialog) {
        "range" -> TextDialog("Select pages", "Pages", "", "Select", { vm.selectRange(it); dialog = "" }, { dialog = "" }, support = "For example 1-3, 7, 10-", validate = { t ->
            (PageRanges.parse(t, list.size) as? PageRanges.Result.Error)?.message
        })
        "move" -> TextDialog(
            "Move ${pages(selected.size)}", "New position of the first page", "", "Move",
            { t -> vm.moveTo(t.toInt() - 1); dialog = "" }, { dialog = "" }, number = true,
            validate = { t -> if (t.toIntOrNull()?.takeIf { it in 1..list.size } == null) "Enter a number from 1 to ${list.size}" else null },
        )
        "name" -> TextDialog("Create PDF", "File name", vm.outputName, "Create", { n ->
            dialog = ""
            vm.rename(n)
            if (mode == Tool.DELETE && selected.isNotEmpty()) vm.delete()
            vm.export(mode, false, nav::job)
        }, { dialog = "" })
    }
    val marked = mode == Tool.DELETE
    val title = if (selected.isEmpty()) mode.title else if (marked) "${selected.size} to delete" else "${selected.size} selected"
    AppScaffold(
        title, if (selected.isEmpty()) nav::back else ({ vm.selection = emptySet() }), if (selected.isEmpty()) pages(list.size) + (if (LocalConfiguration.current.screenWidthDp < 360) "" else " · saved automatically") else null,
        actions = {
            ActionIcon(Ic.Undo, "Undo", vm::undo, vm.history.canUndo)
            ActionIcon(Ic.Redo, "Redo", vm::redo, vm.history.canRedo)
            if (selects) {
                if (selected.size == list.size) ActionIcon(Ic.Deselect, "Select none", { vm.selection = emptySet() })
                else ActionIcon(Ic.SelectAll, "Select all", vm::selectAll)
            }
        },
        bottomBar = {
            Column {
                // Floating tools for the pages; the result stands below them.
                if (mode != Tool.DUPLICATE) Box(Modifier.fillMaxWidth().background(MaterialTheme.extra.canvas).padding(horizontal = Space.m).padding(bottom = Space.s), Alignment.Center) { Box(Modifier.widthIn(max = Space.column).glass(GlassShape.card, Glass.FLOAT).clip(GlassShape.card)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Space.s, vertical = Space.xs)) {
                        when (mode) {
                            Tool.ROTATE -> {
                                LabeledAction(Ic.RotateLeft, "All left", { vm.rotateAll(-90) })
                                LabeledAction(Ic.RotateRight, "All right", { vm.rotateAll(90) })
                                LabeledAction(Ic.SwapVert, "Upside down", { vm.rotateAll(180) })
                            }
                            Tool.ADD_BLANK -> {
                                LabeledAction(Ic.AddBlank, "At the start", { vm.blankAfter(-1) })
                                LabeledAction(Ic.AddBlank, "At the end", { vm.blankAfter(list.size - 1) })
                            }
                            Tool.DELETE -> LabeledAction(Ic.Range, "Page range", { dialog = "range" })
                            Tool.DUPLICATE -> {}
                            Tool.REORDER -> {
                                LabeledAction(Ic.MoveTo, "Move to", { dialog = "move" }, selected.isNotEmpty())
                                LabeledAction(Ic.Reverse, "Reverse", vm::reverse, list.size > 1)
                                LabeledAction(Ic.Range, "Range", { dialog = "range" })
                            }
                            else -> {
                                if (selected.isNotEmpty()) {
                                    LabeledAction(Ic.RotateLeft, "Left", { vm.rotate(-90) })
                                    LabeledAction(Ic.RotateRight, "Right", { vm.rotate(90) })
                                    LabeledAction(Ic.Delete, "Delete", vm::delete)
                                    LabeledAction(Ic.DuplicatePages, "Duplicate", vm::duplicate)
                                    LabeledAction(Ic.MoveTo, "Move to", { dialog = "move" })
                                    LabeledAction(Ic.ExtractPages, "Extract", { vm.export(Tool.EXTRACT, true, nav::job) }, !vm.busy)
                                    if (selected.size == 1) LabeledAction(Ic.Replace, "Replace", { vm.beginInsert(true); pick() })
                                }
                                LabeledAction(Ic.AddBlank, "Blank page", vm::insertBlank)
                                LabeledAction(Ic.InsertPdf, "From PDF", { vm.beginInsert(false); pick() })
                                LabeledAction(Ic.Reverse, "Reverse", vm::reverse, list.size > 1)
                                LabeledAction(Ic.Range, "Range", { dialog = "range" })
                            }
                        }
                    }
                } }
                val deleting = marked && selected.isNotEmpty()
                ExportBar(
                    if (marked && selected.size == list.size) "At least one page has to stay" else if (deleting) "${pages(list.size - selected.size)} stay. The original isn’t changed." else hint(mode),
                    if (deleting) "Delete ${pages(selected.size)}" else "Create PDF", { dialog = "name" }, if (marked) selected.size < list.size && (deleting || vm.history.canUndo) else true, vm.busy,
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(MaterialTheme.extra.canvas)) {
            // Short documents and big screens have room for larger pages.
            val tile = tileSizes[density] .coerceAtMost(((LocalConfiguration.current.screenWidthDp - 36) / 2).dp / 1.35f) * (if (LocalConfiguration.current.screenWidthDp >= 600 || list.size <= 6 && density == 1) 1.35f else 1f)
            val grid = rememberLazyGridState()
            val reorder = rememberReorderableLazyGridState(grid) { from, to -> vm.drag(from.index, to.index) }
            LazyVerticalGrid(
                GridCells.Adaptive(tile), Modifier.fillMaxSize().testTag("pages"), grid,
                contentPadding = PaddingValues(start = Space.m, end = Space.m, top = Space.m, bottom = 72.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(list.pages, key = { _, p -> p.id }) { i, p ->
                    ReorderableItem(reorder, p.id) { dragging ->
                        PageTile(vm, p.ref, i, p.id in selected, dragging, mode, Modifier.longPressDraggableHandle(onDragStopped = vm::dropped)) {
                            when (mode) {
                                Tool.ROTATE -> vm.rotate(90, setOf(p.id))
                                Tool.DUPLICATE -> vm.duplicate(p.id)
                                Tool.ADD_BLANK -> vm.blankAfter(i)
                                else -> vm.toggle(p.id)
                            }
                        }
                    }
                }
            }
            Capsule(Modifier.align(Alignment.BottomEnd).padding(Space.m), Glass.FLOAT) {
                Row {
                    ActionIcon(Ic.Minus, "Smaller pages", { density++ }, density < tileSizes.lastIndex)
                    ActionIcon(Ic.Add, "Larger pages", { density-- }, density > 0)
                }
            }
        }
    }
}

@Composable
private fun PageTile(vm: OrganizerViewModel, ref: PageRef, index: Int, selected: Boolean, dragging: Boolean, mode: Tool, handle: Modifier, onClick: () -> Unit) {
    val size = vm.sizeOf(ref)
    val color = MaterialTheme.colorScheme
    val accent = if (mode == Tool.DELETE) color.error else color.primary
    val lift by animateFloatAsState(if (dragging) 1.05f else 1f, label = "lift")
    Column(Modifier.graphicsLayer { scaleX = lift; scaleY = lift }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            handle.fillMaxWidth().aspectRatio(0.74f).clip(RoundedCornerShape(12.dp))
                .background(if (selected) accent.copy(alpha = 0.18f) else if (dragging) color.primaryContainer else color.surface.copy(alpha = 0.5f))
                .border(if (selected) 2.5.dp else 0.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(12.dp))
                .selectable(selected, onClick = onClick).semantics { contentDescription = "Page ${index + 1}" }.padding(7.dp),
            Alignment.Center,
        ) {
            val shape = Modifier.aspectRatio((size.width / size.height).coerceIn(0.1f, 10f), matchHeightConstraintsFirst = size.width / size.height < 0.74f).alpha(if (selected && mode == Tool.DELETE) 0.45f else 1f)
            when (ref) {
                is PageRef.Blank -> Box(shape.background(Color.White), Alignment.Center) { Text("Blank", style = MaterialTheme.typography.labelSmall, color = Color.Gray) }
                is PageRef.Source -> PageImage(vm.fileOf(ref), ref.page, shape, ref.rotation, null)
            }
            val badge = when {
                mode == Tool.ROTATE -> Ic.RotateRight
                mode == Tool.DUPLICATE || mode == Tool.ADD_BLANK -> Ic.Add
                selected -> if (mode == Tool.DELETE) Ic.Delete else Ic.Check
                else -> null
            }
            if (badge != null) Box(Modifier.align(Alignment.TopEnd).size(28.dp).clip(CircleShape).background(accent), Alignment.Center) { Icon(badge, null, Modifier.size(18.dp), tint = if (mode == Tool.DELETE) color.onError else color.onPrimary) }
        }
        Text("${index + 1}", Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun AddingDialogs(vm: OrganizerViewModel) {
    when (val a = vm.adding) {
        null -> Unit
        Adding.Loading -> GlassDialog({}, confirmButton = {}, text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            CircularProgressIndicator(Modifier.size(28.dp))
            Text("Opening document…")
        } })
        is Adding.Password -> PasswordDialog("Enter password", "“${a.name}” is protected.", a.error, { vm.password(a.docId, it) }, { vm.adding = null })
        is Adding.Pages -> {
            var text by rememberSaveable(a.doc.docId) { mutableStateOf("") }
            val (pages, error) = remember(text, a.sizes.size) { pagesOf(text, a.sizes.size) }
            GlassDialog(
                { vm.adding = null }, title = { Text("Insert from “${a.doc.name}”") },
                text = { PageRangeField(text, { text = it }, a.sizes.size, error) },
                confirmButton = { TextButton({ vm.insert(a, pages!!) }, enabled = pages != null) { Text("Insert ${pages?.size ?: 0} ${if (pages?.size == 1) "page" else "pages"}") } },
                dismissButton = { TextButton({ vm.adding = null }) { Text("Cancel") } },
            )
        }
    }
}
