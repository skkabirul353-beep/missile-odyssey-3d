package com.pdfmaster.docs.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ColorMatrix
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pdfmaster.core.domain.ImageEdits
import com.pdfmaster.core.domain.ImageItem
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.engine.ImagePipeline
import com.pdfmaster.core.engine.PdfRenderSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Shared access to open documents and page pictures. At most [MAX_OPEN] documents stay open, and pictures live in a
 * cache limited to a fraction of the heap, so scrolling through thousands of pages uses constant memory.
 */
@Singleton
class PdfSessions @Inject constructor(@ApplicationContext private val context: Context) {
    private class Entry(val session: PdfRenderSession) {
        val mutex = Mutex()
        var users = 0
        var retired = false
    }

    private val lock = Mutex()
    private val open = LinkedHashMap<String, Entry>(8, 0.75f, true)
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 6).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    private fun key(f: File) = "${f.path}@${f.lastModified()}"

    suspend fun <T> use(file: File, block: (PdfRenderSession) -> T): T = withContext(Dispatchers.IO) {
        val e = lock.withLock {
            val e = open.getOrPut(key(file)) { Entry(PdfRenderSession.open(context, file)) }
            e.users++
            val spare = open.entries.filter { it.value.users == 0 }.take((open.size - MAX_OPEN).coerceAtLeast(0))
            spare.forEach { (k, v) ->
                open.remove(k)
                v.session.close()
            }
            e
        }
        try {
            e.mutex.withLock { block(e.session) }
        } finally {
            withContext(NonCancellable) { lock.withLock { e.users-- } }
        }
    }

    suspend fun sizes(file: File): List<SizePt> = use(file) { it.pageSizes }

    fun cached(file: File, page: Int, width: Int): Bitmap? = cache.get("${key(file)}#$page@$width")

    /** Picture of a page, or null when the page cannot be drawn. */
    suspend fun page(file: File, page: Int, width: Int): Bitmap? {
        cached(file, page, width)?.let { return it }
        return try {
            use(file) { s -> if (page in 0 until s.pageCount) s.renderPage(page, width) else null }
                ?.also { cache.put("${key(file)}#$page@$width", it) }
        } catch (_: PdfMasterException) {
            null
        } catch (_: OutOfMemoryError) {
            cache.evictAll()
            null
        }
    }

    suspend fun image(item: ImageItem, side: Int): Bitmap? {
        val k = "${item.path}|${item.edits}|$side"
        cache.get(k)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                imageLock.withLock { ImagePipeline.render(item, side * side, side) }.also { cache.put(k, it) }
            } catch (_: PdfMasterException) {
                null
            } catch (_: OutOfMemoryError) {
                cache.evictAll()
                null
            }
        }
    }

    /** A finished picture file, reduced to [side] pixels. */
    suspend fun picture(file: File, side: Int): Bitmap? {
        val k = "${key(file)}!$side"
        cache.get(k)?.let { return it }
        return withContext(Dispatchers.IO) { runCatching { imageLock.withLock { ImagePipeline.decode(file, side) } }.getOrNull() }?.also { cache.put(k, it) }
    }

    private val imageLock = Mutex()

    fun trim() = cache.evictAll()

    private companion object {
        const val MAX_OPEN = 4
    }
}

val LocalPdf = compositionLocalOf<PdfSessions> { error("PdfSessions missing") }

/** Rounds to a few widths so that small layout changes reuse cached pictures. */
internal fun bucket(px: Int): Int = when {
    px <= 120 -> 120
    px <= 200 -> 200
    px <= 320 -> 320
    px <= 480 -> 480
    px <= 720 -> 720
    px <= 1080 -> 1080
    px <= 1440 -> 1440
    else -> 2000
}

internal fun DrawScope.drawPage(b: Bitmap, dst: Rect, rotation: Int = 0, filter: ColorFilter? = null) {
    if (dst.width < 1f || dst.height < 1f) return
    val side = rotation % 180 != 0
    val w = if (side) dst.height else dst.width
    val h = if (side) dst.width else dst.height
    rotate(rotation.toFloat(), dst.center) {
        drawImage(
            b.asImageBitmap(), dstOffset = IntOffset((dst.center.x - w / 2).roundToInt(), (dst.center.y - h / 2).roundToInt()),
            dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)), filterQuality = FilterQuality.Medium, colorFilter = filter,
        )
    }
}

/** Takes the colours out with the same weights the PDF blend mode uses. */
private val Gray = ColorFilter.colorMatrix(ColorMatrix(FloatArray(20) { i -> if (i < 15 && i % 5 < 3) floatArrayOf(0.30f, 0.59f, 0.11f)[i % 5] else if (i == 18) 1f else 0f }))

/** One page, drawn lazily. The caller decides the shape, normally with the page's aspect ratio. */
@Composable
fun PageImage(file: File, page: Int, modifier: Modifier = Modifier, rotation: Int = 0, description: String? = "Page ${page + 1}", gray: Boolean = false, keep: Boolean = false) {
    val pdf = LocalPdf.current
    var width by remember { mutableIntStateOf(0) }
    // With [keep] the old picture stays until the page of a newer file is drawn.
    var bitmap by remember(if (keep) null else file, page) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file, page, width, rotation % 180) {
        if (width > 0) pdf.page(file, page, width)?.let { bitmap = it }
    }
    Canvas(
        modifier.background(Color.White).onSizeChanged { width = bucket(if (rotation % 180 == 0) it.width else it.height) }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
    ) {
        bitmap?.let { drawPage(it, Rect(0f, 0f, size.width, size.height), rotation, if (gray) Gray else null) }
    }
}

/** Picture with its edits applied, fitted into the available space. */
@Composable
fun EditedImage(item: ImageItem, modifier: Modifier = Modifier, side: Int = 480, fill: Boolean = false) {
    val pdf = LocalPdf.current
    var bitmap by remember(item.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.path, item.edits, side) { bitmap = pdf.image(item, side) ?: bitmap }
    Canvas(modifier.semantics { contentDescription = item.name }) {
        val b = bitmap ?: return@Canvas
        val k = if (fill) max(size.width / b.width, size.height / b.height) else min(size.width / b.width, size.height / b.height)
        val w = b.width * k
        val h = b.height * k
        drawPage(b, Rect((size.width - w) / 2, (size.height - h) / 2, (size.width + w) / 2, (size.height + h) / 2))
    }
}

internal fun ImageItem.unedited() = copy(edits = ImageEdits.NONE)

/** Part of a page drawn at full screen resolution. [area] is in page fractions. */
class Patch(val page: Int, val area: Rect, val bitmap: Bitmap)

class VisiblePage(val page: Int, /** Page rectangle in viewport pixels. */ val rect: Rect)

/**
 * Pictures for a zoomable view: a full page at moderate size, always available while moving, and a sharp patch of just
 * the visible part once the view rests.
 */
@Stable
class PageTiles(private val pdf: PdfSessions, private val file: File) {
    private val base = mutableStateMapOf<Int, Bitmap>()
    private var patches by mutableStateOf<List<Patch>>(emptyList())

    suspend fun load(visible: List<VisiblePage>, ahead: List<Int>, viewport: IntSize, baseWidth: Int) {
        val keep = visible.map { it.page }.toSet() + ahead
        base.keys.filter { it !in keep }.forEach { base.remove(it) }
        for (v in visible) if (base[v.page] == null) pdf.page(file, v.page, baseWidth)?.let { base[v.page] = it }
        delay(90)
        val view = Rect(0f, 0f, viewport.width.toFloat(), viewport.height.toFloat())
        patches = visible.filter { it.rect.width > baseWidth * 1.08f }.mapNotNull { v ->
            val part = v.rect.intersect(view)
            if (part.width < 2 || part.height < 2) return@mapNotNull null
            try {
                pdf.use(file) { s ->
                    val b = Bitmap.createBitmap(part.width.roundToInt(), part.height.roundToInt(), Bitmap.Config.ARGB_8888)
                    b.eraseColor(android.graphics.Color.WHITE)
                    s.render(v.page, b, (v.rect.left - part.left).roundToInt(), (v.rect.top - part.top).roundToInt(), v.rect.width.roundToInt(), v.rect.height.roundToInt())
                    Patch(v.page, Rect(
                        (part.left - v.rect.left) / v.rect.width, (part.top - v.rect.top) / v.rect.height,
                        (part.right - v.rect.left) / v.rect.width, (part.bottom - v.rect.top) / v.rect.height,
                    ), b)
                }
            } catch (_: PdfMasterException) {
                null
            } catch (_: OutOfMemoryError) {
                pdf.trim()
                null
            }
        }
        for (p in ahead) if (base[p] == null) pdf.page(file, p, baseWidth)?.let { base[p] = it }
    }

    fun draw(scope: DrawScope, v: VisiblePage) = with(scope) {
        drawRect(Color.White, v.rect.topLeft, v.rect.size)
        base[v.page]?.let { drawPage(it, v.rect) }
        for (p in patches) if (p.page == v.page) {
            drawPage(p.bitmap, Rect(
                v.rect.left + p.area.left * v.rect.width, v.rect.top + p.area.top * v.rect.height,
                v.rect.left + p.area.right * v.rect.width, v.rect.top + p.area.bottom * v.rect.height,
            ))
        }
    }

    fun isLoaded(page: Int) = base[page] != null
}

/** Placeholder behind things that load. */
@Composable
internal fun PaperBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(Color.White)) { Box(Modifier.fillMaxSize()) { content() } }
}
