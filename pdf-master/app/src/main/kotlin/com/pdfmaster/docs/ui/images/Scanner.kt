package com.pdfmaster.docs.ui.images

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.util.Size
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pdfmaster.core.domain.EdgeDetector
import com.pdfmaster.core.domain.Quad
import com.pdfmaster.docs.ui.EditedImage
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.theme.Space
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.min

@Composable
fun ScannerCamera(vm: ImagesViewModel, photos: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(granted()) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        refused = !it
    }
    LaunchedEffect(Unit) { if (!allowed && !refused) ask.launch(Manifest.permission.CAMERA) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = granted() }
    BackHandler(onBack = onClose)
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    // Photos chosen from here belong on the review screen.
    val before = remember { vm.images.size }
    if (allowed) {
        CameraView(vm, photos, onClose)
    } else {
        LaunchedEffect(vm.images.size, vm.loading) { if (vm.images.size > before && vm.loading == 0) onClose() }
        AppScaffold("Scan document", onClose) { p ->
            EmptyState(Icons.Rounded.PhotoCamera, "Camera access is needed to scan", "The camera is only used while this screen is open. You can also turn existing photos into scans.", Modifier.padding(p).padding(top = 48.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
                    PrimaryButton("Allow camera", {
                        // After a second refusal Android no longer shows its dialog, only the settings page helps.
                        if (refused && activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false) {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        } else ask.launch(Manifest.permission.CAMERA)
                    })
                    TonalButton("Use photos instead", photos, icon = Icons.Rounded.PhotoLibrary)
                }
            }
        }
    }
}

@Composable
private fun CameraView(vm: ImagesViewModel, photos: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
    val capture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setJpegQuality(95)
            .setResolutionSelector(
                ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    // Enough for 300 dpi on A4 without exhausting small devices.
                    .setResolutionStrategy(ResolutionStrategy(Size(3264, 2448), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build(),
            ).build()
    }
    val worker = remember { Executors.newSingleThreadExecutor() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var quad by remember { mutableStateOf<Quad?>(null) }
    var ratio by remember { mutableStateOf(0.75f) }
    var torch by remember { mutableStateOf(false) }
    var taking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var restarts by remember { mutableStateOf(0) }

    LaunchedEffect(owner, restarts) {
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            val preview = Preview.Builder().setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()).build()
            preview.surfaceProvider = view.surfaceProvider
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO))
                        .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build(),
                ).build()
            var next = 0L
            analysis.setAnalyzer(worker) { img ->
                img.use {
                    val start = SystemClock.elapsedRealtime()
                    // A photo that is being taken or straightened needs the processor more than the live outline does.
                    if (start < next || taking || vm.loading > 0) return@use
                    val (q, r) = analyse(it)
                    quad = q
                    ratio = r
                    // Slow phones get longer breaks, so that the search never occupies the processor all the time.
                    val end = SystemClock.elapsedRealtime()
                    next = end + maxOf(200L, 2 * (end - start))
                }
            }
            provider.unbindAll()
            val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            camera = provider.bindToLifecycle(owner, selector, preview, capture, analysis)
            failed = false
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // Only this screen uses the camera, so everything can be released.
            runCatching { ProcessCameraProvider.getInstance(context).let { f -> if (f.isDone) f.get().unbindAll() } }
            worker.shutdown()
        }
    }

    // A camera that stopped answering would leave the shutter waiting forever. Closing it ends the photo with an
    // error, which shows the message, and then the camera starts again.
    LaunchedEffect(taking) {
        if (!taking) return@LaunchedEffect
        // Real time, whatever clock drives the screen's animations.
        withContext(Dispatchers.Main) { delay(CAMERA_TIMEOUT_MS) }
        runCatching { ProcessCameraProvider.awaitInstance(context).unbindAll() }
        restarts++
    }

    fun shoot() {
        if (taking) return
        taking = true
        capture.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
        val file = vm.newCapture()
        capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                taking = false
                vm.captured(file)
            }

            override fun onError(e: ImageCaptureException) {
                taking = false
                file.delete()
                vm.message = UserMessage("The photo wasn’t taken", "The camera reported a problem. Try again.")
            }
        })
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Rounded.Close, "Close camera", onDone, tint = Color.White)
            Text(
                if (failed) "Camera not available" else if (quad != null) "Paper found" else "Place the paper on a darker surface",
                Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (camera?.cameraInfo?.hasFlashUnit() == true) ActionIcon(if (torch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, if (torch) "Turn light off" else "Turn light on", {
                torch = !torch
                camera?.cameraControl?.enableTorch(torch)
            }, tint = Color.White) else Box(Modifier.size(Space.touch))
        }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            if (failed) {
                Text("This device has no usable camera, or another app is using it.\nYou can still scan from photos.", color = Color.White, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            } else {
                AndroidView({ view }, Modifier.fillMaxSize())
                val accent = MaterialTheme.colorScheme.secondary
                Canvas(Modifier.fillMaxSize()) {
                    val q = quad ?: return@Canvas
                    val w = min(size.width, size.height * ratio)
                    val h = w / ratio
                    val o = Offset((size.width - w) / 2, (size.height - h) / 2)
                    val path = Path()
                    q.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(o.x + p.x * w, o.y + p.y * h) else path.lineTo(o.x + p.x * w, o.y + p.y * h) }
                    path.close()
                    drawPath(path, accent.copy(alpha = 0.22f))
                    drawPath(path, accent, style = Stroke(3.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.l), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            ActionIcon(Icons.Rounded.PhotoLibrary, "Add photos", photos, tint = Color.White)
            Box(
                Modifier.size(76.dp).border(4.dp, Color.White, CircleShape).padding(8.dp).clip(CircleShape).background(if (failed) Color.Gray else Color.White)
                    .clickable(!taking && !failed, "Take photo", Role.Button) { shoot() }
                    .semantics { contentDescription = "Take photo" },
                Alignment.Center,
            ) { if (taking) CircularProgressIndicator(Modifier.size(28.dp)) }
            Column(
                Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = vm.images.isNotEmpty(), onClickLabel = "Review pages", role = Role.Button, onClick = onDone).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(48.dp), Alignment.Center) {
                    vm.images.lastOrNull()?.let { EditedImage(it, Modifier.fillMaxSize(), 320) }
                    if (vm.loading > 0) CircularProgressIndicator(Modifier.size(24.dp), color = Color.White)
                }
                Text(if (vm.images.isEmpty()) "No pages" else "Done (${vm.images.size})", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private const val CAMERA_TIMEOUT_MS = 30_000L

/** Looks for paper in a small greyscale copy of a camera frame. Also returns the upright width/height ratio. */
private fun analyse(img: ImageProxy): Pair<Quad?, Float> {
    val plane = img.planes[0]
    val step = maxOf(1, maxOf(img.width, img.height) / 240)
    val w = img.width / step
    val h = img.height / step
    val rot = img.imageInfo.rotationDegrees
    val (uw, uh) = if (rot % 180 == 0) w to h else h to w
    val buf = plane.buffer
    val out = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val v = buf.get(y * step * plane.rowStride + x * step * plane.pixelStride).toInt() and 0xFF
        val i = when (rot) {
            90 -> x * uw + (uw - 1 - y)
            180 -> (uh - 1 - y) * uw + (uw - 1 - x)
            270 -> (uh - 1 - x) * uw + y
            else -> y * uw + x
        }
        out[i] = v
    }
    return runCatching { EdgeDetector.detect(out, uw, uh) }.getOrNull() to uw / uh.toFloat()
}
