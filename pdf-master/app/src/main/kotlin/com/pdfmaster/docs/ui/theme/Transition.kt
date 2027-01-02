package com.pdfmaster.docs.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Changes from one look to the next by fading out a picture of the old one. The screen itself is drawn in its new colors
 * once, instead of in every step of the change. Without animations the new look is there at once.
 */
@Composable
fun <T> Fade(target: T, content: @Composable (T) -> Unit) {
    var shown by remember { mutableStateOf(target) }
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    var wanted by remember { mutableStateOf(false) }
    val rest = remember { Animatable(0f) }
    val layer = rememberGraphicsLayer()
    val view = LocalView.current
    LaunchedEffect(target) {
        if (target != shown) {
            old = null
            if (view.isHardwareAccelerated && ValueAnimator.areAnimatorsEnabled()) try {
                wanted = true
                repeat(2) { withFrameNanos { } }
                old = withTimeoutOrNull(300) { layer.toImageBitmap() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Some devices can't take the picture. The change is then immediate.
            } finally { wanted = false }
            rest.snapTo(1f)
            shown = target
        }
        if (old != null) rest.animateTo(0f, tween(340))
        old = null
    }
    Box(Modifier.drawWithContent {
        if (wanted) keep(layer) else drawContent()
        old?.let { drawImage(it, alpha = rest.value) }
    }, propagateMinConstraints = true) { content(shown) }
}

private fun ContentDrawScope.keep(layer: GraphicsLayer) {
    if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated) return drawContent()
    layer.record { this@keep.drawContent() }
    drawLayer(layer)
}

/** Whether Android can blur what lies behind a dialog or sheet: from Android 12 on, and only where the phone offers it. */
@Composable
internal fun canBlurBehind(): Boolean {
    if (LocalGlass.current != GlassLevel.FULL || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val context = LocalContext.current
    return remember(context) { context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true }
}

/** Asks for that blur from inside of a dialog or sheet. */
@Composable
internal fun BlurBehind(radius: Int = 36) {
    val view = LocalView.current
    if (!canBlurBehind() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    LaunchedEffect(view) {
        val window = (view.parent as? DialogWindowProvider ?: view as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = window.attributes.apply { blurBehindRadius = radius }
    }
}
