package com.pdfmaster.docs.ui.theme

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BlurMaskFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** How much of the glass look this device and this moment allow. */
enum class GlassLevel {
    /** Translucent surfaces; what floats over scrolling content also blurs it. */
    FULL,
    /** The same surfaces without live blur, for Android before 12, simple devices and battery saver. */
    SIMPLE,
    /** Opaque surfaces with plain borders, for people who turn transparency off. */
    SOLID,
}

val LocalGlass = staticCompositionLocalOf { GlassLevel.SIMPLE }

/** One kind of glass: its body from top to bottom, and its rim from the lit to the shaded corner. */
@Immutable
data class GlassTint(val top: Color, val bottom: Color, val lit: Color, val mid: Color, val shade: Color, val shadow: Color)

/** [card] lies on the backdrop, [float] hovers over content without blur, [blurred] hovers with blur, [inset] is pressed into another glass. */
@Immutable
data class GlassColors(val card: GlassTint, val float: GlassTint, val blurred: GlassTint, val inset: GlassTint, val sheet: Color, val base: Color, val baseEnd: Color, val glows: List<Glow>)

/** A soft light in the backdrop, in fractions of the window. */
@Immutable
data class Glow(val color: Color, val x: Float, val y: Float, val r: Float)

internal val LightGlass = GlassColors(
    card = GlassTint(Color(0xE6FFFFFF), Color(0xB8FFFFFF), Color.White, Color(0xCCFFFFFF), Color(0x66B4C4DE), Color(0x1F1B3A75)),
    float = GlassTint(Color(0xFAFFFFFF), Color(0xF2F5F8FE), Color.White, Color(0xFFFFFFFF), Color(0x80B4C4DE), Color(0x33142A55)),
    blurred = GlassTint(Color(0xD1FFFFFF), Color(0xBDF6F9FF), Color.White, Color(0x99FFFFFF), Color(0x80B9C8E0), Color(0x33142A55)),
    inset = GlassTint(Color(0x9EE3EAF6), Color(0x8CE9EFF9), Color(0x80C9D5E8), Color(0x59CFDAEB), Color(0xB3FFFFFF), Color.Transparent),
    sheet = Color(0xDBFFFFFF), base = Color(0xFFF7F9FD), baseEnd = Color(0xFFE9EEF7),
    glows = listOf(Glow(Color(0x8CBFD6FF), 0.95f, 0.02f, 0.75f), Glow(Color(0x66D9D2FF), -0.1f, 0.38f, 0.7f), Glow(Color(0x66BFE6F2), 1.05f, 0.72f, 0.7f), Glow(Color(0x40FFE1CC), 0.1f, 1.02f, 0.6f)),
)
internal val DarkGlass = GlassColors(
    card = GlassTint(Color(0x2E9DB4E0), Color(0x1A8AA3D4), Color(0x52D6E4FF), Color(0x1FC4D6FA), Color(0x147F9BD1), Color(0x52000000)),
    float = GlassTint(Color(0xF7253453), Color(0xF7192540), Color(0x66DCE8FF), Color(0x24C4D6FA), Color(0x339DB4E0), Color(0x80000000)),
    blurred = GlassTint(Color(0xD6243352), Color(0xD6172239), Color(0x66DCE8FF), Color(0x24C4D6FA), Color(0x339DB4E0), Color(0x80000000)),
    inset = GlassTint(Color(0x4D060B16), Color(0x3D0A1120), Color(0x33000000), Color(0x149DB4E0), Color(0x299DB4E0), Color.Transparent),
    sheet = Color(0xE6172239), base = Color(0xFF0D1526), baseEnd = Color(0xFF080E1B),
    glows = listOf(Glow(Color(0x8F1C458F), 0.95f, 0.0f, 0.75f), Glow(Color(0x66372C74), -0.1f, 0.42f, 0.7f), Glow(Color(0x57104C5E), 1.05f, 0.8f, 0.7f)),
)

/** Reads what the device can do; follows battery saver while the app is open. */
@Composable
fun rememberGlassLevel(solid: Boolean): GlassLevel {
    val context = LocalContext.current
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var saving by remember { mutableStateOf(power?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { saving = power?.isPowerSaveMode == true } }
        androidx.core.content.ContextCompat.registerReceiver(context, r, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(r) }
    }
    val simple = remember { Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true }
    return if (solid) GlassLevel.SOLID else if (simple || saving) GlassLevel.SIMPLE else GlassLevel.FULL
}

// -------------------------------------------------------------------- backdrop

/** The light behind the glass, painted once in small. The screen stretches it, so a frame costs one picture. */
private fun paintBackdrop(g: GlassColors): ImageBitmap {
    val w = 72
    val h = 144
    val b = ImageBitmap(w, h)
    val s = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
    s.draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b), Size(w.toFloat(), h.toFloat())) {
        drawRect(Brush.verticalGradient(listOf(g.base, g.baseEnd)))
        for (l in g.glows) drawRect(Brush.radialGradient(0f to l.color, 0.5f to l.color.copy(alpha = l.color.alpha * 0.38f), 1f to l.color.copy(alpha = 0f), center = Offset(l.x * w, l.y * h), radius = l.r * h * 0.62f))
    }
    return b
}

internal val LocalBackdrop = staticCompositionLocalOf<ImageBitmap?> { null }

@Composable
internal fun rememberBackdrop(g: GlassColors, level: GlassLevel): ImageBitmap? = remember(g, level) { if (level == GlassLevel.SOLID) null else paintBackdrop(g) }

/** Fills a screen with the backdrop. It hangs still in the window while screens slide over it. */
@Composable
fun Modifier.backdrop(): Modifier {
    val picture = LocalBackdrop.current
    val plain = MaterialTheme.colorScheme.background
    if (picture == null) return drawBehind { drawRect(plain) }
    val window = LocalWindowInfo.current.containerSize
    val at = remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { at.value = it.positionInRoot() }.drawBehind {
        val o = at.value
        val w = maxOf(window.width, size.width.roundToInt())
        val h = maxOf(window.height, size.height.roundToInt())
        // One pixel more than needed hides the seam that stretching can leave at the edge.
        within { drawImage(picture, IntOffset.Zero, IntSize(picture.width, picture.height), IntOffset(-o.x.roundToInt(), -o.y.roundToInt()), IntSize(w + 1, h + 1)) }
    }
}

private inline fun DrawScope.within(block: DrawScope.() -> Unit) { drawContext.canvas.save(); drawContext.canvas.clipRect(0f, 0f, size.width, size.height); block(); drawContext.canvas.restore() }

// -------------------------------------------------------------------- glass

enum class Glass { CARD, FLOAT, INSET }

/** A body of glass behind the content: translucent from top to bottom, a rim that catches light at the top left, and a soft shadow. */
@Composable
fun Modifier.glass(shape: Shape, kind: Glass = Glass.CARD, wash: Color = Color.Unspecified, scene: GlassScene? = null): Modifier {
    val g = MaterialTheme.extra.glass
    val c = MaterialTheme.colorScheme
    if (LocalGlass.current == GlassLevel.SOLID) {
        val fill = if (kind == Glass.INSET) c.surfaceContainerHigh else c.surfaceContainerLow
        return drawWithCache {
            val o = shape.createOutline(size, layoutDirection, this)
            onDrawBehind {
                if (size.minDimension <= 0f) return@onDrawBehind
                drawOutline(o, fill)
                if (wash != Color.Unspecified) drawOutline(o, wash)
                if (kind != Glass.INSET) rim(o, SolidRim(c.outlineVariant))
            }
        }
    }
    val blur = if (scene != null) rememberGraphicsLayer() else null
    val at = remember { mutableStateOf(Offset.Zero) }
    val base = if (scene != null) onGloballyPositioned { at.value = it.positionInRoot() } else this
    return base.drawWithCache {
        val o = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(o) }
        val tint = when (kind) { Glass.CARD -> g.card; Glass.FLOAT -> g.float; Glass.INSET -> g.inset }
        val rimBrush = rimOf(tint)
        val body = Brush.verticalGradient(listOf(tint.top, tint.bottom))
        val through = Brush.verticalGradient(listOf(g.blurred.top, g.blurred.bottom))
        val shadow = if (kind == Glass.INSET || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) null else shadowOf(tint.shadow, if (kind == Glass.FLOAT) 18.dp else 9.dp)
        val drop = (if (kind == Glass.FLOAT) 8.dp else 3.dp).toPx()
        onDrawBehind {
            if (size.minDimension <= 0f) return@onDrawBehind
            if (shadow != null) clipPath(path, ClipOp.Difference) { drawIntoCanvas { k -> k.save(); k.translate(0f, drop); k.nativeCanvas.drawPath(path.asAndroidPath(), shadow); k.restore() } }
            // Pictures taken without the graphics chip can't blur; they get the denser glass.
            val live = scene != null && blur != null && scene.ready && drawContext.canvas.nativeCanvas.isHardwareAccelerated
            if (live) clipPath(path) { behind(scene, blur, at.value) }
            drawOutline(o, if (live) through else body)
            if (wash != Color.Unspecified) drawOutline(o, wash)
            rim(o, rimBrush)
        }
    }
}

private fun SolidRim(c: Color) = Brush.verticalGradient(listOf(c, c))

private fun CacheDrawScope.rimOf(t: GlassTint) =
    Brush.linearGradient(0f to t.lit, 0.4f to t.mid, 0.75f to t.shade, 1f to t.lit.copy(alpha = t.lit.alpha * 0.7f), start = Offset.Zero, end = Offset(size.width, size.height))

private fun DrawScope.rim(o: Outline, brush: Brush) {
    val w = 1.dp.toPx()
    // Drawn just inside the edge, so that neighbours never cut it.
    when (o) {
        is Outline.Rounded -> {
            val r = o.roundRect
            val h = w / 2
            val p = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(r.left + h, r.top + h, r.right - h, r.bottom - h, in1(r.topLeftCornerRadius, h), in1(r.topRightCornerRadius, h), in1(r.bottomRightCornerRadius, h), in1(r.bottomLeftCornerRadius, h)))
            }
            drawPath(p, brush, style = Stroke(w))
        }
        else -> drawOutline(o, brush, style = Stroke(w))
    }
}
private fun in1(r: androidx.compose.ui.geometry.CornerRadius, h: Float) = androidx.compose.ui.geometry.CornerRadius((r.x - h).coerceAtLeast(0f), (r.y - h).coerceAtLeast(0f))

private fun CacheDrawScope.shadowOf(color: Color, radius: Dp) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toArgb()
    maskFilter = BlurMaskFilter(radius.toPx(), BlurMaskFilter.Blur.NORMAL)
}

// -------------------------------------------------------------------- live blur

/** Content that one floating glass blurs. Used only below the navigation bar, never over document pages. */
@Stable
class GlassScene internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal var ready by mutableStateOf(false)
}

/** Null when this device or the user's settings don't allow live blur. */
@Composable
fun rememberGlassScene(): GlassScene? {
    val layer = rememberGraphicsLayer()
    return if (LocalGlass.current == GlassLevel.FULL) remember(layer) { GlassScene(layer) } else null
}

fun Modifier.glassScene(s: GlassScene?): Modifier = if (s == null) this else onGloballyPositioned { s.origin = it.positionInRoot() }.drawWithContent { capture(s) }

private fun ContentDrawScope.capture(s: GlassScene) {
    if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) return drawContent()
    s.layer.record { this@capture.drawContent() }
    drawLayer(s.layer)
    if (!s.ready) s.ready = true
}

/** A little more colour keeps what shines through from looking gray. */
private val Vivid = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })

private fun DrawScope.behind(s: GlassScene, blur: GraphicsLayer, at: Offset) {
    val r = 22.dp.toPx()
    blur.renderEffect = BlurEffect(r, r, TileMode.Clamp)
    blur.colorFilter = Vivid
    blur.record(size = IntSize(size.width.roundToInt(), size.height.roundToInt())) { translate(s.origin.x - at.x, s.origin.y - at.y) { drawLayer(s.layer) } }
    drawLayer(blur)
}

/** Corners of glass parts. */
object GlassShape {
    val card = RoundedCornerShape(22.dp)
    val panel = RoundedCornerShape(28.dp)
    val chip = RoundedCornerShape(14.dp)
    val capsule = RoundedCornerShape(50)
    val circle = CircleShape
}
