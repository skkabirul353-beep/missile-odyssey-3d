package com.pdfmaster.docs.ui.images

import com.pdfmaster.docs.ui.components.Workspace
import com.pdfmaster.docs.ui.components.ToolTab
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.ImageEdits
import com.pdfmaster.core.domain.ImageFilter
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.PointPt
import com.pdfmaster.core.domain.Quad
import com.pdfmaster.core.domain.RectPt
import com.pdfmaster.core.domain.normalizeRotation
import com.pdfmaster.core.engine.ImagePipeline
import com.pdfmaster.docs.ui.EditedImage
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.drawPage
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import java.io.File
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab(val label: String) { CROP("Crop"), STRAIGHTEN("Straighten"), ADJUST("Colors"), SIZE("Size") }

/** Turns a point on the upright picture into one on the picture as rotated by [r], both as fractions. */
internal fun turn(p: PointPt, r: Int): PointPt = when (normalizeRotation(r)) {
    90 -> PointPt(1 - p.y, p.x)
    180 -> PointPt(1 - p.x, 1 - p.y)
    270 -> PointPt(p.y, 1 - p.x)
    else -> p
}

internal val ImageFilter.label get() = when (this) {
    ImageFilter.NONE -> "Original"
    ImageFilter.DOCUMENT -> "Document"
    ImageFilter.GRAYSCALE -> "Grayscale"
    ImageFilter.BLACK_WHITE -> "Black & white"
}

/** Full-screen editor. Nothing is written to the picture file; the edits are applied when the PDF is created. */
@Composable
fun ImageEditor(item: ImageItem, onDone: (ImageEdits) -> Unit, onCancel: () -> Unit) {
    var e by remember(item.id) { mutableStateOf(item.edits) }
    var tab by rememberSaveable { mutableStateOf(if (item.edits.quad != null) Tab.STRAIGHTEN else Tab.CROP) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onCancel)
    fun rotate(d: Int) { e = e.copy(rotation = normalizeRotation(e.rotation + d)) }
    AppScaffold(
        "Edit picture", onCancel, item.name,
        actions = {
            ActionIcon(Ic.RotateLeft, "Rotate left", { rotate(-90) })
            ActionIcon(Ic.RotateRight, "Rotate right", { rotate(90) })
            ActionIcon(Ic.Reset, "Undo all changes", { e = ImageEdits.NONE }, e != ImageEdits.NONE)
        },
        bottomBar = {
            val (w, h) = item.copy(edits = e).editedSize()
            ExportBar("$w × $h pixels", "Done", { onDone(e) })
        },
    ) { p ->
        Workspace(listOf(ToolTab("Edit", Ic.Edit) {
            ChoiceRow(Tab.entries, tab, { it.label }, { t ->
                if (t == Tab.STRAIGHTEN && e.quad == null) {
                    // Start with the current crop, so switching never loses work.
                    val c = e.crop
                    e = e.copy(quad = Quad(PointPt(c.left, c.top), PointPt(c.right, c.top), PointPt(c.right, c.bottom), PointPt(c.left, c.bottom)))
                }
                tab = t
            })
            when (tab) {
                Tab.CROP -> {
                    Text("Drag the corners or the frame. This makes a straight cut.", style = MaterialTheme.typography.bodyMedium)
                    if (e.quad != null) Text("Moving the frame replaces the straightened area.", style = MaterialTheme.typography.bodySmall)
                    SecondaryButton("Show the whole picture", { e = e.copy(crop = ImageEdits.FULL_CROP, quad = null) })
                }
                Tab.STRAIGHTEN -> {
                    Text("Put the four corners on the edges of the paper. The result is pulled straight.", style = MaterialTheme.typography.bodyMedium)
                    SecondaryButton("Find the paper", {
                        scope.launch {
                            val q = withContext(Dispatchers.IO) { runCatching { ImagePipeline.detectDocument(File(item.path)) }.getOrNull() }
                            if (q != null) e = e.copy(quad = q)
                            note = if (q == null) "No clear paper edges found. Move the corners by hand." else null
                        }
                    }, icon = Ic.Wand)
                    note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    SecondaryButton("Don’t straighten", { e = e.copy(quad = null); tab = Tab.CROP }, icon = Ic.Close)
                }
                Tab.ADJUST -> {
                    ChoiceRow(ImageFilter.entries, e.filter, { it.label }, { e = e.copy(filter = it) })
                    SliderRow("Brightness", e.brightness, -0.5f..0.5f, { e = e.copy(brightness = (it * 50).roundToInt() / 50f) }, { "${(it * 200).roundToInt()}" })
                    SliderRow("Contrast", e.contrast, 0.5f..2f, { e = e.copy(contrast = (it * 20).roundToInt() / 20f) }, { "${(it * 100).roundToInt()}%" })
                    SliderRow("Color strength", e.saturation, 0f..2f, { e = e.copy(saturation = (it * 20).roundToInt() / 20f) }, { "${(it * 100).roundToInt()}%" })
                }
                Tab.SIZE -> {
                    SliderRow("Pixels", e.scale, 0.1f..1f, { e = e.copy(scale = (it * 20).roundToInt() / 20f) }, { "${(it * 100).roundToInt()}%" })
                    Text("Fewer pixels make a smaller file. The size on the page doesn’t change, and the picture keeps its proportions.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }), Modifier.padding(p).consumeWindowInsets(p)) {
            when (tab) {
                Tab.CROP, Tab.STRAIGHTEN -> CropArea(item, e, tab == Tab.STRAIGHTEN) { e = it }
                else -> EditedImage(item.copy(edits = e), Modifier.fillMaxSize().padding(Space.m), 1080)
            }
        }
    }
}

@Composable
private fun CropArea(item: ImageItem, edits: ImageEdits, free: Boolean, onChange: (ImageEdits) -> Unit) {
    val pdf = LocalPdf.current
    val plain = item.copy(edits = edits.copy(crop = ImageEdits.FULL_CROP, quad = null, scale = 1f))
    var bitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var loaded by remember { mutableStateOf(edits.rotation) }
    LaunchedEffect(plain) { pdf.image(plain, 1080)?.let { bitmap = it; loaded = plain.edits.rotation } }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val accent = MaterialTheme.colorScheme.secondary
    val current by rememberUpdatedState(edits)
    val change by rememberUpdatedState(onChange)
    // Several movements can arrive before the screen is drawn again, so a drag continues from its own last state.
    val dragged = remember { arrayOf(edits) }
    val b = bitmap

    fun frame(): Rect {
        if (b == null || size == IntSize.Zero) return Rect.Zero
        val pad = size.width * 0.06f
        val k = min((size.width - 2 * pad) / b.width, (size.height - 2 * pad) / b.height)
        val w = b.width * k
        val h = b.height * k
        return Rect(Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h))
    }

    /** Corners as displayed, clockwise from the displayed top-left for a rectangle. */
    fun corners(x: ImageEdits): List<PointPt> {
        val q = if (free) x.quad ?: Quad.FULL else x.crop.let { c -> Quad(PointPt(c.left, c.top), PointPt(c.right, c.top), PointPt(c.right, c.bottom), PointPt(c.left, c.bottom)) }
        return q.points.map { turn(it, loaded) }
    }

    fun commit(points: List<PointPt>) {
        val up = points.map { turn(it, -loaded) }
        val from = dragged[0]
        dragged[0] =
            if (free) from.copy(quad = Quad.of(up))
            else from.copy(quad = null, crop = RectPt(up.minOf { it.x }, up.minOf { it.y }, up.maxOf { it.x }, up.maxOf { it.y }))
        change(dragged[0])
    }

    Box(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = "Picture with movable crop corners" }.pointerInput(item.id, free, b, size, loaded) {
                var grabbed = -1
                detectDragGestures(
                    onDragStart = { o ->
                        dragged[0] = current
                        val f = frame()
                        val c = corners(current)
                        val d = c.map { hypot(f.left + it.x * f.width - o.x, f.top + it.y * f.height - o.y) }
                        val best = d.indices.minBy { d[it] }
                        grabbed = when {
                            d[best] < 44.dp.toPx() -> best
                            f.contains(o) -> 4
                            else -> -1
                        }
                    },
                ) { ch, delta ->
                    val f = frame()
                    if (grabbed < 0 || f.isEmpty) return@detectDragGestures
                    ch.consume()
                    val c = corners(dragged[0]).toMutableList()
                    val dx = delta.x / f.width
                    val dy = delta.y / f.height
                    if (grabbed == 4) {
                        val mx = dx.coerceIn(-c.minOf { it.x }, 1 - c.maxOf { it.x })
                        val my = dy.coerceIn(-c.minOf { it.y }, 1 - c.maxOf { it.y })
                        commit(c.map { PointPt(it.x + mx, it.y + my) })
                    } else if (free) {
                        val p = c[grabbed]
                        val moved = PointPt((p.x + dx).coerceIn(0f, 1f), (p.y + dy).coerceIn(0f, 1f))
                        c[grabbed] = moved
                        if (convex(c)) commit(c)
                    } else {
                        val p = c[grabbed]
                        val opposite = c[(grabbed + 2) % 4]
                        fun limit(v: Float, old: Float, other: Float) = if (old < other) v.coerceIn(0f, other - MIN) else v.coerceIn(other + MIN, 1f)
                        val n = PointPt(limit(p.x + dx, p.x, opposite.x), limit(p.y + dy, p.y, opposite.y))
                        commit(listOf(n, PointPt(opposite.x, n.y), opposite, PointPt(n.x, opposite.y)))
                    }
                }
            },
        ) {
            val f = frame()
            if (b == null || f.isEmpty) return@Canvas
            drawPage(b, f)
            val pts = corners(edits).map { Offset(f.left + it.x * f.width, f.top + it.y * f.height) }
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(Path().apply { fillType = PathFillType.EvenOdd; addRect(f); addPath(path) }, Color.Black.copy(alpha = 0.55f))
            drawPath(path, accent, style = Stroke(2.5.dp.toPx()))
            for (o in pts) {
                drawCircle(Color.White, 11.dp.toPx(), o)
                drawCircle(accent, 8.dp.toPx(), o)
            }
        }
    }
}

private const val MIN = 0.05f

/** A perspective correction only works for corners that form a convex shape with some area. */
internal fun convex(p: List<PointPt>): Boolean {
    val cross = p.indices.map { i ->
        val a = p[i]
        val b = p[(i + 1) % 4]
        val c = p[(i + 2) % 4]
        (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
    }
    return cross.all { it > 0.002f } || cross.all { it < -0.002f }
}
