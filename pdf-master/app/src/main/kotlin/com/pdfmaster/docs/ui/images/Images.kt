package com.pdfmaster.docs.ui.images

import com.pdfmaster.docs.ui.components.formWidth
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.CardMarks
import com.pdfmaster.core.domain.CardPlanner
import com.pdfmaster.core.domain.CardPreset
import com.pdfmaster.core.domain.CardSheetSettings
import com.pdfmaster.core.domain.HAlign
import com.pdfmaster.core.domain.ImageEdits
import com.pdfmaster.core.domain.ImageFilter
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.ImagePdfSettings
import com.pdfmaster.core.domain.ImagesState
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.LayoutException
import com.pdfmaster.core.domain.Margins
import com.pdfmaster.core.domain.Orientation
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.Placement
import com.pdfmaster.core.domain.ProjectKind
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.domain.ScaleMode
import com.pdfmaster.core.domain.SheetPlan
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.core.domain.Units
import com.pdfmaster.core.domain.VAlign
import com.pdfmaster.core.domain.normalizeRotation
import com.pdfmaster.core.engine.ImagePagePlan
import com.pdfmaster.core.engine.ImagePipeline
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.ui.EditedImage
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.Inbox
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ColorRow
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.LabeledAction
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.components.Workspace
import com.pdfmaster.docs.ui.editor.AutoSaver
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.tools.LanguagePanel
import com.pdfmaster.docs.ui.tools.LengthSlider
import com.pdfmaster.docs.ui.tools.PaperPicker
import com.pdfmaster.docs.ui.tools.SheetPreview
import com.pdfmaster.docs.ui.tools.ToolIntro
import com.pdfmaster.docs.ui.tools.label
import com.pdfmaster.docs.ui.tools.saveTab
import com.pdfmaster.docs.work.JobQueue
import com.pdfmaster.docs.work.NewJob
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Pictures of the image, scan and card tools. Everything is copied into a project folder first. */
@HiltViewModel
class ImagesViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val projects: ProjectStore,
    private val queue: JobQueue,
    private val inbox: Inbox,
    private val appScope: CoroutineScope,
) : ViewModel() {
    val tool: Tool = Tool.of(saved["tool"]) ?: Tool.IMAGES
    private val kind = when (tool) { Tool.SCAN -> ProjectKind.SCAN; Tool.CARDS -> ProjectKind.CARDS; else -> ProjectKind.IMAGES }
    /** True when the tool was opened without anything to work on. */
    val fresh: Boolean = saved.get<String>("project") == null && saved.get<Boolean>("incoming") != true
    val projectId: String = saved["project"] ?: saved["created"] ?: projects.newId().also { saved["created"] = it }
    var images by mutableStateOf<List<ImageItem>>(emptyList())
        private set
    var settings by mutableStateOf(ImagePdfSettings(paper = Region.current.paper, autoOrientation = tool == Tool.SCAN))
        private set
    var name by mutableStateOf((if (tool == Tool.SCAN) "Scan " else if (tool == Tool.CARDS) "Cards " else "Pictures ") + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
        private set
    /** Layout of the card tool; null until something was changed. */
    var cards by mutableStateOf<CardSheetSettings?>(null)
        private set
    var selected by mutableStateOf<String?>(null)
    var loading by mutableStateOf(0)
        private set
    var opening by mutableStateOf(false)
        private set
    var failure by mutableStateOf<UserMessage?>(null)
        private set
    var message by mutableStateOf<UserMessage?>(null)
    var busy by mutableStateOf(false)
        private set
    private val saver = AutoSaver(viewModelScope, { message = Errors.describe(it) }) { persist() }

    init {
        if (saved.get<String>("project") != null || saved.get<Boolean>("stored") == true) {
            opening = true
            viewModelScope.launch {
                try {
                    val s = projects.load(projectId, ImagesState.serializer())
                    images = s.images.filter { File(it.path).isFile }
                    if (images.size < s.images.size) message = UserMessage("Some pictures are missing", "${s.images.size - images.size} of ${s.images.size} pictures could not be found and were left out.")
                    settings = s.settings
                    cards = s.cards
                    name = s.outputName
                    selected = images.firstOrNull()?.id
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    failure = Errors.describe(e)
                }
                opening = false
            }
        } else if (saved.get<Boolean>("incoming") == true) {
            add(inbox.takeImages())
        }
    }

    private suspend fun persist() {
        projects.save(projectId, kind, name, images.size, ImagesState.serializer(), ImagesState(images, settings, name, cards))
        saved["stored"] = true
    }

    private fun changed() { if (images.isNotEmpty() || saved.get<Boolean>("stored") == true) saver.changed() }

    fun add(uris: List<Uri>, straighten: Boolean = tool == Tool.SCAN) {
        if (uris.isEmpty()) return
        loading += uris.size
        viewModelScope.launch {
            val bad = ArrayList<String>()
            for (u in uris) {
                try {
                    val i = projects.addImage(projectId, u)
                    append(if (straighten) scanned(i) else i)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: PdfMasterException) {
                    bad += e.detail ?: "a picture"
                } finally {
                    loading--
                }
            }
            // Every picture that failed is named; none is skipped silently.
            if (bad.isNotEmpty()) message = UserMessage("${bad.size} of ${uris.size} pictures couldn’t be added", bad.take(8).joinToString("\n") + if (bad.size > 8) "\nand ${bad.size - 8} more" else "")
        }
    }

    private suspend fun scanned(i: ImageItem): ImageItem = withContext(Dispatchers.Default) {
        val q = runCatching { ImagePipeline.detectDocument(File(i.path)) }.getOrNull()
        i.copy(edits = ImageEdits(quad = q, filter = ImageFilter.DOCUMENT))
    }

    fun newCapture(): File = projects.newImageFile(projectId)
    fun captured(f: File) {
        loading++
        viewModelScope.launch {
            try {
                append(scanned(withContext(Dispatchers.IO) { projects.describe(f, "Page ${images.size + 1}") }))
            } catch (e: PdfMasterException) {
                message = Errors.describe(e)
            } finally {
                loading--
            }
        }
    }

    private fun append(i: ImageItem) {
        images = images + i
        selected = i.id
        changed()
    }

    fun edit(id: String, e: ImageEdits) {
        images = images.map { if (it.id == id) it.copy(edits = e) else it }
        changed()
    }

    /** Applies colours and size, but not cropping, to every picture. */
    fun applyLook(e: ImageEdits) {
        images = images.map { it.copy(edits = it.edits.copy(filter = e.filter, brightness = e.brightness, contrast = e.contrast, saturation = e.saturation, scale = e.scale)) }
        changed()
    }

    fun rotate(id: String) = images.first { it.id == id }.let { edit(id, it.edits.copy(rotation = normalizeRotation(it.edits.rotation + 90))) }

    fun remove(id: String) {
        val i = images.indexOfFirst { it.id == id }
        images = images.filter { it.id != id }
        selected = images.getOrNull(i.coerceAtMost(images.lastIndex))?.id
        changed()
    }

    fun move(from: Int, to: Int) {
        if (from !in images.indices || to !in images.indices) return
        images = images.toMutableList().apply { add(to, removeAt(from)) }
        changed()
    }

    fun set(f: (ImagePdfSettings) -> ImagePdfSettings) { settings = f(settings); changed() }
    fun arrange(c: CardSheetSettings) { cards = c; changed() }
    fun rename(n: String) { name = n; changed() }

    fun export(spec: JobSpec, started: (String) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                saver.drop()
                persist()
                started(queue.submit(tool.name, listOf(NewJob(name, spec)), projectId))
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

/** Rough size of the finished PDF. Shown as an estimate only. */
fun estimateBytes(images: List<ImageItem>, s: ImagePdfSettings): Long = images.sumOf { i ->
    val (w, h) = i.editedSize()
    val scale = if (s.maxSide > 0) (s.maxSide.toDouble() / maxOf(w, h)).coerceAtMost(1.0) else 1.0
    val pixels = w.toDouble() * h * scale * scale
    val untouched = i.edits.isIdentity && scale == 1.0 && s.keepOriginalJpeg
    val encoded = pixels * 0.05 * 1.028.pow(s.quality - 20)
    (if (untouched) minOf(i.bytes.toDouble(), pixels) else encoded.coerceAtMost(i.bytes * 1.5)).toLong() + 1500
}

@Composable
fun rememberImagePickers(onPick: (List<Uri>) -> Unit): Pair<() -> Unit, () -> Unit> {
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(100)) { if (it.isNotEmpty()) onPick(it) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) onPick(it) }
    return { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } to { files.launch(arrayOf("image/*")) }
}

@Composable
private fun PictureStrip(vm: ImagesViewModel, onEdit: () -> Unit, onCamera: (() -> Unit)?, photos: () -> Unit, files: () -> Unit) {
    val list = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(list) { from, to -> vm.move(from.index, to.index) }
    SettingsCard("${vm.images.size} ${if (vm.images.size == 1) "picture" else "pictures"}" + if (vm.loading > 0) ", adding ${vm.loading} more…" else "") {
        LazyRow(Modifier.fillMaxWidth().testTag("pictures"), list, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            itemsIndexed(vm.images, key = { _, i -> i.id }) { n, i ->
                ReorderableItem(reorder, i.id) {
                    val on = i.id == vm.selected
                    Column(Modifier.width(84.dp).longPressDraggableHandle().clip(RoundedCornerShape(10.dp)).selectable(on) { vm.selected = i.id }) {
                        EditedImage(
                            i, Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(10.dp))
                                .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)), 320, fill = true,
                        )
                        Text("${n + 1}. ${i.name}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            val id = vm.selected
            LabeledAction(Ic.CropPdf, "Crop & edit", onEdit, id != null)
            LabeledAction(Ic.RotateRight, "Rotate", { vm.rotate(id!!) }, id != null)
            LabeledAction(Ic.Delete, "Remove", { vm.remove(id!!) }, id != null)
            if (onCamera != null) LabeledAction(Ic.CameraAdd, "Scan more", onCamera)
            LabeledAction(Ic.Picture, "Photos", photos)
            LabeledAction(Ic.FolderOpen, "Files", files)
        }
        Text("Hold a picture and drag it to change the order.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Empty, loading, failure and editing states shared by the picture tools. */
@Composable
private fun PictureGate(vm: ImagesViewModel, start: @Composable () -> Unit, content: @Composable (edit: () -> Unit) -> Unit) {
    val nav = LocalNavigator.current
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    val item = vm.images.firstOrNull { it.id == editing }
    when {
        vm.failure != null -> AppScaffold(vm.tool.title, nav::back) { p ->
            ErrorState(UserMessage("This project can’t be opened", vm.failure!!.body), Modifier.padding(p)) { PrimaryButton("Delete project", { vm.discard(); nav.back() }) }
        }
        vm.opening -> AppScaffold(vm.tool.title, nav::back) { p -> LoadingState("Opening project…", Modifier.padding(p)) }
        item != null -> ImageEditor(item, { vm.edit(item.id, it); editing = null }, { editing = null })
        vm.images.isEmpty() && vm.loading > 0 -> AppScaffold(vm.tool.title, nav::back) { p -> LoadingState("Adding pictures…", Modifier.padding(p)) }
        vm.images.isEmpty() -> start()
        else -> content { editing = vm.selected }
    }
}

@Composable
private fun PickPictures(vm: ImagesViewModel, photos: () -> Unit, files: () -> Unit, camera: (() -> Unit)? = null) {
    val nav = LocalNavigator.current
    AppScaffold(vm.tool.title, nav::back) { p ->
        Column(Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState()).padding(Space.l), Arrangement.spacedBy(Space.m)) {
            ToolIntro(vm.tool) {
                if (camera != null) PrimaryButton("Open camera", camera, icon = Ic.CameraAdd)
                if (camera == null) PrimaryButton("Choose photos", photos, icon = Ic.Picture) else SecondaryButton("Choose photos", photos, icon = Ic.Picture, onTint = true)
                SecondaryButton("Browse files", files, icon = Ic.FolderOpen, onTint = true)
            }
            Box(Modifier.formWidth()) { Notice("Choose one or many pictures. They stay on this device, and your originals are never changed.") }
        }
    }
}

private val languageList = ListSerializer(String.serializer())

@Composable
fun ImagesScreen(tool: ToolViewModel, vm: ImagesViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val scan = vm.tool == Tool.SCAN
    val (photos, files) = rememberImagePickers { vm.add(it) }
    var camera by rememberSaveable { mutableStateOf(scan && vm.fresh) }
    val langs = tool.form("ocrLanguages", languageList, listOf("eng"))
    var ocr by rememberSaveable { mutableStateOf(false) }
    if (camera) {
        ScannerCamera(vm, photos, onClose = { if (vm.images.isEmpty() && vm.loading == 0) nav.back() else { camera = false } })
        return
    }
    PictureGate(vm, { PickPictures(vm, photos, files, if (scan) ({ camera = true }) else null) }) { edit ->
        val s = vm.settings
        val error = remember(s, vm.images) { vm.images.firstNotNullOfOrNull { i -> try { ImagePagePlan.place(i, s); null } catch (e: PdfMasterException) { e.detail } } }
        AppScaffold(vm.tool.title, nav::back, "Saved automatically", bottomBar = {
            ExportBar(
                error ?: "${vm.images.size} ${if (vm.images.size == 1) "page" else "pages"}, about ${Sizes.format(estimateBytes(vm.images, s))}", "Create PDF",
                {
                    if (ocr) tool.remember("ocrLanguages", languageList, langs.value)
                    vm.export(JobSpec.ImagesToPdf(vm.images, s, vm.name, if (ocr) langs.value else emptyList()), nav::job)
                },
                error == null && vm.loading == 0 && vm.name.isNotBlank() && (!ocr || langs.value.isNotEmpty()), vm.busy,
            )
        }) { p ->
            Workspace(listOfNotNull(
                ToolTab(if (scan) "Pages" else "Pictures", Ic.Picture) { PictureStrip(vm, edit, if (scan) ({ camera = true }) else null, photos, files) },
                if (scan) ToolTab("Look", Ic.Wand) {
                    val look = vm.images.firstOrNull { it.id == vm.selected }?.edits ?: ImageEdits.NONE
                    ChoiceRow(listOf(ImageFilter.DOCUMENT, ImageFilter.NONE, ImageFilter.GRAYSCALE, ImageFilter.BLACK_WHITE), look.filter, { it.label }, { vm.applyLook(look.copy(filter = it)) })
                    Text("Applies to all pages. Use Edit for a single page.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else null,
                ToolTab("Paper", Ic.Paper) {
                    PaperPicker(s.paper ?: Region.current.paper, { p2 -> vm.set { it.copy(paper = p2) } }, true, s.paper == null, "Same as picture") { vm.set { it.copy(paper = null) } }
                    if (s.paper != null) ChoiceRow(listOf("Automatic", "Portrait", "Landscape"), if (s.autoOrientation) "Automatic" else s.orientation.label, { it }, { o ->
                        vm.set { it.copy(autoOrientation = o == "Automatic", orientation = if (o == "Landscape") Orientation.LANDSCAPE else Orientation.PORTRAIT) }
                    })
                },
                ToolTab("Layout", Ic.Margins) {
                    LengthSlider("Margins", s.margins.left, 50f) { v -> vm.set { it.copy(margins = Margins.all(v)) } }
                    if (s.paper != null) {
                        ChoiceRow(ScaleMode.entries, s.scaleMode, { it.label }, { m -> vm.set { it.copy(scaleMode = m) } })
                        if (s.scaleMode == ScaleMode.FILL) Text("Fills the page and crops what doesn’t fit.", style = MaterialTheme.typography.bodySmall)
                        ChoiceRow(HAlign.entries, s.hAlign, { it.label }, { a -> vm.set { it.copy(hAlign = a) } })
                        ChoiceRow(VAlign.entries, s.vAlign, { when (it) { VAlign.TOP -> "Top"; VAlign.CENTER -> "Middle"; VAlign.BOTTOM -> "Bottom" } }, { a -> vm.set { it.copy(vAlign = a) } })
                    }
                    Text("Background", style = MaterialTheme.typography.bodyMedium)
                    ColorRow(s.background, { c -> vm.set { it.copy(background = c) } })
                },
                ToolTab("Quality", Ic.Quality) {
                    SliderRow("Picture quality", s.quality.toFloat(), 20f..100f, { q -> vm.set { it.copy(quality = q.roundToInt(), keepOriginalJpeg = q.roundToInt() >= 85) } }, { "${it.roundToInt()}%" })
                    val sides = listOf(0, 3000, 2000, 1400, 1000)
                    ChoiceRow(sides, s.maxSide, { if (it == 0) "Full resolution" else "$it px" }, { v -> vm.set { it.copy(maxSide = v) } })
                    if (s.keepOriginalJpeg) Text("JPG photos you didn’t edit are embedded without any loss of quality. Location and camera data are removed.", style = MaterialTheme.typography.bodySmall)
                },
                if (scan) ToolTab("Text", Ic.Ocr) {
                    ToggleRow("Recognize text on the pages", ocr, { ocr = it }, "Lets you search and copy the text in the PDF.")
                    if (ocr) LanguagePanel(langs.value, { langs.value = it }, tool)
                } else null,
                saveTab(vm.name, vm::rename),
            ), Modifier.padding(p).consumeWindowInsets(p)) {
                if (error != null) EmptyState(vm.tool.icon, "No preview", error) else {
                    val pager = rememberPagerState { vm.images.size }
                    val at = vm.images.indexOfFirst { it.id == vm.selected }
                    LaunchedEffect(at) { if (at >= 0 && at != pager.currentPage) pager.scrollToPage(at) }
                    LaunchedEffect(pager.settledPage) { vm.images.getOrNull(pager.settledPage)?.let { vm.selected = it.id } }
                    PreviewPager(vm.images.size, { ImagePagePlan.place(vm.images[it], s).first.run { width / height } }, { "Page ${it + 1} of ${vm.images.size}" }, pager) { i ->
                        val (page, content, clip) = ImagePagePlan.place(vm.images[i], s)
                        SheetPreview(SheetPlan(page, listOf(clip), listOf(Placement(i, clip, content, 0, true)), clip), s.background, emptyList(), null) { n, _ ->
                            EditedImage(vm.images[n], Modifier.fillMaxSize(), 1080, fill = true)
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------- ID cards and photos

@Composable
fun CardsScreen(tool: ToolViewModel, vm: ImagesViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val (photos, files) = rememberImagePickers { vm.add(it) }
    val form = tool.form("cards", CardSheetSettings.serializer(), CardSheetSettings(paper = Region.current.paper))
    val s = vm.cards ?: form.value
    fun change(n: CardSheetSettings) {
        form.value = n
        vm.arrange(n)
    }
    var shrunk by rememberSaveable { mutableStateOf<Int?>(null) }
    PictureGate(vm, { PickPictures(vm, photos, files) }) { edit ->
        val sizes = vm.images.map { it.editedSize().let { (w, h) -> SizePt(w.toFloat(), h.toFloat()) } }
        val (plan, error) = remember(s, sizes) { try { CardPlanner.plan(sizes, s) to null } catch (e: LayoutException) { emptyList<SheetPlan>() to e.message } }
        fun resize(w: Float, h: Float) {
            shrunk = null
            val n = s.copy(cardWidth = w, cardHeight = h)
            change(if (CardPlanner.fits(n)) n else CardPlanner.capacity(n).let { (r, c) -> n.copy(rows = r.coerceIn(1, maxOf(1, s.rows)), columns = c.coerceIn(1, maxOf(1, s.columns))) })
        }
        AppScaffold(vm.tool.title, nav::back, bottomBar = {
            ExportBar(error ?: "${plan.sumOf { it.placements.size }} on ${plan.size} ${if (plan.size == 1) "sheet" else "sheets"}. Print at 100%.", "Create PDF", {
                tool.remember("cards", CardSheetSettings.serializer(), s)
                vm.export(JobSpec.Cards(vm.images, s, vm.name), nav::job)
            }, plan.isNotEmpty() && vm.loading == 0 && vm.name.isNotBlank(), vm.busy)
        }) { p ->
            Workspace(listOf(
                ToolTab("Pictures", Ic.Picture) { PictureStrip(vm, edit, null, photos, files) },
                ToolTab("Size", Ic.IdCard) {
                    val current = CardPreset.ALL.firstOrNull { kotlin.math.abs(Units.mmToPt(it.widthMm) - s.cardWidth) < 0.2f && kotlin.math.abs(Units.mmToPt(it.heightMm) - s.cardHeight) < 0.2f }
                    ChoiceRow(CardPreset.ALL, current, { it.label }, { c -> resize(Units.mmToPt(c.widthMm), Units.mmToPt(c.heightMm)) })
                    val region = Region.current
                    var w by rememberSaveable(s.cardWidth) { mutableStateOf(region.number(s.cardWidth)) }
                    var h by rememberSaveable(s.cardHeight) { mutableStateOf(region.number(s.cardHeight)) }
                    val (min, max) = Units.mmToPt(5f) to Units.mmToPt(400f)
                    val range = "${region.number(min)}–${region.text(max)}"
                    fun parse(t: String) = region.parse(t, min, max)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                        AppTextField(w, { w = it }, "Width", Modifier.weight(1f), number = true, suffix = region.unit, error = if (parse(w) == null) range else null)
                        AppTextField(h, { h = it }, "Height", Modifier.weight(1f), number = true, suffix = region.unit, error = if (parse(h) == null) range else null)
                    }
                    val nw = parse(w)
                    val nh = parse(h)
                    if (nw != null && nh != null && (w != region.number(s.cardWidth) || h != region.number(s.cardHeight))) SecondaryButton("Use ${region.text(nw, nh)}", { resize(nw, nh) })
                    SecondaryButton("Swap width and height", { resize(s.cardHeight, s.cardWidth) })
                    ChoiceRow(listOf(ScaleMode.FILL, ScaleMode.FIT), s.scaleMode, { if (it == ScaleMode.FILL) "Fill, crop the edges" else "Show completely" }, { m -> change(s.copy(scaleMode = m)) })
                },
                ToolTab("Grid", Ic.Nup) {
                    ChoiceRow(CardPlanner.PRESET_COUNTS, CardPlanner.PRESET_COUNTS.firstOrNull { it == s.perSheet }, { "$it" }, { n ->
                        val r = CardPlanner.preset(n, s)
                        change(r.settings)
                        shrunk = if (r.scale < 0.999f) (r.scale * 100).roundToInt() else null
                    })
                    shrunk?.let { Notice("$it % of the chosen size: ${s.perSheet} pictures don’t fit at full size. Use fewer, or larger paper, if the size matters.", warning = true) }
                    val (maxR, maxC) = CardPlanner.capacity(s)
                    if (maxR > 1) SliderRow("Rows", s.rows.toFloat(), 1f..maxR.toFloat(), { v -> change(s.copy(rows = v.roundToInt())) }, { "${it.roundToInt()}" }, (maxR - 2).coerceAtLeast(0))
                    if (maxC > 1) SliderRow("Columns", s.columns.toFloat(), 1f..maxC.toFloat(), { v -> change(s.copy(columns = v.roundToInt())) }, { "${it.roundToInt()}" }, (maxC - 2).coerceAtLeast(0))
                    ToggleRow("Repeat the pictures until the sheet is full", s.repeatToFill, { v -> change(s.copy(repeatToFill = v)) }, "Useful for passport photos.")
                },
                ToolTab("Paper", Ic.Paper) {
                    PaperPicker(s.paper, { v -> change(s.copy(paper = v)) })
                    ChoiceRow(Orientation.entries, s.orientation, { it.label }, { o -> if (o != s.orientation) change(s.copy(orientation = o, rows = s.columns, columns = s.rows)) })
                },
                ToolTab("Cutting", Ic.Scissors) {
                    LengthSlider("Horizontal gap", s.gapX, 20f) { v -> change(s.copy(gapX = v)) }
                    LengthSlider("Vertical gap", s.gapY, 20f) { v -> change(s.copy(gapY = v)) }
                    LengthSlider("Page margin", s.margin, 30f) { v -> change(s.copy(margin = v)) }
                    ChoiceRow(CardMarks.entries, s.marks, { when (it) { CardMarks.NONE -> "No marks"; CardMarks.CUT_LINES -> "Cut lines"; CardMarks.CROP_MARKS -> "Crop marks" } }, { m -> change(s.copy(marks = m)) })
                },
                saveTab(vm.name, vm::rename),
            ), Modifier.padding(p).consumeWindowInsets(p)) {
                if (plan.isEmpty()) EmptyState(vm.tool.icon, "No preview", error ?: "Add a picture.")
                else PreviewPager(plan.size, { plan[it].size.run { width / height } }, { "Sheet ${it + 1} of ${plan.size}" }, rememberPagerState { plan.size }) { i ->
                    val pl = plan.getOrNull(i) ?: return@PreviewPager
                    Box(Modifier.fillMaxSize()) {
                        SheetPreview(pl, 0xFFFFFFFF.toInt(), emptyList(), null) { n, _ -> vm.images.getOrNull(n)?.let { EditedImage(it, Modifier.fillMaxSize(), 720, fill = true) } }
                        CardMarksPreview(pl, s.marks)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardMarksPreview(plan: SheetPlan, marks: CardMarks) {
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / plan.size.width
        for (l in CardPlanner.marks(plan, marks)) drawLine(
            Color(0xFF667085), Offset(l.x1 * k, l.y1 * k), Offset(l.x2 * k, l.y2 * k), 1.2f,
        )
    }
}
