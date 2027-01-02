package com.pdfmaster.docs.ui.job

import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.gestures.Orientation as DragDirection
import androidx.compose.foundation.text.selection.SelectionContainer
import android.content.ClipData
import android.content.ClipboardManager
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.AppJson
import com.pdfmaster.core.domain.JobResult
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.JobEntity
import com.pdfmaster.docs.data.JobStatus
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceChip
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PdfPreviewCanvas
import com.pdfmaster.docs.ui.components.Pill
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.ProcessingIndicator
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocumentRow
import com.pdfmaster.docs.ui.tools.SizeGauge
import com.pdfmaster.docs.ui.tools.pages
import com.pdfmaster.docs.work.JobQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.serializer

/** A job together with the files it produced that still exist. */
data class JobView(val job: JobEntity, val result: JobResult?, val files: List<DocumentEntity>)

@HiltViewModel
class JobViewModel @Inject constructor(saved: SavedStateHandle, private val queue: JobQueue, val documents: DocumentRepository, private val settings: SettingsStore) : ViewModel() {
    val noticeAsked = settings.noticeAsked.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    fun noticeAnswered() { viewModelScope.launch { settings.setNoticeAsked() } }

    private val batch: String = saved["batch"]!!
    /** Output paths change when a file is renamed, so files are followed by their database entry once seen. */
    private val known = HashMap<String, String>()
    var message by mutableStateOf<UserMessage?>(null)

    val jobs = combine(queue.observe(batch), documents.all) { jobs, docs ->
        val byPath = docs.associateBy { it.path }
        val byId = docs.associateBy { it.id }
        jobs.map { j ->
            val r = j.result?.let { runCatching { AppJson.decodeFromString(JobResult.serializer(), it) }.getOrNull() }
            JobView(j, r, r?.outputs.orEmpty().mapNotNull { o ->
                (known[o.path]?.let(byId::get) ?: byPath[o.path]?.also { known[o.path] = it.id })?.takeIf { it.trashedAt == null }
            })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun cancel(id: String) { viewModelScope.launch { queue.cancel(id) } }
    fun cancelAll() { viewModelScope.launch { queue.cancelBatch(batch) } }
    fun retry(id: String) { viewModelScope.launch { queue.retry(id) } }
    fun rename(id: String, name: String) {
        viewModelScope.launch {
            try {
                documents.rename(id, name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = Errors.describe(e)
            }
        }
    }
}

@Composable
fun JobScreen(ads: Ads, vm: JobViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val activity = LocalActivity.current
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    val list = jobs
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    if (list == null) return AppScaffold("", nav::back) { p -> LoadingState("", Modifier.padding(p)) }
    if (list.isEmpty()) return AppScaffold("Result", nav::back) { p ->
        com.pdfmaster.docs.ui.components.ErrorState(UserMessage("No longer available", "Finished jobs are forgotten after a week. Your files are still in Files."), Modifier.padding(p)) { PrimaryButton("Home", nav::home) }
    }
    val open = list.count { it.job.status == JobStatus.QUEUED || it.job.status == JobStatus.RUNNING }
    val failed = list.count { it.job.status == JobStatus.FAILED }
    val cancelled = list.count { it.job.status == JobStatus.CANCELLED }
    val files = list.flatMap { it.files }
    val done = open == 0
    LaunchedEffect(done) { if (done && files.isNotEmpty()) activity?.let(ads::prepare) }
    val title = Tool.of(list[0].job.tool)?.title ?: "Result"
    files.firstOrNull { it.id == renaming }?.let { f ->
        TextDialog("Rename", "File name", f.name.substringBeforeLast('.'), "Rename", { vm.rename(f.id, it); renaming = null }, { renaming = null })
    }

    AppScaffold(title, nav::back, actions = {
        if (done) TextButton({ ads.afterResult(activity, nav::home) }, Modifier.testTag("done")) { Text("Done") }
    }) { p ->
        Box(Modifier.fillMaxSize().padding(p), Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = Space.column).testTag("job"), contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                if (list.size == 1) {
                    item { Single(list[0], vm, { renaming = it }) }
                } else {
                    item {
                        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Space.s)) {
                            Text(
                                if (!done) "${list.size - open} of ${list.size} done" else "${list.size - failed - cancelled} of ${list.size} finished" + (if (failed > 0) ", $failed failed" else "") + if (cancelled > 0) ", $cancelled canceled" else "",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (!done) {
                                LinearProgressIndicator({ (list.size - open) / list.size.toFloat() }, Modifier.fillMaxWidth())
                                Text("You can leave this screen. The work continues.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                SecondaryButton("Cancel all", vm::cancelAll, icon = Ic.Close)
                            } else if (files.size > 1) SaveShare(files)
                        }
                    }
                    items(list, { it.job.id }) { Several(it, vm, { renaming = it }) }
                }
            }
        }
    }
}

@Composable
private fun SaveShare(files: List<DocumentEntity>) {
    val nav = LocalNavigator.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(Space.m)) {
        PrimaryButton(if (files.size == 1) "Save to device" else "Save all to folder", { nav.save(files.map { it.id }) }, Modifier.weight(1f).testTag("save"), Ic.Save)
        // Android limits how many files fit into one share action.
        SecondaryButton("Share", { nav.share(files.map { it.id }) }, Modifier.weight(0.7f).fillMaxHeight().testTag("share"), Ic.Share, files.size <= 100)
    }
}

@Composable
private fun Single(v: JobView, vm: JobViewModel, rename: (String) -> Unit) {
    val nav = LocalNavigator.current
    val j = v.job
    val tool = Tool.of(j.tool) ?: Tool.ORGANIZE
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(Space.l), Alignment.CenterHorizontally) {
        when (j.status) {
            JobStatus.QUEUED, JobStatus.RUNNING -> {
                Spacer(Modifier.height(Space.xl))
                IconBadge(tool.icon, tool.accent(), 88.dp)
                Text(if (j.status == JobStatus.QUEUED) "Waiting to start" else "Working on it", style = MaterialTheme.typography.headlineSmall)
                Panel { ProcessingIndicator(j.title, j.done, j.total, Modifier.padding(Space.l), "You can leave this screen. The work continues.") }
                SecondaryButton("Cancel", { vm.cancel(j.id) }, icon = Ic.Close)
                AskForNotice(vm)
            }
            JobStatus.FAILED -> {
                val m = Errors.describe(j.error, j.errorDetail)
                StateMark(Ic.Error, MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
                Text(m.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(m.body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                PrimaryButton("Try again", { vm.retry(j.id) }, icon = Ic.Refresh)
                SecondaryButton("Back to settings", nav::back)
            }
            JobStatus.CANCELLED -> {
                StateMark(Ic.Close, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                Text("Canceled", style = MaterialTheme.typography.headlineSmall)
                Text("No file was created. Your original is unchanged.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                PrimaryButton("Start again", { vm.retry(j.id) }, icon = Ic.Refresh)
                SecondaryButton("Back to settings", nav::back)
            }
            JobStatus.SUCCEEDED -> Finished(v, vm, rename)
        }
    }
}

/** Offered only when a job takes a while, and only once. */
@Composable
private fun AskForNotice(vm: JobViewModel) {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val asked by vm.noticeAsked.collectAsStateWithLifecycle()
    var long by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.noticeAnswered() }
    LaunchedEffect(Unit) { delay(15_000); long = true }
    if (!long || asked || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
    SettingsCard("This takes a while") {
        Text("PDF Master can tell you when the file is ready. It sends no other notifications.", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            SecondaryButton("Tell me", { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }, icon = Ic.Check)
            TextButton(vm::noticeAnswered) { Text("No, thanks") }
        }
    }
}

@Composable
private fun StateMark(icon: ImageVector, ink: Color, soft: Color) = Box(Modifier.padding(top = Space.xl).size(80.dp).background(soft, CircleShape), Alignment.Center) { Icon(icon, null, Modifier.size(44.dp), ink) }

/** Shown only when the output exists and was reopened successfully by the job. */
@Composable
private fun SuccessResultCard(title: String, name: String?, facts: String?, onRename: (() -> Unit)?) {
    val grow = remember { Animatable(0.6f) }
    val ring = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(0.45f, 380f)) }
    LaunchedEffect(Unit) { ring.animateTo(1f, tween(620, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxWidth().glass(GlassShape.panel, wash = MaterialTheme.extra.success.copy(alpha = 0.13f))) {
        Row(Modifier.padding(Space.l), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
            val ink = MaterialTheme.extra.success
            Box(Modifier.size(56.dp).drawBehind {
                // A ring that opens once around the mark.
                drawCircle(ink.copy(alpha = 0.28f * (1f - ring.value)), size.minDimension / 2 * (0.7f + 0.75f * ring.value), style = Stroke(3.dp.toPx()))
                drawCircle(ink.copy(alpha = 0.14f))
            }, Alignment.Center) { Icon(Ic.CheckCircle, null, Modifier.size(36.dp).graphicsLayer { scaleX = grow.value; scaleY = grow.value }, ink) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (name != null) Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (facts != null) Text(facts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onRename != null) ActionIcon(Ic.Edit, "Rename", onRename)
        }
    }
}

@Composable
private fun Finished(v: JobView, vm: JobViewModel, rename: (String) -> Unit) {
    val nav = LocalNavigator.current
    val r = v.result ?: return
    val first = v.files.firstOrNull()
    if (r.outputs.isEmpty()) {
        // For example a document that could not be made smaller: nothing was produced, and that is said plainly.
        StateMark(Ic.Info, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        Text("No new file needed", style = MaterialTheme.typography.headlineSmall)
        r.notes.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
        SecondaryButton("Back to settings", nav::back)
        return
    }
    if (first == null) {
        Text("The result was moved to the trash or deleted.", Modifier.padding(top = 48.dp), style = MaterialTheme.typography.bodyLarge)
        return
    }
    val one = v.files.size == 1
    val open = { f: DocumentEntity -> if (f.isPdf) nav.viewer(f.id) else nav.openExternally(f.id) }
    SuccessResultCard(
        if (one) "Your file is ready" else "${v.files.size} files are ready", first.name.takeIf { one },
        listOfNotNull(if (one && first.pages > 0) pages(first.pages) else null, Sizes.format(v.files.sumOf { it.bytes })).joinToString(" · "), if (one) ({ rename(first.id) }) else null,
    )
    SaveShare(v.files)
    if (one) Preview(first, r, vm.documents)
    if (v.job.tool == Tool.COMPRESS.name && r.originalBytes > 0) SettingsCard("Saved ${(100 - r.outputs.sumOf { it.bytes } * 100f / r.originalBytes).roundToInt().coerceAtLeast(1)}%") {
        SizeGauge(r.originalBytes, r.outputs.sumOf { it.bytes }, "New", from = "Original")
    }
    r.notes.forEach { Notice(it) }
    if (one) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m)) {
            SecondaryButton("Open", { open(first) }, Modifier.weight(1f), if (first.isPdf) Ic.Eye else Ic.OpenExternal)
            SecondaryButton("Rename", { rename(first.id) }, Modifier.weight(1f), Ic.Edit)
        }
        if (first.isPdf && first.pages > 0) {
            SectionHeader("Continue with")
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s), Arrangement.spacedBy(Space.s)) {
                for (t in listOf(Tool.ANNOTATE, Tool.ORGANIZE, Tool.COMPRESS, Tool.PROTECT, Tool.NUMBERS, Tool.SIGN).filter { it.name != v.job.tool }) ChoiceChip(t.title, false, icon = t.icon) { nav.tool(t, first.id) }
            }
        }
    }
    Text("Also kept in Files until you delete it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (!one) for (f in v.files.take(50)) DocumentRow(f, vm.documents, { open(f) })
    if (v.files.size > 50) Text("and ${v.files.size - 50} more in Files", style = MaterialTheme.typography.bodyMedium)
}

/** The real output: pages to swipe through, a comparison with the original where that helps, or the text itself. */
@Composable
private fun Preview(d: DocumentEntity, r: JobResult, repo: DocumentRepository) {
    val shown by produceState<Pair<File?, Boolean>>(null to false, d.id, d.path) { value = repo.viewable(d) to true }
    val file = shown.first
    if (file == null) {
        if (shown.second && d.isPdf) Notice("The pages are protected. Open the file and enter its password to see them.")
        return
    }
    val frame = Modifier.fillMaxWidth().height(440.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.extra.canvas)
    val pdf = LocalPdf.current
    when {
        d.isPdf && d.pages > 0 -> {
            val sizes by produceState<List<SizePt>?>(null, file) { value = runCatching { pdf.sizes(file) }.getOrNull() }
            val before by produceState<File?>(null, r.originalPath) { value = withContext(Dispatchers.IO) { r.originalPath?.let(::File)?.takeIf { it.isFile } } }
            var compare by rememberSaveable { mutableStateOf(true) }
            val original = before
            if (original != null) ChoiceRow(listOf(true, false), compare, { if (it) "Compare with original" else "Result only" }, { compare = it })
            Box(frame) {
                sizes?.let { s ->
                    PreviewPager(s.size, { s[it].run { width / height } }, { "Page ${it + 1} of ${s.size}" }) { i ->
                        if (original != null && compare) ComparePages(original, file, i) else PageImage(file, i, Modifier.fillMaxSize())
                    }
                } ?: LoadingState("")
            }
        }
        d.mime.startsWith("image/") -> {
            val b by produceState<Bitmap?>(null, file) { value = pdf.picture(file, 1080) }
            b?.let { Box(frame, Alignment.Center) { PdfPreviewCanvas(it.width / it.height.toFloat()) { Image(it.asImageBitmap(), d.name, Modifier.fillMaxSize()) } } }
        }
        d.mime.startsWith("text/") -> {
            val text by produceState("", file) { value = withContext(Dispatchers.IO) { runCatching { file.reader().use { x -> CharArray(MAX_TEXT).let { String(it, 0, x.read(it).coerceAtLeast(0)) } } }.getOrDefault("") } }
            val clip = LocalContext.current.getSystemService(ClipboardManager::class.java)
            SettingsCard("Text") {
                SelectionContainer { Text(text.ifBlank { "No text was found." }, Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodyMedium) }
                if (text.length == MAX_TEXT) Text("This is the beginning. The file contains everything.", style = MaterialTheme.typography.bodySmall)
                SecondaryButton("Copy text", { clip.setPrimaryClip(ClipData.newPlainText("Text", text)) }, icon = Ic.Copy, enabled = text.isNotBlank())
            }
        }
    }
}

private const val MAX_TEXT = 20_000

/** Original on the left of a line that can be dragged, result on the right. */
@Composable
private fun ComparePages(before: File, after: File, page: Int) {
    var at by rememberSaveable { mutableFloatStateOf(0.5f) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth
        PageImage(after, page, Modifier.fillMaxSize(), description = "Result, page ${page + 1}")
        PageImage(before, page, Modifier.fillMaxSize().drawWithContent { clipRect(right = size.width * at) { this@drawWithContent.drawContent() } }, description = "Original, page ${page + 1}")
        Pill("Original", Modifier.align(Alignment.TopStart).padding(6.dp))
        Pill("New", Modifier.align(Alignment.TopEnd).padding(6.dp))
        Box(
            Modifier.fillMaxHeight().width(Space.touch).offset { IntOffset((w * at).roundToInt() - 24.dp.roundToPx(), 0) }
                .draggable(rememberDraggableState { at = (at + it / w).coerceIn(0f, 1f) }, DragDirection.Horizontal)
                .semantics { contentDescription = "Comparison line"; stateDescription = "${(at * 100).roundToInt()}% original" },
            Alignment.Center,
        ) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) { Icon(Ic.Compare, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

@Composable
private fun Several(v: JobView, vm: JobViewModel, rename: (String) -> Unit) {
    val nav = LocalNavigator.current
    val j = v.job
    Panel {
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                when (j.status) {
                    JobStatus.SUCCEEDED -> Icon(Ic.CheckCircle, "Finished", tint = MaterialTheme.extra.success)
                    JobStatus.FAILED -> Icon(Ic.Error, "Failed", tint = MaterialTheme.colorScheme.error)
                    else -> {}
                }
                Text(j.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                when (j.status) {
                    JobStatus.QUEUED, JobStatus.RUNNING -> TextButton({ vm.cancel(j.id) }) { Text("Cancel") }
                    JobStatus.FAILED, JobStatus.CANCELLED -> TextButton({ vm.retry(j.id) }) { Text("Try again") }
                    JobStatus.SUCCEEDED -> v.files.singleOrNull()?.let { f -> TextButton({ if (f.isPdf) nav.viewer(f.id) else nav.openExternally(f.id) }) { Text("Open") } }
                }
            }
            when (j.status) {
                JobStatus.QUEUED -> Text("Waiting", style = MaterialTheme.typography.bodySmall)
                JobStatus.RUNNING -> if (j.total > 0) LinearProgressIndicator({ (j.done / j.total.toFloat()).coerceIn(0f, 1f) }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
                JobStatus.CANCELLED -> Text("Canceled", style = MaterialTheme.typography.bodySmall)
                JobStatus.FAILED -> Errors.describe(j.error, j.errorDetail).let { Text("${it.title}. ${it.body}", style = MaterialTheme.typography.bodySmall) }
                JobStatus.SUCCEEDED -> {
                    val size = v.result?.outputs.orEmpty().sumOf { it.bytes }
                    val before = v.result?.originalBytes ?: 0
                    val text = if (v.result?.outputs.isNullOrEmpty()) null else if (j.tool == Tool.BATCH.name && before > 0) "${v.files.size} ${if (v.files.size == 1) "file" else "files"}, ${Sizes.format(before)} → ${Sizes.format(size)}" else "${v.files.size} ${if (v.files.size == 1) "file" else "files"}, ${Sizes.format(size)}"
                    (listOfNotNull(text) + v.result?.notes.orEmpty()).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
