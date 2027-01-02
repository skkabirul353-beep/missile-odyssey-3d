package com.pdfmaster.docs.ui.viewer

import com.pdfmaster.docs.ui.components.GlassMenu
import com.pdfmaster.docs.ui.components.GlassSheet
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import com.pdfmaster.docs.ui.components.shrink
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.backdrop
import com.pdfmaster.docs.ui.theme.glass
import android.content.ClipData
import android.content.ClipboardManager
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.Dp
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
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.LinkTarget
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.TextSearch
import com.pdfmaster.core.engine.OutlineEntry
import com.pdfmaster.core.engine.PageLink
import com.pdfmaster.core.engine.PageText
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.PageTiles
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.VisiblePage
import com.pdfmaster.docs.ui.bucket
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceChip
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.LabeledAction
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PdfPageThumbnail
import com.pdfmaster.docs.ui.components.Pill
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.files.ToolPicker
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    /** Space at the edges that floating bars may cover. Pages come to rest between them. */
    private var top = 0f
    private var bottom = 0f
    private val room get() = (size.height - top - bottom).coerceAtLeast(1f)
    private var pendingPage = 0
    private var pendingFraction = 0f

    init { layout() }

    private fun layout() {
        var at = GAP
        starts = FloatArray(sizes.size) { i -> at.also { at += (if (horizontal) sizes[i].width else sizes[i].height) + GAP } }
        extent = if (horizontal) Size(at, maxH) else Size(maxW, at)
    }

    fun resize(s: IntSize, d: Density, above: Float = 0f, below: Float = 0f) {
        if (s == IntSize.Zero || s == size && above == top && below == bottom) return
        top = above
        bottom = below
        density = d.density
        val first = size == IntSize.Zero
        val page = if (first) pendingPage else currentPage
        // Keep the zoom relative to the page width when the device is turned.
        val relative = if (first) 1f else scale / widthScale()
        size = s
        scale = if (horizontal && first) pageScale() else if (first && s.width > 840 * d.density) startScale() else (widthScale() * relative).coerceIn(minScale(), maxScale())
        goTo(page)
        if (first && pendingFraction > 0f) offset = clamp(offset.copy(y = offset.y - sizes[page].height * scale * pendingFraction))
    }

    private fun widthScale() = size.width / (if (horizontal) sizes[currentPage].width else maxW)
    private fun pageScale(p: Int = currentPage) = sizes.getOrNull(p)?.let { min(size.width / it.width, room / it.height) * 0.98f } ?: 1f
    /** On tablets a page as wide as the screen shows only a few lines, so reading starts with most of the page in sight. */
    private fun startScale() = min(widthScale(), max(pageScale() * 1.3f, 640f * density / maxW))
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

    /** The page that was asked for, until the view moves. At the end of a document a short page never reaches the middle of the screen. */
    private var jumped by mutableStateOf<Int?>(null)

    val currentPage: Int
        get() = if (size == IntSize.Zero || scale <= 0f) pendingPage else
            jumped ?: indexAt(if (horizontal) (size.width / 2f - offset.x) / scale else (size.height * 0.4f - offset.y) / scale)

    private fun clamp(o: Offset, s: Float = scale): Offset {
        val w = extent.width * s
        val h = extent.height * s
        return Offset(
            if (w <= size.width) (size.width - w) / 2 else o.x.coerceIn(size.width - w, 0f),
            if (h <= room) top + (room - h) / 2 else o.y.coerceIn(size.height - bottom - h, top),
        )
    }

    fun pan(d: Offset): Offset {
        val before = offset
        offset = clamp(offset + d)
        if (offset != before) jumped = null
        return offset - before
    }

    fun zoom(factor: Float, center: Offset) {
        val s = (scale * factor).coerceIn(minScale(), maxScale())
        offset = clamp(center - (center - offset) * (s / scale), s)
        scale = s
        jumped = null
    }

    fun goTo(page: Int, y: Float = 0f) {
        if (size == IntSize.Zero) { restore(page); return }
        val p = page.coerceIn(0, max(0, sizes.size - 1))
        offset = clamp(
            if (horizontal) Offset(-(starts[p] + sizes[p].width / 2) * scale + size.width / 2f, -((maxH - sizes[p].height) / 2 + y) * scale + if (y > 0) size.height / 3f else top)
            else Offset(offset.x, -(starts[p] + y) * scale + if (y > 0) size.height / 3f else top + GAP * scale),
        )
        jumped = p
    }

    /** The view as it is now, to come back to after following a link. */
    fun bookmark(): () -> Unit {
        val p = currentPage
        val r = rect(p)
        val x = -r.left / scale
        val y = (top - r.top) / scale
        return {
            val now = rect(p)
            offset = clamp(offset + Offset(-x * scale - now.left, top - y * scale - now.top))
            jumped = p
        }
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
    /** Links by page, as far as they were needed. */
    val links = mutableStateMapOf<Int, List<PageLink>>()
    private var details: Deferred<Map<Int, List<PageLink>>>? = null
    /** The link being asked about, with the page it is on. */
    var asked by mutableStateOf<Pair<Int, PageLink>?>(null)
    var message by mutableStateOf<UserMessage?>(null)
    /** Page and way back after a link led to another page. */
    var back by mutableStateOf<Pair<Int, () -> Unit>?>(null)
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

    suspend fun links(page: Int): List<PageLink> {
        links[page]?.let { return it }
        val f = doc?.file ?: return emptyList()
        val l = runCatching { sessions.use(f) { it.links(page) } }.getOrDefault(emptyList())
        if (links.size > 60) links.clear()
        links[page] = l
        // Pdfium knows the page a link leads to, but not the place on it, nor what the other kinds do.
        if (details == null && l.any { it.target !is LinkTarget.Address }) details = viewModelScope.async { documents.links(f) }
        return l
    }

    /** Follows the link at a point. Calls [otherwise] when there is none. */
    fun follow(page: Int, x: Float, y: Float, slop: Float, otherwise: () -> Unit) {
        viewModelScope.launch {
            val l = links(page).map { it to it.near(x, y, slop) }.filter { it.second < Float.MAX_VALUE }.minByOrNull { it.second }?.first
            if (l == null) otherwise() else follow(page, l)
        }
    }

    suspend fun follow(page: Int, link: PageLink) {
        val r = link.rects[0]
        val t = if (link.target is LinkTarget.Address) link.target else
            withContext(Dispatchers.Default) { withTimeoutOrNull(1500) { details?.await() } }?.get(page)?.firstOrNull { d -> d.rects[0].let { abs(it.centerX - r.centerX) < 2f && abs(it.centerY - r.centerY) < 2f } }?.target ?: link.target
        when (t) {
            is LinkTarget.Address -> asked = page to link
            is LinkTarget.Blocked -> message = t.why.message()
            is LinkTarget.Page -> view?.let { v ->
                back = v.currentPage to v.bookmark()
                v.goTo(t.index, t.y)
            }
            null -> message = com.pdfmaster.core.domain.BlockedLink.KIND.message()
        }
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
                val t = runCatching { sessions.use(f) { it.characters(p) } }.getOrDefault("")
                val found = TextSearch.find(t, q).map { Hit(p, it) }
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
    val bars = rememberBarState()
    var full by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var side by rememberSaveable { mutableStateOf(true) }
    var sheet by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var fit by remember { mutableStateOf(false) }
    val page = view.currentPage
    val shown = !full && (bars.shown || searchOpen || vm.selection != null)
    LaunchedEffect(page, view.horizontal) { vm.keep(page, view.horizontal) }
    FullscreenEffect(full)
    BackHandler(full) { full = false; bars.shown = true }
    BackHandler(vm.selection != null) { vm.selection = null }
    BackHandler(searchOpen) { searchOpen = false; vm.endSearch() }
    val density = LocalDensity.current
    val above = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }
    val below = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val colors = MaterialTheme.colorScheme

    BoxWithConstraints(Modifier.fillMaxSize().backdrop().background(MaterialTheme.extra.canvas)) {
        val wide = maxWidth >= Space.expanded && maxHeight >= 480.dp
        Row {
            AnimatedVisibility(wide && side && !full) {
                SidePane(vm, doc, view, page, Modifier.padding(start = Space.s, top = above + Space.s, bottom = below + Space.s).width(216.dp).fillMaxHeight().glass(GlassShape.panel, Glass.FLOAT).clip(GlassShape.panel))
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                PageArea(vm, doc, view, if (full) 0.dp else above + BAR, if (full) 0.dp else below + DOCK, bars::scrolled) { if (full) { full = false; bars.shown = true } else bars.shown = !bars.shown }
                if (!full) Box(Modifier.fillMaxWidth().height(above).background(MaterialTheme.extra.glass.baseEnd.copy(alpha = 0.86f)))
                androidx.compose.animation.AnimatedVisibility(shown, Modifier.align(Alignment.TopCenter).padding(top = above), slideInVertically { -it } + fadeIn(), slideOutVertically { -it } + fadeOut()) {
                    if (searchOpen) FindBar(vm, view) { searchOpen = false; vm.endSearch() }
                    else AppBar(nav::back) {
                        Text(doc.name, Modifier.weight(1f).padding(horizontal = Space.xs).semantics { heading() }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        ActionIcon(Ic.Search, "Search", { searchOpen = true })
                        ActionIcon(Ic.Share, "Share", { nav.share(listOf(doc.docId)) })
                        Box {
                            ActionIcon(Ic.More, "More", { menu = true })
                            GlassMenu(menu, { menu = false }) {
                                @Composable
                                fun item(t: String, icon: ImageVector, f: () -> Unit) = DropdownMenuItem({ Text(t) }, { menu = false; f() }, leadingIcon = { Icon(icon, null) })
                                item("Go to page", Ic.Range) { sheet = "goto" }
                                if (vm.outline.isNotEmpty()) item("Contents", Ic.Contents) { sheet = "toc" }
                                item("Full screen", Ic.Fullscreen) { full = true }
                                item("Print", Ic.Print) { nav.tool(Tool.PRINT, doc.docId) }
                                item("Document properties", Ic.Properties) { nav.tool(Tool.PROPERTIES, doc.docId) }
                            }
                        }
                    }
                }
                val lift by animateDpAsState(if (shown) below + DOCK else below, label = "pill")
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = lift + Space.s), Arrangement.spacedBy(Space.s), Alignment.CenterVertically) {
                    vm.back?.let { (p, go) -> Pill("Back to page ${p + 1}") { go(); vm.back = null } }
                    Pill("${page + 1} / ${view.sizes.size}") { sheet = "goto" }
                }
                androidx.compose.animation.AnimatedVisibility(shown, Modifier.align(Alignment.BottomCenter), slideInVertically { it } + fadeIn(), slideOutVertically { it } + fadeOut()) {
                    Box(Modifier.padding(start = Space.m, end = Space.m, bottom = below + Space.s).widthIn(max = 480.dp).glass(GlassShape.panel, Glass.FLOAT).clip(GlassShape.panel)) {
                        Row(Modifier.fillMaxWidth().height(DOCK - Space.s).horizontalScroll(rememberScrollState()).padding(horizontal = Space.xs), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                            LabeledAction(Ic.Pages, "Pages", { if (wide) side = !side else sheet = "pages" }, selected = wide && side)
                            Box {
                                LabeledAction(Ic.FitWidth, "View", { fit = true })
                                GlassMenu(fit, { fit = false }) {
                                    @Composable
                                    fun item(t: String, icon: ImageVector, f: () -> Unit) = DropdownMenuItem({ Text(t) }, { fit = false; f() }, leadingIcon = { Icon(icon, null) })
                                    item("Fit width", Ic.FitWidth) { view.fit(Fit.WIDTH) }
                                    item("Fit page", Ic.FitPage) { view.fit(Fit.PAGE) }
                                    item("Actual size", Ic.ActualSize) { view.fit(Fit.ACTUAL) }
                                    HorizontalDivider()
                                    item(if (view.horizontal) "Scroll vertically" else "Read page by page", if (view.horizontal) Ic.SwapVert else Ic.SwapHoriz) { view.flip(!view.horizontal) }
                                }
                            }
                            LabeledAction(Ic.Annotate, "Annotate", { nav.tool(Tool.ANNOTATE, doc.docId) })
                            LabeledAction(Ic.Organize, "Organize", { nav.tool(Tool.ORGANIZE, doc.docId) })
                            LabeledAction(Ic.MoreTools, "All tools", { sheet = "tools" })
                        }
                    }
                }
                vm.selection?.let { s ->
                    Surface(Modifier.align(Alignment.TopCenter).padding(top = above + BAR + Space.s), MaterialTheme.shapes.medium, colors.inverseSurface, shadowElevation = 6.dp) {
                        Row(Modifier.padding(start = Space.l), verticalAlignment = Alignment.CenterVertically) {
                            Text("${s.range.last - s.range.first + 1} characters", color = colors.inverseOnSurface, style = MaterialTheme.typography.labelMedium)
                            if (doc.permissions.extract) ActionIcon(Ic.Copy, "Copy text", {
                                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Text", s.text.text.substring(s.range).replace("\r\n", "\n")))
                                vm.selection = null
                            }, tint = colors.inverseOnSurface) else Text("  Copying isn’t allowed by the author", color = colors.inverseOnSurface, style = MaterialTheme.typography.labelSmall)
                            ActionIcon(Ic.Close, "End selection", { vm.selection = null }, tint = colors.inverseOnSurface)
                        }
                    }
                }
            }
        }
    }
    vm.asked?.let { (_, l) -> (l.target as? LinkTarget.Address)?.let { a -> LinkDialog(a, { vm.message = it }) { vm.asked = null } } }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    when (sheet) {
        "goto" -> TextDialog("Go to page", "Page", "", "Go", { view.goTo(it.toInt() - 1); sheet = "" }, { sheet = "" }, number = true, validate = { t ->
            if (t.toIntOrNull()?.let { it in 1..view.sizes.size } == true) null else "Enter a number from 1 to ${view.sizes.size}"
        })
        "pages" -> GlassSheet({ sheet = "" }) { Thumbnails(doc, view, page, 104.dp, Modifier.fillMaxWidth()) { view.goTo(it); sheet = "" } }
        "toc" -> GlassSheet({ sheet = "" }) { Contents(vm.outline, Modifier.padding(bottom = Space.xl)) { view.goTo(it); sheet = "" } }
        "tools" -> GlassSheet({ sheet = "" }) { ToolPicker { t -> sheet = ""; nav.tool(t, doc.docId) } }
    }
}

private val BAR = 62.dp
private val DOCK = 70.dp

/** Bars leave while reading on and return when scrolling back. They stay for people who use a screen reader. */
@Stable
private class BarState(private val always: () -> Boolean) {
    var shown by mutableStateOf(true)
    private var sum = 0f
    fun scrolled(dy: Float) {
        if (dy == 0f || always()) return
        sum = if (sum * dy < 0) dy else sum + dy
        if (sum < -60f) shown = false else if (sum > 120f) shown = true
    }
}

@Composable
private fun rememberBarState(): BarState {
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    return remember { BarState { manager?.isTouchExplorationEnabled == true } }
}

@Composable
private fun SidePane(vm: ViewerViewModel, doc: WorkingDoc, view: Viewport, page: Int, modifier: Modifier) = Column(modifier) {
    var toc by rememberSaveable { mutableStateOf(false) }
    if (vm.outline.isNotEmpty()) Row(Modifier.padding(Space.s), Arrangement.spacedBy(Space.s)) {
        ChoiceChip("Pages", !toc) { toc = false }
        ChoiceChip("Contents", toc) { toc = true }
    }
    if (toc && vm.outline.isNotEmpty()) Contents(vm.outline, Modifier.fillMaxSize(), view::goTo) else Thumbnails(doc, view, page, 120.dp, Modifier.fillMaxSize(), view::goTo)
}

@Composable
private fun Thumbnails(doc: WorkingDoc, view: Viewport, page: Int, width: Dp, modifier: Modifier, onPage: (Int) -> Unit) {
    val grid = rememberLazyGridState(page)
    // Follows the reader, but doesn't move while the page is in sight anyway.
    LaunchedEffect(page) { if (grid.layoutInfo.visibleItemsInfo.let { v -> v.isNotEmpty() && v.none { it.index == page } }) grid.scrollToItem(page) }
    LazyVerticalGrid(GridCells.Adaptive(width), modifier, grid, PaddingValues(Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        items(view.sizes.size) { i ->
            PdfPageThumbnail(doc.file, i, view.sizes[i], i == page, MaterialTheme.colorScheme.primary, "${i + 1}", Modifier.semantics { contentDescription = "Go to page ${i + 1}" }.clickable { onPage(i) })
        }
    }
}

@Composable
private fun Contents(outline: List<OutlineEntry>, modifier: Modifier, onPage: (Int) -> Unit) = LazyColumn(modifier) {
    items(outline) { o ->
        Row(Modifier.fillMaxWidth().heightIn(min = Space.touch).clickable(o.page >= 0) { onPage(o.page) }.padding(start = Space.l + Space.l * o.depth.coerceAtMost(5), end = Space.l), verticalAlignment = Alignment.CenterVertically) {
            Text(o.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (o.page >= 0) Text("${o.page + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The bar hovers over the document and leaves while reading on. */
@Composable
private fun AppBar(onBack: () -> Unit, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.padding(horizontal = Space.s, vertical = Space.xs).fillMaxWidth().height(BAR - Space.s).glass(GlassShape.capsule, Glass.FLOAT).clip(GlassShape.capsule).padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Ic.Back, "Back", onBack)
        content()
    }

@Composable
private fun FindBar(vm: ViewerViewModel, view: Viewport, onClose: () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val c = MaterialTheme.colorScheme
    AppBar(onClose) {
        Column(Modifier.weight(1f).padding(horizontal = Space.xs)) {
            BasicTextField(
                q, { q = it; vm.find(it, view.currentPage) }, Modifier.fillMaxWidth().focusRequester(focus).testTag("search").semantics { contentDescription = "Search in document" },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), singleLine = true, cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vm.step(1) }),
            ) { field -> if (q.isEmpty()) Text("Search in document", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1); field() }
            val state = when {
                q.isBlank() -> null
                vm.hits.isNotEmpty() -> "${vm.hitIndex + 1} of ${vm.hits.size}" + if (vm.searching) ", searching…" else ""
                vm.searching -> "Searching, ${vm.searched} of ${view.sizes.size} pages"
                else -> "Nothing found. Scans need “Searchable PDF” first."
            }
            if (state != null) Text(state, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, autoSize = shrink(MaterialTheme.typography.labelSmall))
        }
        ActionIcon(Ic.ChevronUp, "Previous result", { vm.step(-1) }, vm.hits.isNotEmpty())
        ActionIcon(Ic.ChevronDown, "Next result", { vm.step(1) }, vm.hits.isNotEmpty())
    }
}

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
private fun PageArea(vm: ViewerViewModel, doc: WorkingDoc, view: Viewport, above: Dp, below: Dp, onScroll: (Float) -> Unit, onTap: () -> Unit) {
    val pdf = LocalPdf.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tiles = remember(doc.file) { PageTiles(pdf, doc.file) }
    val hitRects = remember { androidx.compose.runtime.mutableStateMapOf<Int, List<Pair<Hit, List<RectPt>>>>() }
    var motion by remember { mutableStateOf<Job?>(null) }
    var extent by remember { mutableStateOf(IntSize.Zero) }
    val tap by rememberUpdatedState(onTap)
    LaunchedEffect(view, extent, above, below) { with(density) { view.resize(extent, this, above.toPx(), below.toPx()) } }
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

    LaunchedEffect(view) { snapshotFlow { view.visible.map { it.page } }.collectLatest { pages -> delay(120); for (p in pages) vm.links(p) } }

    fun animateZoom(target: Float, center: Offset) {
        motion?.cancel()
        motion = scope.launch {
            val from = view.scale
            animate(0f, 1f) { t, _ -> view.zoom((from + (target - from) * t) / view.scale, center) }
        }
    }

    Box(
        Modifier.fillMaxSize().clipToBounds().testTag("viewer").onSizeChanged { extent = it }
            .semantics {
                contentDescription = "Page ${view.currentPage + 1} of ${view.sizes.size}"
                customActions = listOf(
                    CustomAccessibilityAction("Next page") { view.goTo(view.currentPage + 1); true },
                    CustomAccessibilityAction("Previous page") { view.goTo(view.currentPage - 1); true },
                ) + vm.links[view.currentPage].orEmpty().filter { it.target != null }.take(20).map { l -> CustomAccessibilityAction(l.target!!.spoken()) { scope.launch { vm.follow(view.currentPage, l) }; true } }
            }
            .pointerInput(view) {
                detectTapGestures(
                    onPress = { motion?.cancel() },
                    onDoubleTap = { o -> animateZoom(if (view.isZoomedOut) view.fitScale() * 2.5f else view.fitScale(), o) },
                    onLongPress = { o -> view.hit(o)?.let { (p, x, y) -> vm.selectWord(p, x, y, 24.dp.toPx() / view.scale) } },
                    onTap = { o -> if (vm.selection != null) vm.selection = null else view.hit(o)?.let { (p, x, y) -> vm.follow(p, x, y, 6.dp.toPx() / view.scale) { tap() } } ?: tap() },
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
                            if (!zoomed && !view.horizontal) onScroll(pan.y)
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
                vm.asked?.takeIf { it.first == v.page }?.second?.rects?.forEach { box(it, select.copy(alpha = .25f)) }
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
