package com.pdfmaster.docs.ui.editor

import com.pdfmaster.docs.ui.components.GlassMenu
import com.pdfmaster.docs.ui.components.GlassDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.navigationBarsPadding
import com.pdfmaster.docs.ui.components.Capsule
import com.pdfmaster.docs.ui.components.brandFill
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.ui.platform.LocalConfiguration
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.AnnotateState
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FontChoice
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.History
import com.pdfmaster.core.domain.ImageElement
import com.pdfmaster.core.domain.InkElement
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.MarkupElement
import com.pdfmaster.core.domain.MarkupKind
import com.pdfmaster.core.domain.NoteElement
import com.pdfmaster.core.domain.OverlayElement
import com.pdfmaster.core.domain.OverlayOps
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PointPt
import com.pdfmaster.core.domain.ProjectKind
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.ShapeElement
import com.pdfmaster.core.domain.ShapeKind
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.SourceFile
import com.pdfmaster.core.domain.TextElement
import com.pdfmaster.core.engine.ImagePipeline
import com.pdfmaster.core.engine.OverlayRenderer
import com.pdfmaster.core.engine.PageText
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.SignatureStore
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.PageTiles
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.VisiblePage
import com.pdfmaster.docs.ui.bucket
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceChip
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ColorRow
import com.pdfmaster.docs.ui.components.ConfirmDialog
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.LabeledAction
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.PdfPageThumbnail
import com.pdfmaster.docs.ui.components.Pill
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.components.ToggleChip
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocGate
import com.pdfmaster.docs.ui.tools.label
import com.pdfmaster.docs.ui.viewer.Viewport
import com.pdfmaster.docs.work.JobQueue
import com.pdfmaster.docs.work.NewJob
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.serializer

enum class Pen(val label: String, val icon: ImageVector) {
    SELECT("Move", Ic.Cursor), TEXT("Text", Ic.Text), INK("Pen", Ic.Pen),
    HIGHLIGHT("Highlight", Ic.Highlighter), UNDERLINE("Underline", Ic.Underline), STRIKE("Strike", Ic.Strike),
    ERASER("Eraser", Ic.Eraser), SIGN("Signature", Ic.Sign), IMAGE("Picture", Ic.Picture), NOTE("Note", Ic.Note),
    RECTANGLE("Rectangle", Ic.Rectangle), ELLIPSE("Circle", Ic.Circle), ARROW("Arrow", Ic.Arrow), LINE("Line", Ic.Line);

    val shape: ShapeKind? get() = when (this) { RECTANGLE -> ShapeKind.RECTANGLE; ELLIPSE -> ShapeKind.ELLIPSE; ARROW -> ShapeKind.ARROW; LINE -> ShapeKind.LINE; else -> null }
    val markup: MarkupKind? get() = when (this) { HIGHLIGHT -> MarkupKind.HIGHLIGHT; UNDERLINE -> MarkupKind.UNDERLINE; STRIKE -> MarkupKind.STRIKE; else -> null }
    val hasStyle: Boolean get() = this in setOf(INK, HIGHLIGHT, UNDERLINE, STRIKE, TEXT) || shape != null
}

data class PenStyle(val color: Int, val width: Float = 2.5f)

typealias Overlays = Map<Int, List<OverlayElement>>

@HiltViewModel
class AnnotateViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val projects: ProjectStore,
    private val documents: DocumentRepository,
    val signatures: SignatureStore,
    private val sessions: PdfSessions,
    private val queue: JobQueue,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val projectId: String = saved["project"] ?: saved["created"] ?: projects.newId().also { saved["created"] = it }
    private var source: SourceFile? = null
    /** The project's own copy. A protected document stays encrypted in it. */
    private var kept: SourceFile? = null
    var locked by mutableStateOf<Adding.Password?>(null)
        private set
    var file by mutableStateOf<File?>(null)
        private set
    var sizes by mutableStateOf<List<SizePt>>(emptyList())
        private set
    var history by mutableStateOf<History<Overlays>>(History(emptyMap()))
        private set
    /** Live state during a drag; becomes one undo step when the finger lifts. */
    var draft by mutableStateOf<Overlays?>(null)
    var page by mutableStateOf(0)
        private set
    var pen by mutableStateOf(Pen.SELECT)
    var selected by mutableStateOf<String?>(null)
    val styles = mutableStateMapOf(
        Pen.INK to PenStyle(0xFF1D4ED8.toInt()), Pen.HIGHLIGHT to PenStyle(0x66FFD60A), Pen.UNDERLINE to PenStyle(0xFFD92D20.toInt()),
        Pen.STRIKE to PenStyle(0xFFD92D20.toInt()), Pen.RECTANGLE to PenStyle(0xFFD92D20.toInt()),
    )
    var textStyle by mutableStateOf(TextElement("", "", 0f, 0f, 1f))
    var pageText by mutableStateOf<PageText?>(null)
        private set
    var outputName by mutableStateOf("")
    /** The document's own annotations before any change. [file] is then a copy that doesn't show them. */
    var initial by mutableStateOf<Overlays>(emptyMap())
        private set
    private var lifted = false
    var editable by mutableStateOf(true)
    var failure by mutableStateOf<UserMessage?>(null)
        private set
    var message by mutableStateOf<UserMessage?>(null)
    var busy by mutableStateOf(false)
        private set
    private val saver = AutoSaver(viewModelScope, { message = Errors.describe(it) }) { persist() }

    val overlays: Overlays get() = draft ?: history.present
    val elements: List<OverlayElement> get() = overlays[page].orEmpty()
    val current: OverlayElement? get() = elements.firstOrNull { it.id == selected }
    val unchanged: Boolean get() = history.present == initial
    /** Existing annotations can also be saved unchanged, as a fixed part of the page. */
    val canSave: Boolean get() = !unchanged || initial.isNotEmpty()
    fun styleOf(p: Pen) = styles.getValue(if (p.shape != null) Pen.RECTANGLE else p)
    fun setStyle(p: Pen, s: PenStyle) { styles[if (p.shape != null) Pen.RECTANGLE else p] = s }

    init {
        if (saved.get<String>("project") != null || saved.get<Boolean>("stored") == true) resume(null)
    }

    fun resume(password: String?) {
        locked = null
        viewModelScope.launch {
            try {
                val s = projects.load(projectId, AnnotateState.serializer())
                val f = try {
                    documents.openKept(File(s.source.path), password) { it.annotate || it.modify }
                } catch (e: PdfMasterException) {
                    locked = Adding.Password.of(s.source.path, s.source.name, e.code) ?: throw e
                    return@launch
                }
                sizes = sessions.sizes(f)
                source = SourceFile(f.path, s.source.name)
                kept = s.source
                outputName = s.outputName
                editable = s.editable
                file = if (s.lifted) lift(f) else f
                history = History(s.overlays)
                open(s.currentPage.coerceIn(sizes.indices))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                failure = Errors.describe(e)
            }
        }
    }

    fun start(doc: WorkingDoc, s: List<SizePt>) {
        if (source != null || saved.get<Boolean>("stored") == true) return
        source = doc.source
        sizes = s
        outputName = "${doc.baseName}_annotated"
        viewModelScope.launch {
            file = lift(doc.file)
            history = History(initial)
            open(0)
        }
    }

    /** Makes the annotations of the document editable. Returns the file to show below them. */
    private suspend fun lift(f: File): File {
        val (copy, found) = try {
            documents.lift(f)
        } catch (e: PdfMasterException) {
            // The annotations then stay where they are, and everything else works as usual.
            null
        } ?: return f
        lifted = true
        initial = found
        return copy
    }

    fun open(p: Int) {
        if (p !in sizes.indices) return
        page = p
        selected = null
        draft = null
        pageText = null
        val f = file ?: return
        viewModelScope.launch {
            val t = runCatching { sessions.use(f) { it.text(p) } }.getOrNull()
            if (page == p) pageText = t ?: PageText.EMPTY
        }
    }

    private suspend fun persist() {
        val s = source ?: return
        // The project keeps its own copy; the original is never written to.
        val own = kept ?: projects.adopt(projectId, documents.protectedOriginal(File(s.path)) ?: File(s.path), s.name).also {
            source = SourceFile(documents.openKept(File(it.path), like = File(s.path)).path, s.name)
            kept = it
        }
        projects.save(projectId, ProjectKind.ANNOTATE, own.name, sizes.size, AnnotateState.serializer(), AnnotateState(own, history.present, page, outputName, lifted, editable))
        saved["stored"] = true
    }

    private fun with(list: List<OverlayElement>): Overlays = history.present.toMutableMap().apply { if (list.isEmpty()) remove(page) else put(page, list) }

    fun commit(next: Overlays) {
        draft = null
        history = history.push(next)
        saver.changed()
    }

    fun commitDraft() { draft?.let { commit(it) } }
    fun add(e: OverlayElement, select: Boolean = true) {
        commit(with(history.present[page].orEmpty() + e))
        if (select) { selected = e.id; pen = Pen.SELECT }
    }

    fun replaced(e: OverlayElement): Overlays = with(history.present[page].orEmpty().map { if (it.id == e.id) e else it })
    fun replace(e: OverlayElement) = commit(replaced(e))
    fun remove(ids: Set<String>): Overlays = with(elements.filter { it.id !in ids })
    fun deleteSelected() { selected?.let { commit(remove(setOf(it))) }; selected = null }
    fun duplicateSelected() {
        val e = current ?: return
        val id = newId()
        add(OverlayOps.translate(when (e) {
            is TextElement -> e.copy(id = id)
            is InkElement -> e.copy(id = id)
            is ShapeElement -> e.copy(id = id)
            is MarkupElement -> e.copy(id = id)
            is ImageElement -> e.copy(id = id)
            is NoteElement -> e.copy(id = id)
        }, 14f, 14f))
    }

    fun undo() { history = history.undo(); selected = null; saver.changed() }
    fun redo() { history = history.redo(); selected = null; saver.changed() }

    fun addPicture(uri: Uri) = viewModelScope.launch {
        try {
            val i = projects.addImage(projectId, uri)
            place(i.path, i.width, i.height, 0.5f, false)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            message = Errors.describe(e)
        }
    }

    fun addSignature(bitmap: Bitmap, keep: Boolean) = viewModelScope.launch {
        try {
            val f = withContext(Dispatchers.IO) {
                projects.newImageFile(projectId).also { f -> f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; if (keep) signatures.keep(f) }
            }
            place(f.path, bitmap.width, bitmap.height, 0.35f, true)
        } catch (e: java.io.IOException) {
            message = Errors.describe(PdfMasterException(ErrorCode.LOW_STORAGE, cause = e))
        }
    }

    fun addSaved(f: File) = viewModelScope.launch {
        val own = withContext(Dispatchers.IO) { projects.newImageFile(projectId).also { f.copyTo(it) } }
        ImagePipeline.inspect(own)?.let { (w, h) -> place(own.path, w, h, 0.35f, true) }
    }

    private fun place(path: String, w: Int, h: Int, share: Float, sign: Boolean) {
        val s = sizes[page]
        var pw = s.width * share
        var ph = pw * h / w
        if (ph > s.height * 0.6f) { ph = s.height * 0.6f; pw = ph * w / h }
        add(ImageElement(newId(), path, RectPt.ofSize((s.width - pw) / 2, (s.height - ph) / 2, pw, ph), signature = sign))
    }

    fun export(tool: Tool, started: (String) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                saver.drop()
                persist()
                started(queue.submit(tool.name, listOf(NewJob(outputName, JobSpec.Annotate(source!!, history.present, outputName, editable, lifted))), projectId))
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

    override fun onCleared() {
        saver.flush(appScope)
        val shown = file
        if (lifted && shown != null) appScope.launch(Dispatchers.IO) { shown.delete() }
    }

    companion object { fun newId(): String = UUID.randomUUID().toString() }
}

@Composable
fun AnnotateScreen(tool: ToolViewModel, fromProject: Boolean, vm: AnnotateViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    vm.failure?.let { f ->
        AppScaffold(tool.tool.title, nav::back) { p ->
            ErrorState(UserMessage("This project can’t be opened", f.body), Modifier.padding(p)) { PrimaryButton("Delete project", { vm.discard(); nav.back() }) }
        }
        return
    }
    vm.locked?.let { return LockedProject(tool.tool.title, it, vm::resume) }
    val file = vm.file
    when {
        file != null -> Editor(vm, file, tool.tool)
        fromProject -> AppScaffold(tool.tool.title, nav::back) { p -> LoadingState("Opening project…", Modifier.padding(p)) }
        else -> DocGate(tool, { it.annotate || it.modify }) { doc, sizes ->
            LaunchedEffect(doc) { vm.start(doc, sizes) }
            LoadingState()
        }
    }
}

@Composable
private fun Editor(vm: AnnotateViewModel, file: File, tool: Tool) {
    val nav = LocalNavigator.current
    var dialog by rememberSaveable { mutableStateOf("") }
    var at by remember { mutableStateOf(PointPt(0f, 0f)) }
    var panel by rememberSaveable { mutableStateOf(false) }
    var thumbs by rememberSaveable { mutableStateOf(false) }
    var more by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val signing = rememberSaveable { mutableStateOf(tool == Tool.SIGN) }
    LaunchedEffect(Unit) { if (signing.value) { signing.value = false; if (vm.unchanged) dialog = "sign" } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(vm::addPicture) }
    val cur = vm.current
    BackHandler(more || vm.selected != null || vm.pen != Pen.SELECT) { if (more) more = false else { vm.selected = null; vm.pen = Pen.SELECT } }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    when (dialog) {
        "text" -> TextDialog("Add text", "Text", "", "Add", { t ->
            val s = vm.sizes[vm.page]
            val e = vm.textStyle.copy(id = AnnotateViewModel.newId(), text = t, x = at.x, y = at.y)
            val w = OverlayRenderer.measure(e).width.coerceIn(20f, max(60f, s.width - at.x - 12f))
            vm.add(e.copy(width = w))
            panel = true
            dialog = ""
        }, { dialog = "" }, multiline = true, support = "Adds text on top of the page. The original text isn’t changed.")
        "edit" -> when (cur) {
            is TextElement -> TextDialog("Edit text", "Text", cur.text, "Done", { vm.replace(cur.copy(text = it, width = max(cur.width, 20f))); dialog = "" }, { dialog = "" }, multiline = true)
            is NoteElement -> TextDialog("Edit note", "Note", cur.text, "Done", { vm.replace(cur.copy(text = it)); dialog = "" }, { dialog = "" }, multiline = true)
            else -> dialog = ""
        }
        "note" -> TextDialog("Add note", "Note", "", "Add", { vm.add(NoteElement(AnnotateViewModel.newId(), at.x, at.y, it)); dialog = "" }, { dialog = "" }, multiline = true, support = "Saved as a real PDF comment.")
        "sign" -> SignatureDialog(vm) { dialog = "" }
        "name" -> TextDialog("Save as new PDF", "File name", vm.outputName, "Save", { vm.outputName = it; dialog = ""; vm.export(tool, nav::job) }, { dialog = "" }, support = "Your original document stays unchanged.") {
            ToggleRow("Can be changed later", vm.editable, { vm.editable = it }, "Marks, drawings and added text stay editable here and in other PDF apps. Turn off to make them a fixed part of the page, where added text can also be found by search. Pictures and signatures are always fixed.")
        }
        "discard" -> ConfirmDialog("Discard all changes?", "Everything you added to this document will be removed. The original PDF is not affected.", "Discard", { vm.discard(); nav.back() }, { dialog = "" }, destructive = true)
        "about" -> GlassDialog({ dialog = "" }, title = { Text("What this editor does") }, text = {
            Text("You add text, drawings and comments on top of the pages. Text that is already in the PDF can be marked, but not rewritten.\n\nMarks, drawings and comments from this app, and most of those from other apps, can be changed here too.\n\nScanned pages are pictures. Use “Searchable PDF” first if you want to mark or search their text.")
        }, confirmButton = { TextButton({ dialog = "" }) { Text("OK") } })
    }

    fun choose(p: Pen) {
        vm.selected = null
        more = false
        when (p) {
            Pen.SIGN -> dialog = "sign"
            Pen.IMAGE -> pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            else -> vm.pen = p
        }
    }
    val colors = MaterialTheme.colorScheme
    val styled = cur != null || vm.pen.hasStyle
    // Five actions fill the bar of a narrow phone; a title of two letters would help nobody.
    val narrow = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 340
    AppScaffold(
        if (narrow) "" else if (tool == Tool.SIGN) "Sign" else tool.title, nav::back, if (narrow) null else "Saved automatically",
        actions = {
            ActionIcon(Ic.Undo, "Undo", vm::undo, vm.history.canUndo)
            ActionIcon(Ic.Redo, "Redo", vm::redo, vm.history.canRedo)
            Box {
                ActionIcon(Ic.More, "More", { menu = true })
                GlassMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Discard changes") }, { menu = false; dialog = "discard" }, enabled = !vm.unchanged, leadingIcon = { Icon(Ic.Delete, null) })
                    DropdownMenuItem({ Text("About this editor") }, { menu = false; dialog = "about" }, leadingIcon = { Icon(Ic.Info, null) })
                }
            }
        },
        trailing = {
            val on = vm.canSave && !vm.busy
            Button({ dialog = "name" }, Modifier.then(if (on) Modifier.brandFill(GlassShape.capsule) else Modifier).testTag("export"), enabled = on, shape = GlassShape.capsule, colors = ButtonDefaults.buttonColors(Color.Transparent, colors.onPrimary), contentPadding = PaddingValues(horizontal = 18.dp)) { Text("Save") }
        },
    ) { p ->
        @Composable
        fun canvas(modifier: Modifier, strip: Boolean) = Box(modifier) {
            EditCanvas(vm, file) { kind, x, y -> at = PointPt(x, y); dialog = kind }
            val hint = when {
                vm.pen == Pen.TEXT -> "Tap where the text should start"
                vm.pen == Pen.NOTE -> "Tap to place a comment"
                vm.pen.markup != null && vm.pageText?.text?.any { it.isLetterOrDigit() } == false -> "No text on this page. Drag to mark an area."
                vm.pen.markup != null -> "Drag across the text"
                vm.pen.shape != null -> "Drag to draw"
                vm.pen == Pen.ERASER -> "Touch anything you added to remove it"
                else -> null
            }
            AnimatedVisibility(hint != null && cur == null, Modifier.align(Alignment.TopCenter).padding(Space.s), fadeIn(), fadeOut()) { Pill(hint.orEmpty()) }
            Capsule(Modifier.align(Alignment.BottomCenter).padding(Space.s), Glass.FLOAT) {
                    ActionIcon(Ic.ChevronLeft, "Previous page", { vm.open(vm.page - 1) }, vm.page > 0)
                    val label = Modifier.clip(RoundedCornerShape(50)).then(if (strip) Modifier.clickable(onClickLabel = if (thumbs) "Hide pages" else "Show pages") { thumbs = !thumbs } else Modifier)
                    Text("${vm.page + 1} / ${vm.sizes.size}", label.padding(horizontal = Space.m, vertical = Space.m), style = MaterialTheme.typography.labelLarge)
                    ActionIcon(Ic.ChevronRight, "Next page", { vm.open(vm.page + 1) }, vm.page < vm.sizes.lastIndex)
            }
        }

        @Composable
        fun controls() {
            if (cur != null) SelectionPanel(vm, cur, panel, { panel = !panel }) { dialog = "edit" }
            else if (vm.pen.hasStyle) StyleStrip(vm, panel) { panel = !panel }
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(top = p.calculateTopPadding())) {
            val landscape = maxWidth > maxHeight * 1.1f
            val wide = maxWidth >= 840.dp
            if (landscape || maxWidth >= 700.dp) Row(Modifier.background(MaterialTheme.extra.canvas)) {
                // All tools in reach of the left hand, settings on the right where there is room.
                Box(Modifier.fillMaxHeight().padding(Space.s).glass(GlassShape.panel, Glass.FLOAT).clip(GlassShape.panel)) {
                    LazyVerticalGrid(GridCells.Fixed(if (wide) 2 else 1), Modifier.width(if (wide) 160.dp else 84.dp).fillMaxHeight(), contentPadding = PaddingValues(Space.s), verticalArrangement = Arrangement.spacedBy(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(Pen.entries.size) { i -> val t = Pen.entries[i]; LabeledAction(t.icon, t.label, { choose(t) }, selected = vm.pen == t && cur == null, modifier = Modifier.fillMaxWidth()) }
                    }
                }
                canvas(Modifier.weight(1f).fillMaxHeight(), false)
                if (wide || styled) {
                    Box(Modifier.width(if (wide) 308.dp else 260.dp).fillMaxHeight().padding(Space.s).glass(GlassShape.panel, Glass.FLOAT).clip(GlassShape.panel)) {
                        if (styled) Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = Space.m)) {
                            SectionHeader(if (cur != null) "Selected" else vm.pen.label, Modifier.padding(horizontal = Space.l))
                            if (cur != null) SelectionPanel(vm, cur, true, null) { dialog = "edit" } else StylePanel(vm)
                        } else Column {
                            SectionHeader("Pages", Modifier.padding(Space.l))
                            val grid = rememberLazyGridState(vm.page)
                            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), grid, PaddingValues(horizontal = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                                items(vm.sizes.size) { i ->
                                    PdfPageThumbnail(file, i, vm.sizes[i], i == vm.page, colors.primary, if (vm.overlays[i].orEmpty() == vm.initial[i].orEmpty()) "${i + 1}" else "${i + 1} · edited", Modifier.clickable { vm.open(i) })
                                }
                            }
                        }
                    }
                }
            } else Column(Modifier.background(MaterialTheme.extra.canvas)) {
                canvas(Modifier.weight(1f).fillMaxWidth(), true)
                // The tools hover below the page and never cover it.
                Box(Modifier.navigationBarsPadding().padding(start = Space.s, end = Space.s, bottom = Space.s).fillMaxWidth().glass(GlassShape.panel, Glass.FLOAT).clip(GlassShape.panel)) {
                    Column(Modifier.animateContentSize()) {
                        if (thumbs) PageStrip(vm, file)
                        if (more) Column(Modifier.padding(Space.m), Arrangement.spacedBy(Space.xs)) {
                            for (row in Pen.entries.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                                for (t in row) LabeledAction(t.icon, t.label, { choose(t) }, selected = vm.pen == t && cur == null, modifier = Modifier.weight(1f))
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        } else {
                            controls()
                            Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs, vertical = Space.xs)) {
                                for (t in dock) LabeledAction(t.icon, t.label, { choose(t) }, selected = vm.pen == t && cur == null, modifier = Modifier.weight(1f).widthIn(min = 0.dp))
                                // A tool from the full list stays visible here while it is in use.
                                val other = vm.pen.takeIf { it !in dock && cur == null }
                                LabeledAction(other?.icon ?: Ic.MoreTools, other?.label ?: "All tools", { more = true }, selected = other != null, modifier = Modifier.weight(1f))
                            }
                        }
                        if (more) SecondaryButton("Close", { more = false }, Modifier.align(Alignment.CenterHorizontally).padding(bottom = Space.s))
                    }
                }
            }
        }
    }
    val first = rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(vm.pen, vm.pageText) {
        // Marking needs text. On a scan, say so when a marking tool is chosen, and only once.
        val scan = vm.pageText?.text?.none { it.isLetterOrDigit() } == true
        if (first.value && scan && vm.pen in setOf(Pen.HIGHLIGHT, Pen.UNDERLINE, Pen.STRIKE)) { first.value = false; dialog = "about" }
    }
}

@Composable
private fun PageStrip(vm: AnnotateViewModel, file: File) {
    val list = rememberLazyListState((vm.page - 1).coerceAtLeast(0))
    LazyRow(Modifier.fillMaxWidth().height(104.dp).padding(vertical = Space.s), list, horizontalArrangement = Arrangement.spacedBy(Space.s), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.m)) {
        items(vm.sizes.size) { i ->
            Box(
                Modifier.height(88.dp).aspectRatio(vm.sizes[i].run { width / height }.coerceIn(.3f, 3f)).clickable { vm.open(i) }
                    .border(if (i == vm.page) 3.dp else 1.dp, if (i == vm.page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            ) {
                PageImage(file, i, Modifier.fillMaxSize())
                if (!vm.overlays[i].isNullOrEmpty()) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(10.dp).background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(5.dp)).semantics { contentDescription = "Has annotations" })
                Text("${i + 1}", Modifier.align(Alignment.BottomCenter).background(MaterialTheme.colorScheme.surface.copy(alpha = .8f)).padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private val dock = listOf(Pen.SELECT, Pen.TEXT, Pen.INK, Pen.HIGHLIGHT, Pen.ERASER)

/** Colors in reach while drawing; everything else opens from here. */
@Composable
private fun StyleStrip(vm: AnnotateViewModel, open: Boolean, onToggle: () -> Unit) = Column(Modifier.padding(top = Space.xs)) {
    if (open) StylePanel(vm) else Row(Modifier.padding(start = Space.m), verticalAlignment = Alignment.CenterVertically) {
        val color = if (vm.pen == Pen.TEXT) vm.textStyle.color else vm.styleOf(vm.pen).color
        ColorRow(color, { c -> if (vm.pen == Pen.TEXT) vm.textStyle = vm.textStyle.copy(color = c) else vm.setStyle(vm.pen, vm.styleOf(vm.pen).copy(color = c)) }, Modifier.weight(1f), 28.dp)
        ActionIcon(Ic.Tune, "Style", onToggle)
    }
    if (open) SecondaryButton("Close", onToggle, Modifier.align(Alignment.CenterHorizontally))
}

private fun alphaOf(c: Int) = ((c ushr 24) and 0xFF) / 255f
private fun withAlpha(c: Int, a: Float) = (c and 0xFFFFFF) or ((a * 255).roundToInt().coerceIn(0, 255) shl 24)

@Composable
private fun StylePanel(vm: AnnotateViewModel) = Column(Modifier.padding(horizontal = Space.l, vertical = Space.s).widthIn(max = Space.column)) {
    if (vm.pen == Pen.TEXT) {
        TextStyleControls(vm.textStyle) { vm.textStyle = it }
        return@Column
    }
    val s = vm.styleOf(vm.pen)
    ColorRow(s.color, { vm.setStyle(vm.pen, s.copy(color = it)) })
    if (vm.pen == Pen.INK || vm.pen.shape != null) SliderRow("Thickness", s.width, 0.5f..24f, { vm.setStyle(vm.pen, s.copy(width = (it * 2).roundToInt() / 2f)) }, { "$it pt" })
    SliderRow("Opacity", alphaOf(s.color), 0.1f..1f, { vm.setStyle(vm.pen, s.copy(color = withAlpha(s.color, it))) }, { "${(it * 100).roundToInt()}%" })
}

@Composable
private fun TextStyleControls(e: TextElement, onChange: (TextElement) -> Unit) = Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s)) {
    ColorRow(e.color, { onChange(e.copy(color = it)) })
    ChoiceRow(FontChoice.entries, e.font, { it.label }, { onChange(e.copy(font = it)) })
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        ToggleChip("Bold", e.bold) { onChange(e.copy(bold = it)) }
        ToggleChip("Italic", e.italic) { onChange(e.copy(italic = it)) }
        for (a in HAlign.entries) ChoiceChip(a.label, e.align == a) { onChange(e.copy(align = a)) }
    }
    SliderRow("Font size", e.fontSize, 6f..96f, { onChange(e.copy(fontSize = it.roundToInt().toFloat())) }, { "${it.roundToInt()} pt" })
}

@Composable
private fun SelectionPanel(vm: AnnotateViewModel, e: OverlayElement, open: Boolean, onToggle: (() -> Unit)?, onEdit: () -> Unit) = Column(Modifier.padding(horizontal = Space.m).widthIn(max = Space.column)) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        if (e is TextElement || e is NoteElement) LabeledAction(Ic.Edit, "Edit", onEdit)
        if (onToggle != null) LabeledAction(Ic.Tune, "Style", onToggle, selected = open)
        LabeledAction(Ic.Copy, "Duplicate", vm::duplicateSelected)
        LabeledAction(Ic.Delete, "Delete", vm::deleteSelected)
        LabeledAction(Ic.Close, "Done", { vm.selected = null })
    }
    if (!open) return@Column
    val rotatable = e is TextElement || e is ImageElement
    when (e) {
        is TextElement -> TextStyleControls(e) { n ->
            // The box grows with larger letters, so a line that fitted before still fits.
            vm.replace(if (n.fontSize != e.fontSize) n.copy(width = e.width * n.fontSize / e.fontSize) else n)
        }
        is InkElement -> {
            ColorRow(e.color, { vm.replace(e.copy(color = it)) })
            SliderRow("Thickness", e.strokeWidth, 0.5f..24f, { vm.replace(e.copy(strokeWidth = (it * 2).roundToInt() / 2f)) }, { "$it pt" })
            SliderRow("Opacity", alphaOf(e.color), 0.1f..1f, { vm.replace(e.copy(color = withAlpha(e.color, it))) }, { "${(it * 100).roundToInt()}%" })
        }
        is ShapeElement -> {
            ColorRow(e.color, { vm.replace(e.copy(color = it)) })
            SliderRow("Thickness", e.strokeWidth, 0.5f..24f, { vm.replace(e.copy(strokeWidth = (it * 2).roundToInt() / 2f)) }, { "$it pt" })
            SliderRow("Opacity", alphaOf(e.color), 0.1f..1f, { vm.replace(e.copy(color = withAlpha(e.color, it))) }, { "${(it * 100).roundToInt()}%" })
        }
        is MarkupElement -> {
            ColorRow(e.color, { vm.replace(e.copy(color = it)) })
            SliderRow("Opacity", alphaOf(e.color), 0.1f..1f, { vm.replace(e.copy(color = withAlpha(e.color, it))) }, { "${(it * 100).roundToInt()}%" })
        }
        is ImageElement -> SliderRow("Opacity", e.opacity, 0.1f..1f, { vm.replace(e.copy(opacity = it)) }, { "${(it * 100).roundToInt()}%" })
        is NoteElement -> ColorRow(e.color, { vm.replace(e.copy(color = it)) })
    }
    if (rotatable) SliderRow("Rotation", OverlayOps.rotationOf(e), 0f..359f, { vm.replace(OverlayOps.rotate(e, it.roundToInt().toFloat())) }, { "${it.roundToInt()}°" })
}

private fun heightOf(e: TextElement) = OverlayRenderer.textHeight(e)

private fun rotated(x: Float, y: Float, cx: Float, cy: Float, degrees: Float): PointPt {
    val r = Math.toRadians(degrees.toDouble())
    val dx = x - cx
    val dy = y - cy
    return PointPt((cx + dx * cos(r) - dy * sin(r)).toFloat(), (cy + dx * sin(r) + dy * cos(r)).toFloat())
}

/** Resizes while the visible top-left corner stays where it is, also for rotated elements. */
internal fun resizeAnchored(e: OverlayElement, dx: Float, dy: Float, height: (TextElement) -> Float): OverlayElement {
    val a = OverlayOps.rotationOf(e)
    val before = OverlayOps.bounds(e, height)
    val d = rotated(dx, dy, 0f, 0f, -a)
    val n = OverlayOps.resize(e, d.x, d.y)
    if (a == 0f) return n
    val after = OverlayOps.bounds(n, height)
    val p = rotated(before.left, before.top, before.centerX, before.centerY, a)
    val q = rotated(after.left, after.top, after.centerX, after.centerY, a)
    return OverlayOps.translate(n, p.x - q.x, p.y - q.y)
}

private enum class Grab { NONE, MOVE, RESIZE, ROTATE }

@Composable
private fun EditCanvas(vm: AnnotateViewModel, file: File, onPlace: (String, Float, Float) -> Unit) {
    val pdf = LocalPdf.current
    val density = LocalDensity.current
    val size = vm.sizes[vm.page]
    val view = remember(vm.page, size) { Viewport(listOf(size), true) }
    val tiles = remember(file) { PageTiles(pdf, file) }
    val pictures = remember { mutableStateMapOf<String, Bitmap>() }
    val live = remember { mutableStateListOf<PointPt>() }
    val accent = MaterialTheme.colorScheme.secondary
    LaunchedEffect(view, tiles) {
        val page = vm.page
        snapshotFlow { view.rect(0) to view.size }.collectLatest { (r, s) ->
            if (s.width > 0) tiles.load(listOf(VisiblePage(page, r)), emptyList(), s, bucket((view.fitScale() * size.width).roundToInt().coerceAtMost(1080)))
        }
    }
    LaunchedEffect(vm.elements) {
        for (e in vm.elements.filterIsInstance<ImageElement>()) if (e.path !in pictures) {
            withContext(Dispatchers.IO) { runCatching { ImagePipeline.decode(File(e.path), 1200) }.getOrNull() }?.let { pictures[e.path] = it }
        }
    }

    Box(
        Modifier.fillMaxSize().clipToBounds().testTag("editor").onSizeChanged { view.resize(it, density, 0f, with(density) { 64.dp.toPx() }) }
            .semantics { contentDescription = "Page ${vm.page + 1}, ${vm.elements.size} annotations" }
            .pointerInput(view, vm.pen) {
                val reach = 22.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun page(o: Offset) = view.rect(0).let { PointPt((o.x - it.left) / view.scale, (o.y - it.top) / view.scale) }
                    val start = page(down.position)
                    val pen = vm.pen
                    val slop = 10.dp.toPx() / view.scale
                    var moved = false
                    var transform = false
                    var grab = Grab.NONE
                    val original = vm.current
                    if (pen == Pen.SELECT && original != null) {
                        val h = handles(original, size, view.scale, reach)
                        fun near(p: PointPt?) = p != null && hypot(p.x - start.x, p.y - start.y) * view.scale < reach
                        grab = when {
                            near(h.resize) -> Grab.RESIZE
                            near(h.rotate) -> Grab.ROTATE
                            OverlayOps.bounds(original, ::heightOf).inset(-slop).let { b -> OverlayOps.unrotate(start.x, start.y, b, OverlayOps.rotationOf(original)).let { (x, y) -> b.contains(x, y) } } -> Grab.MOVE
                            else -> Grab.NONE
                        }
                    }
                    live.clear()
                    if (pen == Pen.INK) live += start
                    val erased = HashSet<String>()
                    fun erase(p: PointPt) {
                        vm.elements.filter { it.id !in erased && OverlayOps.hit(it, p.x, p.y, slop, ::heightOf) }.forEach { erased += it.id }
                        if (erased.isNotEmpty()) vm.draft = vm.remove(erased)
                    }
                    if (pen == Pen.ERASER) erase(start)
                    var last = start
                    while (true) {
                        val e = awaitPointerEvent()
                        val fingers = e.changes.count { it.pressed }
                        if (fingers > 1 && !transform) {
                            // A second finger always means zooming, so an unfinished stroke is dropped.
                            transform = true
                            live.clear()
                            vm.draft = null
                        }
                        if (transform) {
                            e.calculateCentroid(false).takeIf { it != Offset.Unspecified }?.let { view.zoom(e.calculateZoom(), it) }
                            view.pan(e.calculatePan())
                        } else e.changes.firstOrNull { it.pressed }?.let { c ->
                            if (!moved && (c.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            val p = page(c.position)
                            if (moved) when {
                                pen == Pen.INK -> live += p
                                pen == Pen.ERASER -> erase(p)
                                pen.shape != null -> { live.clear(); live += start; live += p }
                                pen.markup != null -> { live.clear(); live += start; live += p }
                                pen == Pen.SELECT && original != null && grab != Grab.NONE -> vm.draft = vm.replaced(when (grab) {
                                    Grab.MOVE -> OverlayOps.translate(original, p.x - start.x, p.y - start.y)
                                    Grab.RESIZE -> resizeAnchored(original, p.x - start.x, p.y - start.y, ::heightOf)
                                    else -> OverlayOps.bounds(original, ::heightOf).let { b ->
                                        val deg = Math.toDegrees(atan2((p.y - b.centerY).toDouble(), (p.x - b.centerX).toDouble())).toFloat() + 90
                                        // Snap to straight angles.
                                        val snap = (deg / 90).roundToInt() * 90f
                                        OverlayOps.rotate(original, if (kotlin.math.abs(deg - snap) < 4) snap else deg)
                                    }
                                })
                                pen == Pen.SELECT || pen == Pen.TEXT || pen == Pen.NOTE -> view.pan(e.calculatePan())
                            }
                            last = p
                        }
                        e.changes.forEach { it.consume() }
                        if (fingers == 0) break
                    }
                    if (transform) return@awaitEachGesture
                    val style = if (pen.hasStyle && pen != Pen.TEXT) vm.styleOf(pen) else null
                    when {
                        pen == Pen.INK -> {
                            vm.add(InkElement(AnnotateViewModel.newId(), OverlayOps.simplify(live.toList()), style!!.color, style.width), false)
                            live.clear()
                        }
                        pen == Pen.ERASER -> vm.commitDraft()
                        pen.shape != null -> {
                            if (moved) vm.add(ShapeElement(AnnotateViewModel.newId(), pen.shape!!, start, last, style!!.color, style.width), false)
                            live.clear()
                        }
                        pen.markup != null -> {
                            if (moved) markRects(vm.pageText, start, last, slop).takeIf { it.isNotEmpty() }?.let { vm.add(MarkupElement(AnnotateViewModel.newId(), pen.markup!!, it, style!!.color), false) }
                            live.clear()
                        }
                        !moved && pen == Pen.TEXT -> onPlace("text", start.x, start.y)
                        !moved && pen == Pen.NOTE -> onPlace("note", start.x.coerceIn(0f, size.width - NoteElement.SIZE), start.y.coerceIn(0f, size.height - NoteElement.SIZE))
                        pen == Pen.SELECT && !moved -> vm.selected = vm.elements.lastOrNull { OverlayOps.hit(it, start.x, start.y, slop, ::heightOf) }?.id
                        pen == Pen.SELECT -> vm.commitDraft()
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = view.rect(0)
            tiles.draw(this, VisiblePage(vm.page, r))
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                n.save()
                n.clipRect(r.left, r.top, r.right, r.bottom)
                n.translate(r.left, r.top)
                n.scale(view.scale, view.scale)
                for (e in vm.elements) OverlayRenderer.draw(n, e) { pictures[it.path] }
                if (live.isNotEmpty()) {
                    val s = vm.styleOf(if (vm.pen.hasStyle && vm.pen != Pen.TEXT) vm.pen else Pen.INK)
                    val shape = vm.pen.shape
                    val markup = vm.pen.markup
                    when {
                        shape != null -> OverlayRenderer.draw(n, ShapeElement("", shape, live.first(), live.last(), s.color, s.width)) { null }
                        markup != null -> markRects(vm.pageText, live.first(), live.last(), 10.dp.toPx() / view.scale).takeIf { it.isNotEmpty() }?.let { OverlayRenderer.draw(n, MarkupElement("", markup, it, s.color)) { null } }
                        else -> OverlayRenderer.draw(n, InkElement("", live.toList(), s.color, s.width)) { null }
                    }
                }
                n.restore()
            }
            vm.current?.let { e ->
                val b = OverlayOps.bounds(e, ::heightOf)
                val k = view.scale
                val o = Offset(r.left + b.left * k, r.top + b.top * k)
                val s = Size(b.width * k, b.height * k)
                rotate(OverlayOps.rotationOf(e), Offset(o.x + s.width / 2, o.y + s.height / 2)) {
                    drawRect(accent, o, s, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))))
                }
                val h = handles(e, size, k, 22.dp.toPx())
                fun dot(p: PointPt?, c: Color) = p?.let {
                    val q = Offset(r.left + it.x * k, r.top + it.y * k)
                    drawCircle(Color.White, 11.dp.toPx(), q)
                    drawCircle(c, 8.dp.toPx(), q)
                }
                dot(h.resize, accent)
                dot(h.rotate, Color(0xFFF79009))
            }
        }
    }
}

private class Handles(val resize: PointPt?, val rotate: PointPt?)

private fun handles(e: OverlayElement, page: SizePt, scale: Float, reach: Float): Handles {
    val b = OverlayOps.bounds(e, ::heightOf)
    val a = OverlayOps.rotationOf(e)
    fun at(x: Float, y: Float) = rotated(x, y, b.centerX, b.centerY, a)
    return when (e) {
        is ShapeElement -> Handles(e.end, null)
        is TextElement, is ImageElement -> {
            val gap = reach * 1.3f / scale
            // Keep the rotation handle on the page when the element touches the upper edge.
            val above = at(b.centerX, b.top - gap)
            Handles(at(b.right, b.bottom), if (above.y > 0 && above.x in 0f..page.width) above else at(b.centerX, b.bottom + gap))
        }
        else -> Handles(null, null)
    }
}

/** Lines of text between two points, or the dragged band on pages without text. */
internal fun markRects(t: PageText?, a: PointPt, b: PointPt, slop: Float): List<RectPt> {
    if (t != null && t.text.any { it.isLetterOrDigit() }) {
        val i = t.indexAt(a.x, a.y, slop * 2)
        val j = t.indexAt(b.x, b.y, slop * 6)
        return if (i < 0 || j < 0) emptyList() else t.lineRects(min(i, j)..max(i, j))
    }
    val r = RectPt.bounding(a, b)
    return if (r.width < 2f) emptyList() else listOf(if (r.height < 10f) RectPt(r.left, r.centerY - 7f, r.right, r.centerY + 7f) else r)
}

@Composable
private fun SignatureDialog(vm: AnnotateViewModel, onDone: () -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var active by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var keep by rememberSaveable { mutableStateOf(false) }
    var blue by rememberSaveable { mutableStateOf(true) }
    var savedOnes by remember { mutableStateOf(vm.signatures.list()) }
    val ink = if (blue) 0xFF17388F.toInt() else 0xFF101828.toInt()
    val width = with(LocalDensity.current) { 3.dp.toPx() }
    GlassDialog(
        onDone, title = { Text("Signature") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Box(
                    Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)).testTag("signature")
                        .semantics { contentDescription = "Area to draw your signature" }.pointerInput(Unit) {
                            awaitEachGesture {
                                val d = awaitFirstDown()
                                active = listOf(d.position)
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val c = e.changes.first()
                                    if (!c.pressed) break
                                    active = active + Offset(c.position.x.coerceIn(0f, this.size.width.toFloat()), c.position.y.coerceIn(0f, this.size.height.toFloat()))
                                    c.consume()
                                }
                                strokes += active
                                active = emptyList()
                            }
                        },
                    Alignment.Center,
                ) {
                    if (strokes.isEmpty() && active.isEmpty()) Text("Sign here", color = Color.Gray)
                    Canvas(Modifier.fillMaxSize()) {
                        drawIntoCanvas { c -> (strokes + listOf(active)).filter { it.isNotEmpty() }.forEach { s -> OverlayRenderer.draw(c.nativeCanvas, InkElement("", s.map { PointPt(it.x, it.y) }, ink, width)) { null } } }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    ChoiceChip("Blue", blue) { blue = true }
                    ChoiceChip("Black", !blue) { blue = false }
                    ChoiceChip("Clear", false, strokes.isNotEmpty()) { strokes.clear() }
                }
                ToggleRow("Keep for next time", keep, { keep = it }, "Stored only in this app on this device.")
                if (savedOnes.isNotEmpty()) {
                    Text("Saved signatures", style = MaterialTheme.typography.titleSmall)
                    for (f in savedOnes) Row(verticalAlignment = Alignment.CenterVertically) {
                        val b = remember(f) { runCatching { ImagePipeline.decode(f, 500) }.getOrNull() }
                        Canvas(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).clickable(onClickLabel = "Insert") { vm.addSaved(f); onDone() }.semantics { contentDescription = "Saved signature" }) {
                            b?.let {
                                val k = min(size.width / it.width, size.height / it.height)
                                drawImageFit(it, k)
                            }
                        }
                        ActionIcon(Ic.Delete, "Delete saved signature", { vm.signatures.delete(f); savedOnes = vm.signatures.list() })
                    }
                }
            }
        },
        confirmButton = { TextButton({ render(strokes, ink, width)?.let { vm.addSignature(it, keep) }; onDone() }, enabled = strokes.isNotEmpty()) { Text("Insert") } },
        dismissButton = { TextButton(onDone) { Text("Cancel") } },
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawImageFit(b: Bitmap, k: Float) {
    val w = b.width * k
    val h = b.height * k
    drawIntoCanvas { it.nativeCanvas.drawBitmap(b, null, android.graphics.RectF((size.width - w) / 2, (size.height - h) / 2, (size.width + w) / 2, (size.height + h) / 2), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) }
}

/** Transparent picture of the strokes, cropped to their outline and sharp enough for printing. */
private fun render(strokes: List<List<Offset>>, color: Int, width: Float): Bitmap? {
    val all = strokes.flatten()
    if (all.isEmpty()) return null
    val l = all.minOf { it.x } - width
    val t = all.minOf { it.y } - width
    val w = all.maxOf { it.x } + width - l
    val h = all.maxOf { it.y } + width - t
    val k = (1600f / max(w, h)).coerceAtMost(4f)
    val b = Bitmap.createBitmap((w * k).roundToInt().coerceAtLeast(1), (h * k).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    c.scale(k, k)
    c.translate(-l, -t)
    for (s in strokes) OverlayRenderer.draw(c, InkElement("", s.map { PointPt(it.x, it.y) }, color, width)) { null }
    return b
}
