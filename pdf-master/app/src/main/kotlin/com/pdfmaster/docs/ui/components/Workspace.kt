package com.pdfmaster.docs.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** One group of settings of a tool. The short [title] stands below its icon. */
class ToolTab(val title: String, val icon: ImageVector, val content: @Composable ColumnScope.() -> Unit)

private enum class Sheet { HIDDEN, HALF, FULL }

/**
 * Frame of every tool with a preview. On phones the preview takes all the space the settings leave free; they come as
 * tabs below it, and tapping the open tab, or dragging the handle down, hides them. Wide screens show both side by side.
 */
@Composable
fun Workspace(tabs: List<ToolTab>, modifier: Modifier = Modifier, preview: (@Composable () -> Unit)?) {
    val canvas = MaterialTheme.extra.canvas
    var current by rememberSaveable { mutableIntStateOf(0) }
    val index = current.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    BoxWithConstraints(modifier.fillMaxSize().imePadding()) {
        when {
            preview == null -> Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.l).formWidth(), Arrangement.spacedBy(Space.m)) { for (t in tabs) TabSection(t, tabs.size > 1) }
            }
            maxWidth >= 700.dp || maxWidth > maxHeight * 1.2f -> {
                val side = if (maxWidth >= 1000.dp) 400.dp else 340.dp
                Row(Modifier.background(canvas)) {
                Box(Modifier.weight(1f).fillMaxHeight().testTag("preview")) { preview() }
                Column(Modifier.width(side).fillMaxHeight().padding(Space.s).glass(GlassShape.panel).clip(GlassShape.panel).verticalScroll(rememberScrollState()).padding(Space.l), Arrangement.spacedBy(Space.xl)) {
                    for (t in tabs) TabSection(t, tabs.size > 1)
                }
                }
            }
            else -> {
                val room = maxHeight
                var sheet by rememberSaveable { mutableStateOf(Sheet.HALF) }
                Column(Modifier.background(canvas)) {
                    Box(Modifier.weight(1f).fillMaxWidth().testTag("preview")) { preview() }
                    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.extra.glass.sheet, shape).border(1.dp, MaterialTheme.extra.glass.float.let { Brush.verticalGradient(0f to it.lit, 0.3f to it.lit.copy(alpha = 0f)) }, shape)) {
                            Handle(sheet) { sheet = it }
                            if (tabs.size > 1) TabStrip(tabs, if (sheet == Sheet.HIDDEN) -1 else index) { i ->
                                if (i == index && sheet != Sheet.HIDDEN) sheet = Sheet.HIDDEN else { current = i; if (sheet == Sheet.HIDDEN) sheet = Sheet.HALF }
                            }
                            // With the keyboard open there is little room, and the field being edited matters most.
                            val share = if (sheet == Sheet.FULL || room < 420.dp) 0.62f else 0.32f
                            Column(Modifier.fillMaxWidth().animateContentSize().heightIn(max = if (sheet == Sheet.HIDDEN) 0.dp else room * share)) {
                                if (sheet != Sheet.HIDDEN) androidx.compose.runtime.key(index) {
                                    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.l), Arrangement.spacedBy(Space.m)) { tabs[index].content(this) }
                                }
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabSection(t: ToolTab, titled: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    if (titled) SectionHeader(t.title, icon = t.icon)
    t.content(this)
}

@Composable
private fun Handle(sheet: Sheet, onChange: (Sheet) -> Unit) {
    val step = with(LocalDensity.current) { 24.dp.toPx() }
    var moved by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { moved += it }
    Box(
        Modifier.fillMaxWidth().height(20.dp).draggable(drag, Orientation.Vertical, onDragStarted = { moved = 0f }, onDragStopped = {
            if (moved < -step) onChange(if (sheet == Sheet.HIDDEN) Sheet.HALF else Sheet.FULL)
            if (moved > step) onChange(if (sheet == Sheet.FULL) Sheet.HALF else Sheet.HIDDEN)
        }).clickable(onClickLabel = if (sheet == Sheet.HIDDEN) "Show settings" else "Hide settings") { onChange(if (sheet == Sheet.HIDDEN) Sheet.HALF else Sheet.HIDDEN) }
            .semantics { contentDescription = "Settings panel" },
        Alignment.Center,
    ) { Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))) }
}

@Composable
private fun TabStrip(tabs: List<ToolTab>, selected: Int, onSelect: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    // All tabs share the width when they fit; otherwise the strip scrolls and shows half of the next tab as a hint.
    val fits = maxWidth / tabs.size >= 66.dp
    val tab = if (fits) (maxWidth - Space.s * 2) / tabs.size else 76.dp
    val x by animateDpAsState(tab * selected.coerceAtLeast(0), spring(0.8f, 500f), label = "x")
    val seen by animateFloatAsState(if (selected >= 0) 1f else 0f, label = "mark")
    Box(if (fits) Modifier.padding(horizontal = Space.s) else Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Space.s)) {
        Box(Modifier.offset(x).size(tab, 54.dp).padding(horizontal = 2.dp).graphicsLayer { alpha = seen }.background(MaterialTheme.colorScheme.primaryContainer, GlassShape.chip))
        Row {
            tabs.forEachIndexed { i, t ->
                val fg by animateColorAsState(if (i == selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, label = "tab")
                Column(
                    Modifier.width(tab).heightIn(min = 54.dp).clip(GlassShape.chip).selectable(i == selected, role = Role.Tab) { onSelect(i) }.padding(vertical = 6.dp).testTag("tab_${t.title}"),
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Icon(t.icon, null, Modifier.size(23.dp), tint = fg)
                    Text(t.title, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
                }
            }
        }
    }
}

// -------------------------------------------------------------------- previews

@Stable
class ZoomState {
    var zoom by mutableFloatStateOf(1f)
        internal set
    var pan by mutableStateOf(Offset.Zero)
        internal set
    val active: Boolean get() = zoom > 1.01f

    fun reset() { zoom = 1f; pan = Offset.Zero }

    /** Zooms around [at], measured from the centre of the view, and keeps the page in reach. */
    internal fun change(factor: Float, at: Offset, move: Offset, page: Offset, view: Offset) {
        val z = (zoom * factor).coerceIn(1f, MAX)
        val k = z / zoom
        val p = at - (at - pan) * k + move
        val x = ((page.x * z - view.x) / 2).coerceAtLeast(0f)
        val y = ((page.y * z - view.y) / 2).coerceAtLeast(0f)
        zoom = z
        pan = Offset(p.x.coerceIn(-x, x), p.y.coerceIn(-y, y))
    }

    internal companion object { const val MAX = 6f }
}

/**
 * A page on the desk, as large as fits. Two fingers or a double tap zoom; then one finger moves the page. The page
 * really grows, so its content is drawn sharper. One-finger gestures are left to the surroundings until then.
 */
@Composable
fun PdfPreviewCanvas(ratio: Float, modifier: Modifier = Modifier, state: ZoomState = remember { ZoomState() }, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds(), Alignment.Center) {
        val r = ratio.coerceIn(0.05f, 20f)
        val w = minOf(maxWidth - Space.l * 2, (maxHeight - Space.m * 2) * r).coerceAtLeast(40.dp)
        val d = LocalDensity.current
        val page = with(d) { Offset(w.toPx(), (w / r).toPx()) }
        val view = with(d) { Offset(maxWidth.toPx(), maxHeight.toPx()) }
        Box(
            Modifier.fillMaxSize().pointerInput(page, view) {
                var lastTap = 0L
                var lastAt = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var moved = false
                    var fingers = 1
                    var time = down.uptimeMillis
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        time = e.changes.first().uptimeMillis
                        val n = e.changes.count { it.pressed }
                        fingers = maxOf(fingers, n)
                        if (n == 0) break
                        if ((e.changes.first().position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        if (n >= 2 || (state.active && moved)) {
                            state.change(e.calculateZoom(), e.calculateCentroid() - view / 2f, e.calculatePan(), page, view)
                            e.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    }
                    if (fingers == 1 && !moved && time - down.uptimeMillis < 250) {
                        if (time - lastTap < 350 && (down.position - lastAt).getDistance() < viewConfiguration.touchSlop * 4) {
                            if (state.active) state.reset() else state.change(2.5f, down.position - view / 2f, Offset.Zero, page, view)
                            lastTap = 0
                        } else {
                            lastTap = time
                            lastAt = down.position
                        }
                    }
                }
            }.semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Zoom in") { state.change(1.6f, Offset.Zero, Offset.Zero, page, view); true },
                    CustomAccessibilityAction("Show the whole page") { state.reset(); true },
                )
            },
            Alignment.Center,
        ) {
            Box(
                Modifier.offset { IntOffset(state.pan.x.roundToInt(), state.pan.y.roundToInt()) }.wrapContentSize(unbounded = true)
                    .size(w * state.zoom, w / r * state.zoom).shadow(4.dp).background(Color.White),
            ) { content() }
        }
    }
}

/** Pager over large preview pages. [page] draws one of them in the given aspect ratio. */
@Composable
fun PreviewPager(count: Int, ratio: (Int) -> Float, label: (Int) -> String, state: PagerState = rememberPagerState { count }, page: @Composable (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val zoom = remember { ZoomState() }
    LaunchedEffect(state.currentPage) { zoom.reset() }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state, Modifier.fillMaxSize().padding(bottom = if (count > 1) 44.dp else 36.dp), userScrollEnabled = !zoom.active, key = { it }) { i ->
            PdfPreviewCanvas(ratio(i), state = if (i == state.currentPage) zoom else remember { ZoomState() }) { page(i) }
        }
        if (count > 0) Row(Modifier.align(Alignment.BottomCenter), Arrangement.Center, Alignment.CenterVertically) {
            val i = state.currentPage.coerceIn(0, count - 1)
            if (count > 1) ActionIcon(Ic.ChevronLeft, "Previous preview", { scope.launch { state.animateScrollToPage(i - 1) } }, enabled = i > 0)
            Pill(label(i))
            if (count > 1) ActionIcon(Ic.ChevronRight, "Next preview", { scope.launch { state.animateScrollToPage(i + 1) } }, enabled = i < count - 1)
        }
    }
}

/** Small floating label on the canvas. */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) =
    Box(modifier.glass(GlassShape.capsule, Glass.FLOAT).clip(GlassShape.capsule).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier), Alignment.Center) {
        Text(text, Modifier.padding(horizontal = 14.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }

@Composable
internal fun ColumnScope.Gap() = Spacer(Modifier.height(Space.s))
