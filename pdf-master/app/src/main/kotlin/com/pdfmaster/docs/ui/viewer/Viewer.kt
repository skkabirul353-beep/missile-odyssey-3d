package com.pdfmaster.docs.ui.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Toc
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.PageRanges
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.engine.OutlineEntry
import com.pdfmaster.core.engine.PageText
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.PageTiles
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.VisiblePage
import com.pdfmaster.docs.ui.bucket
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.LabeledAction
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.RectPt
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Fit { WIDTH, PAGE, ACTUAL }

/** Layout and camera of the viewer. Document coordinates are points; [scale] is pixels per point. */
@Stable
class Viewport(val sizes: List<SizePt>, horizontal: Boolean) {
    var horizontal by mutableStateOf(horizontal)
        private set
    var size by mutableStateOf(IntSize.Zero)
        private set
    var scale by mutableFloatStateOf(0f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    private var starts = FloatArray(0)
    private var extent = Size.Zero
    private val maxW = sizes.maxOfOrNull { it.width } ?: 1f
    private val maxH = sizes.maxOfOrNull { it.height } ?: 1f
    private var density = 1f
    private var pendingPage = 0
    private var pendingFraction = 0f

    init { layout() }

    private fun layout() {
        var at = GAP
        starts = FloatArray(sizes.size) { i -> at.also { at += (if (horizontal) sizes[i].width else sizes[i].height) + GAP } }
        extent = if (horizontal) Size(at, maxH) else Size(maxW, at)
    }

    fun resize(s: IntSize, d: Density) {
        if (s == size || s == IntSize.Zero) return
        density = d.density
        val first = size == IntSize.Zero
        val page = if (first) pendingPage else currentPage
        // Keep the zoom relative to the page width when the device is turned.
        val relative = if (first) 1f else scale / widthScale()
        size = s
        scale = if (horizontal && first) pageScale() else (widthScale() * relative).coerceIn(minScale(), maxScale())
        goTo(page)
        if (first && pendingFraction > 0f) offset = clamp(offset.copy(y = offset.y - sizes[page].height * scale * pendingFraction))
    }

    private fun widthScale() = size.width / (if (horizontal) sizes[currentPage].width else maxW)
    private fun pageScale(p: Int = currentPage) = sizes.getOrNull(p)?.let { min(size.width / it.width, size.height / it.height) * 0.98f } ?: 1f
    private fun minScale() = min(widthScale(), pageScale()) * 0.5f
    private fun maxScale() = max(widthScale() * 8f, density * 160f / 72f * 4f)

    fun restore(page: Int) { pendingPage = page.coerceIn(0, max(0, sizes.size - 1)) }

    fun rect(i: Int): Rect {
        val w = sizes[i].width
        val h = sizes[i].height
        val l = if (horizontal) starts[i] else (maxW - w) / 2
        val t = if (horizontal) (maxH - h) / 2 else starts[i]
        return Rect(offset.x + l * scale, offset.y + t * scale, offset.x + (l + w) * scale, offset.y + (t + h) * scale)
    }

    private fun indexAt(pos: Float): Int {
        var lo = 0
        var hi = starts.size - 1
        while (lo < hi) {
            val m = (lo + hi + 1) / 2
            if (starts[m] <= pos) lo = m else hi = m - 1
        }
        return lo
    }

    val visible: List<VisiblePage>
        get() {
            if (size == IntSize.Zero || sizes.isEmpty() || scale <= 0f) return emptyList()
            val from = if (horizontal) -offset.x / scale else -offset.y / scale
            val to = from + (if (horizontal) size.width else size.height) / scale
            return (indexAt(from)..indexAt(to)).map { VisiblePage(it, rect(it)) }
                .filter { it.rect.overlaps(Rect(0f, 0f, size.width.toFloat(), size.height.toFloat())) }
        }

    val currentPage: Int
        get() = if (size == IntSize.Zero || scale <= 0f) pendingPage else
            indexAt(if (horizontal) (size.width / 2f - offset.x) / scale else (size.height * 0.4f - offset.y) / scale)

    private fun clamp(o: Offset, s: Float = scale): Offset {
        val w = extent.width * s
        val h = extent.height * s
        return Offset(
            if (w <= size.width) (size.width - w) / 2 else o.x.coerceIn(size.width - w, 0f),
            if (h <= size.height) (size.height - h) / 2 else o.y.coerceIn(size.height - h, 0f),
        )
    }

    fun pan(d: Offset): Offset {
        val before = offset
        offset = clamp(offset + d)
        return offset - before
    }

    fun zoom(factor: Float, center: Offset) {
        val s = (scale * factor).coerceIn(minScale(), maxScale())
        offset = clamp(center - (center - offset) * (s / scale), s)
        scale = s
    }

    fun goTo(page: Int, y: Float = 0f) {
        if (size == IntSize.Zero) { restore(page); return }
        val p = page.coerceIn(0, max(0, sizes.size - 1))
        offset = clamp(
            if (horizontal) Offset(-(starts[p] + sizes[p].width / 2) * scale + size.width / 2f, -((maxH - sizes[p].height) / 2 + y) * scale + if (y > 0) size.height / 3f else 0f)
            else Offset(offset.x, -(starts[p] + y) * scale + if (y > 0) size.height / 3f else GAP * scale),
        )
    }

    fun fit(f: Fit) {
        val p = currentPage
        scale = when (f) {
            Fit.WIDTH -> size.width / sizes[p].width
            Fit.PAGE -> pageScale(p)
            // One point is 1/72 inch on paper; the screen's density tells how many pixels that is.
            Fit.ACTUAL -> density * 160f / 72f
        }.coerceIn(0.01f, maxScale())
        offset = Offset((size.width - sizes[p].width * scale) / 2 - (if (horizontal) starts[p] else (maxW - sizes[p].width) / 2) * scale, offset.y)
        goTo(p)
    }

    fun flip(h: Boolean) {
        if (h == horizontal) return
        val p = currentPage
        horizontal = h
        layout()
        fit(if (h) Fit.PAGE else Fit.WIDTH)
        goTo(p)
    }

    val isZoomedOut: Boolean get() = scale <= widthScale() * 1.05f
    fun fitScale() = widthScale()
    /** In horizontal reading the nearest page is centred when a page fits on the screen. */
    fun snapTarget(velocity: Float): Int? {
        if (!horizontal) return null
        val p = currentPage
        if (sizes[p].width * scale > size.width * 1.02f) return null
        val center = rect(p).center.x
        return when {
            velocity < -600 && center < size.width * 0.75f && center <= size.width / 2f + 2 -> p + 1
            velocity > 600 && center >= size.width / 2f - 2 -> p - 1
            else -> p
        }.coerceIn(0, sizes.size - 1)
    }

    /** Page and position in points for a touch. */
    fun hit(o: Offset): Triple<Int, Float, Float>? = visible.firstOrNull { it.rect.contains(o) }?.let { Triple(it.page, (o.x - it.rect.left) / scale, (o.y - it.rect.top) / scale) }

    private companion object { const val GAP = 8f }
}

data class Hit(val page: Int, val range: IntRange)
data class Selection(val page: Int, val text: PageText, val start: Int, val end: Int) {
    val range get() = min(start, end)..max(start, end)
}

@HiltViewModel
class ViewerViewModel @Inject constructor(private val saved: SavedStateHandle, private val documents: DocumentRepository, private val sessions: PdfSessions) : ViewModel() {
    private val docId: String = saved["doc"]!!
    var doc by mutableStateOf<WorkingDoc?>(null)
        private set
    var view by mutableStateOf<Viewport?>(null)
        private set
    var password by mutableStateOf<String?>(null)
        private set
    var askPassword by mutableStateOf(false)
        private set
    var failure by mutableStateOf<UserMessage?>(null)
        private set
    var outline by mutableStateOf<List<OutlineEntry>>(emptyList())
        private set
    var hits by mutableStateOf<List<Hit>>(emptyList())
        private set
    var hitIndex by mutableStateOf(-1)
        private set
    var searched by mutableStateOf(0)
        private set
    var searching by mutableStateOf(false)
        private set
    private val texts = object : LinkedHashMap<Int, PageText>(16, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Int, PageText>?) = size > 12
    }
    var selection by mutableStateOf<Selection?>(null)
    private var search: Job? = null

    init { open(null) }

    fun open(pw: String?) {
        failure = null
        askPassword = false
        viewModelScope.launch {
            try {
                val d = documents.prepare(docId, pw)
                val sizes = sessions.sizes(d.file)
                if (sizes.isEmpty()) throw PdfMasterException(ErrorCode.EMPTY_FILE)
                view = Viewport(sizes, saved["horizontal"] ?: false).apply { restore(saved["page"] ?: 0) }
                doc = d
                outline = runCatching { sessions.use(d.file) { it.outline() } }.getOrDefault(emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                when ((e as? PdfMasterException)?.code) {
                    ErrorCode.PASSWORD_REQUIRED -> { password = null; askPassword = true }
                    ErrorCode.WRONG_PASSWORD -> { password = "Wrong password. Try again."; askPassword = true }
                    else -> failure = Errors.describe(e)
                }
            }
        }
    }

    fun keep(page: Int, horizontal: Boolean) {
        saved["page"] = page
        saved["horizontal"] = horizontal
    }

    suspend fun text(page: Int): PageText? {
        texts[page]?.let { return it }
        val f = doc?.file ?: return null
        return runCatching { sessions.use(f) { it.text(page) } }.getOrNull()?.also { texts[page] = it }
    }

    /** Searches from the current page onwards and shows results while it is still running. */
    fun find(query: String, from: Int) {
        search?.cancel()
        hits = emptyList()
        hitIndex = -1
        searched = 0
        val f = doc?.file ?: return
        val q = query.trim()
        if (q.isEmpty()) { searching = false; return }
        searching = true
        search = viewModelScope.launch {
            delay(250)
            val n = view?.sizes?.size ?: 0
            for (k in 0 until n) {
                val p = (from + k) % n
                val t = runCatching { sessions.use(f) { it.plainText(p) } }.getOrDefault("")
                var i = t.indexOf(q, ignoreCase = true)
                val found = ArrayList<Hit>()
                while (i >= 0 && found.size < 500) {
                    found += Hit(p, i until i + q.length)
                    i = t.indexOf(q, i + q.length, ignoreCase = true)
                }
                searched = k + 1
                if (found.isNotEmpty()) {
                    val current = hits.getOrNull(hitIndex)
                    hits = (hits + found).sortedWith(compareBy({ it.page }, { it.range.first }))
                    hitIndex = if (current == null) hits.indexOf(found[0]).also { show(hits[it]) } else hits.indexOf(current)
                }
                if (hits.size > 5000) break
            }
            searching = false
        }
    }

    fun step(d: Int) {
        if (hits.isEmpty()) return
        hitIndex = (hitIndex + d + hits.size) % hits.size
        show(hits[hitIndex])
    }

    private fun show(h: Hit) {
        viewModelScope.launch {
            val y = text(h.page)?.lineRects(h.range)?.firstOrNull()?.top ?: 0f
            view?.goTo(h.page, max(0.1f, y))
        }
    }

    fun endSearch() {
        search?.cancel()
        searching = false
        hits = emptyList()
        hitIndex = -1
    }

    fun selectWord(page: Int, x: Float, y: Float, slop: Float) {
        viewModelScope.launch {
            val t = text(page) ?: return@launch
            val i = t.indexAt(x, y, slop)
            selection = if (i < 0) null else t.wordAt(i).let { Selection(page, t, it.first, it.last) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(vm: ViewerViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val doc = vm.doc
    val view = vm.view
    if (vm.askPassword) {
        AppScaffold("Protected document", nav::back) { p -> Box(Modifier.padding(p)) }
        PasswordDialog("Enter password", "This document is protected. The password stays on this device and isn’t stored.", vm.password, vm::open, nav::back)
        return
    }
    vm.failure?.let { f ->
        AppScaffold("PDF Master", nav::back) { p -> ErrorState(f, Modifier.padding(p)) { PrimaryButton("Back", nav::back) } }
        return
    }
    if (doc == null || view == null) {
        AppScaffold("", nav::back) { p -> LoadingState("Opening document…", Modifier.padding(p)) }
        return
    }
    val context = LocalContext.current
    var full by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    val page = view.currentPage
    LaunchedEffect(page, view.horizontal) { vm.keep(page, view.horizontal) }
    FullscreenEffect(full)
    BackHandler(full) { full = false }
    BackHandler(vm.selection != null) { vm.selection = null }
    BackHandler(searchOpen) { searchOpen = false; vm.endSearch() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.extra.canvas)) {
        AnimatedVisibility(!full) {
            if (searchOpen) SearchBar(vm, view) { searchOpen = false; vm.endSearch() }
            else AppBar(doc.name, nav::back) {
                ActionIcon(Icons.Rounded.Search, "Search", { searchOpen = true })
                ActionIcon(Icons.Rounded.Share, "Share", { nav.share(listOf(doc.docId)) })
                Box {
                    ActionIcon(Icons.Rounded.MoreVert, "More", { menu = true })
                    DropdownMenu(menu, { menu = false }) {
                        @Composable
                        fun item(t: String, icon: androidx.compose.ui.graphics.vector.ImageVector, f: () -> Unit) =
                            DropdownMenuItem({ Text(t) }, { menu = false; f() }, leadingIcon = { Icon(icon, null) })
                        item("Fit width", Icons.Rounded.SwapHoriz) { view.fit(Fit.WIDTH) }
                        item("Fit page", Icons.Rounded.FitScreen) { view.fit(Fit.PAGE) }
                        item("Actual size", Icons.Rounded.Fullscreen) { view.fit(Fit.ACTUAL) }
                        item(if (view.horizontal) "Scroll vertically" else "Read page by page", if (view.horizontal) Icons.Rounded.SwapVert else Icons.Rounded.SwapHoriz) { view.flip(!view.horizontal) }
                        item("Full screen", Icons.Rounded.Fullscreen) { full = true }
                        item("Go to page", Icons.Rounded.KeyboardArrowDown) { sheet = "goto" }
                        if (vm.outline.isNotEmpty()) item("Contents", Icons.AutoMirrored.Rounded.Toc) { sheet = "toc" }
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PageArea(vm, doc, view) { full = !full }
            Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = Space.m), RoundedCornerShape(50), MaterialTheme.colorScheme.inverseSurface.copy(alpha = .85f)) {
                Text("${page + 1} / ${view.sizes.size}", Modifier.clickable { sheet = "goto" }.padding(horizontal = 14.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
            }
            vm.selection?.let { s ->
                Surface(Modifier.align(Alignment.TopCenter).padding(Space.m), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.inverseSurface, shadowElevation = 6.dp) {
                    Row(Modifier.padding(start = Space.l), verticalAlignment = Alignment.CenterVertically) {
                        Text("${s.range.last - s.range.first + 1} characters", color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
                        if (doc.permissions.extract) ActionIcon(Icons.Rounded.ContentCopy, "Copy text", {
                            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Text", s.text.text.substring(s.range).replace("\r\n", "\n")))
                            vm.selection = null
                        }, tint = MaterialTheme.colorScheme.inverseOnSurface) else Text("  Copying isn’t allowed by the author", color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.labelSmall)
                        ActionIcon(Icons.Rounded.Close, "End selection", { vm.selection = null }, tint = MaterialTheme.colorScheme.inverseOnSurface)
                    }
                }
            }
        }
        AnimatedVisibility(!full) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Space.s), Arrangement.SpaceAround) {
                    LabeledAction(Icons.Rounded.GridView, "Pages", { sheet = "pages" })
                    LabeledAction(Icons.Rounded.Draw, "Annotate", { nav.tool(Tool.ANNOTATE, doc.docId) })
                    LabeledAction(Icons.Rounded.Dashboard, "Organize", { nav.tool(Tool.ORGANIZE, doc.docId) })
                    LabeledAction(Icons.Rounded.MoreVert, "All tools", { sheet = "tools" })
                }
            }
        }
    }
    when (sheet) {
        "goto" -> TextDialog("Go to page", "Page", "", "Go", { view.goTo(it.toInt() - 1); sheet = "" }, { sheet = "" }, number = true, validate = { t ->
            if (t.toIntOrNull()?.let { it in 1..view.sizes.size } == true) null else "Enter a number from 1 to ${view.sizes.size}"
        })
        "pages" -> ModalBottomSheet({ sheet = "" }) {
            val grid = rememberLazyGridState(page)
            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxWidth(), grid, PaddingValues(Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                items(view.sizes.size) { i ->
                    Column(Modifier.clickable { view.goTo(i); sheet = "" }, horizontalAlignment = Alignment.CenterHorizontally) {
                        PageImage(doc.file, i, Modifier.fillMaxWidth().aspectRatio(view.sizes[i].run { width / height }.coerceIn(.3f, 3f)).border(if (i == page) 3.dp else 1.dp, if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                        Text("${i + 1}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        "toc" -> ModalBottomSheet({ sheet = "" }) {
            LazyColumn(Modifier.padding(bottom = Space.xl)) {
                items(vm.outline) { o ->
                    Row(Modifier.fillMaxWidth().heightIn(min = Space.touch).clickable(o.page >= 0) { view.goTo(o.page); sheet = "" }.padding(start = Space.l + Space.l * o.depth.coerceAtMost(5), end = Space.l), verticalAlignment = Alignment.CenterVertically) {
                        Text(o.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (o.page >= 0) Text("${o.page + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        "tools" -> ModalBottomSheet({ sheet = "" }) {
            LazyColumn(Modifier.padding(bottom = Space.xl)) {
                items(Tool.entries.filter { it.takesPdf } + listOf(Tool.MERGE)) { t ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { sheet = ""; nav.tool(t, doc.docId) }.padding(horizontal = Space.l), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
                        Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            Text(t.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit) = androidx.compose.material3.TopAppBar(
    { Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
    navigationIcon = { ActionIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }, actions = { actions() },
    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
)

@Composable
private fun SearchBar(vm: ViewerViewModel, view: Viewport, onClose: () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AppBar("", onClose) {
        TextField(
            q, { q = it; vm.find(it, view.currentPage) }, Modifier.weightCompat().focusRequester(focus).testTag("search"), placeholder = { Text("Search in document") }, singleLine = true,
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
            supportingText = {
                Text(when {
                    q.isBlank() -> " "
                    vm.hits.isNotEmpty() -> "${vm.hitIndex + 1} of ${vm.hits.size}" + if (vm.searching) ", searching…" else ""
                    vm.searching -> "Searching, ${vm.searched} of ${view.sizes.size} pages"
                    else -> "Nothing found. Scanned pages need “Searchable PDF” first."
                })
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vm.step(1) }),
        )
        ActionIcon(Icons.Rounded.KeyboardArrowUp, "Previous result", { vm.step(-1) }, vm.hits.isNotEmpty())
        ActionIcon(Icons.Rounded.KeyboardArrowDown, "Next result", { vm.step(1) }, vm.hits.isNotEmpty())
    }
}

private fun Modifier.weightCompat() = widthIn(min = 120.dp, max = 280.dp)

@Composable
private fun FullscreenEffect(on: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(on) {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            c.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
private fun PageArea(vm: ViewerViewModel, doc: WorkingDoc, view: Viewport, onTap: () -> Unit) {
    val pdf = LocalPdf.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tiles = remember(doc.file) { PageTiles(pdf, doc.file) }
    val hitRects = remember { androidx.compose.runtime.mutableStateMapOf<Int, List<Pair<Hit, List<RectPt>>>>() }
    var motion by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(tiles, view) {
        snapshotFlow { Triple(view.visible, view.size, view.scale) }.collectLatest { (v, s, _) ->
            if (v.isEmpty()) return@collectLatest
            val width = bucket((view.fitScale() * view.sizes[v[0].page].width).roundToInt().coerceAtMost(1080))
            tiles.load(v, listOf(v.last().page + 1, v.first().page - 1).filter { it in view.sizes.indices }, s, width)
        }
    }
    LaunchedEffect(vm.hits, view) {
        hitRects.clear()
        snapshotFlow { view.visible.map { it.page } }.collectLatest { pages ->
            for (p in pages) if (p !in hitRects) {
                val l = vm.hits.filter { it.page == p }
                if (l.isNotEmpty()) vm.text(p)?.let { t -> hitRects[p] = l.map { it to t.lineRects(it.range) } }
            }
        }
    }

    fun animateZoom(target: Float, center: Offset) {
        motion?.cancel()
        motion = scope.launch {
            val from = view.scale
            animate(0f, 1f) { t, _ -> view.zoom((from + (target - from) * t) / view.scale, center) }
        }
    }

    Box(
        Modifier.fillMaxSize().clipToBounds().testTag("viewer").onSizeChanged { view.resize(it, density) }
            .semantics {
                contentDescription = "Page ${view.currentPage + 1} of ${view.sizes.size}"
                customActions = listOf(
                    CustomAccessibilityAction("Next page") { view.goTo(view.currentPage + 1); true },
                    CustomAccessibilityAction("Previous page") { view.goTo(view.currentPage - 1); true },
                )
            }
            .pointerInput(view) {
                detectTapGestures(
                    onPress = { motion?.cancel() },
                    onDoubleTap = { o -> animateZoom(if (view.isZoomedOut) view.fitScale() * 2.5f else view.fitScale(), o) },
                    onLongPress = { o -> view.hit(o)?.let { (p, x, y) -> vm.selectWord(p, x, y, 24.dp.toPx() / view.scale) } },
                    onTap = { if (vm.selection != null) vm.selection = null else onTap() },
                )
            }
            .pointerInput(view) {
                val decay = splineBasedDecay<Offset>(this)
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    var moved = Offset.Zero
                    var active = false
                    var zoomed = false
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.changes.any { it.isConsumed }) break
                        val pan = e.calculatePan()
                        val zoom = e.calculateZoom()
                        moved += pan
                        if (!active && (moved.getDistance() > viewConfiguration.touchSlop || e.changes.count { it.pressed } > 1)) active = true
                        if (active) {
                            if (zoom != 1f) { view.zoom(zoom, e.calculateCentroid(false).takeIf { it != Offset.Unspecified } ?: e.changes[0].position); zoomed = true }
                            view.pan(pan)
                            if (e.changes.count { it.pressed } == 1) tracker.addPointerInputChange(e.changes.first { it.pressed })
                            e.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                        if (e.changes.none { it.pressed }) break
                    }
                    if (active) {
                        val v = tracker.calculateVelocity()
                        motion = scope.launch {
                            val snap = view.snapTarget(v.x)
                            if (snap != null) {
                                val start = view.offset.x
                                view.goTo(snap)
                                val end = view.offset.x
                                view.pan(Offset(start - end, 0f))
                                var last = view.offset.x
                                animate(last, end) { x, _ -> view.pan(Offset(x - last, 0f)); last = x }
                            } else if (!zoomed && (abs(v.x) > 50 || abs(v.y) > 50)) {
                                var last = Offset.Zero
                                AnimationState(Offset.VectorConverter, Offset.Zero, Offset(v.x, v.y)).animateDecay(decay) {
                                    val d = value - last
                                    last = value
                                    if (view.pan(d) == Offset.Zero && d != Offset.Zero) cancelAnimation()
                                }
                            }
                        }
                    }
                }
            },
    ) {
        val mark = MaterialTheme.colorScheme.tertiary
        val select = MaterialTheme.colorScheme.secondary
        Canvas(Modifier.fillMaxSize()) {
            for (v in view.visible) {
                tiles.draw(this, v)
                fun box(r: RectPt, c: Color) = drawRect(c, Offset(v.rect.left + r.left * view.scale, v.rect.top + r.top * view.scale), Size(r.width * view.scale, r.height * view.scale))
                hitRects[v.page]?.forEach { (h, rects) -> rects.forEach { box(it, mark.copy(alpha = if (h == vm.hits.getOrNull(vm.hitIndex)) .5f else .22f)) } }
                vm.selection?.takeIf { it.page == v.page }?.let { s -> s.text.lineRects(s.range).forEach { box(it, select.copy(alpha = .3f)) } }
            }
        }
        vm.selection?.let { s ->
            Handle(view, s, true) { vm.selection = it }
            Handle(view, s, false) { vm.selection = it }
        }
    }
}

/** Draggable end of a text selection. */
@Composable
private fun Handle(view: Viewport, s: Selection, start: Boolean, onChange: (Selection) -> Unit) {
    val r = s.text.rect(if (start) s.range.first else s.range.last) ?: return
    val page = view.rect(s.page)
    val px = with(LocalDensity.current) { 44.dp.toPx() }
    val at = Offset(page.left + (if (start) r.left else r.right) * view.scale, page.top + r.bottom * view.scale)
    val current by androidx.compose.runtime.rememberUpdatedState(s)
    val anchor by androidx.compose.runtime.rememberUpdatedState(at)
    val color = MaterialTheme.colorScheme.secondary
    Box(
        Modifier.offset { IntOffset((at.x - px / 2).roundToInt(), (at.y - px * 0.2f).roundToInt()) }.size(44.dp)
            .semantics { contentDescription = if (start) "Start of selection" else "End of selection" }
            .pointerInput(s.page, start) {
                var finger = Offset.Zero
                detectDragGestures(onDragStart = { finger = anchor }) { c, d ->
                    c.consume()
                    finger += d
                    val p = view.rect(s.page)
                    val i = current.text.indexAt((finger.x - p.left) / view.scale, (finger.y - p.top) / view.scale - 4f, 400f)
                    if (i >= 0) onChange(if (start) current.copy(start = min(i, current.range.last), end = current.range.last) else current.copy(start = current.range.first, end = max(i, current.range.first)))
                }
            },
        Alignment.Center,
    ) { Box(Modifier.size(20.dp).background(color, CircleShape).border(2.dp, Color.White, CircleShape)) }
}
