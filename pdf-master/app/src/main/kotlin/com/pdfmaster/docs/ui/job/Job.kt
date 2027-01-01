package com.pdfmaster.docs.ui.job

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.AppJson
import com.pdfmaster.core.domain.JobResult
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.JobEntity
import com.pdfmaster.docs.data.JobStatus
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.PaperBox
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.LabeledAction
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocumentRow
import com.pdfmaster.docs.ui.tools.SizeFact
import com.pdfmaster.docs.work.JobQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** A job together with the files it produced that still exist. */
data class JobView(val job: JobEntity, val result: JobResult?, val files: List<DocumentEntity>)

@HiltViewModel
class JobViewModel @Inject constructor(saved: SavedStateHandle, private val queue: JobQueue, val documents: DocumentRepository) : ViewModel() {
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
                                if (!done) "${list.size - open} of ${list.size} done" else "${list.size - failed - cancelled} of ${list.size} finished" + (if (failed > 0) ", $failed failed" else "") + if (cancelled > 0) ", $cancelled cancelled" else "",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (!done) {
                                LinearProgressIndicator({ (list.size - open) / list.size.toFloat() }, Modifier.fillMaxWidth())
                                Text("You can leave this screen. The work continues.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TonalButton("Cancel all", vm::cancelAll, icon = Icons.Rounded.Close)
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
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m)) {
        PrimaryButton(if (files.size == 1) "Save to device" else "Save all to folder", { nav.save(files.map { it.id }) }, Modifier.weight(1f).testTag("save"), Icons.Rounded.SaveAlt)
        // Android limits how many files fit into one share action.
        TonalButton("Share", { nav.share(files.map { it.id }) }, Modifier.weight(0.7f).testTag("share"), Icons.Rounded.Share, files.size <= 100)
    }
}

@Composable
private fun Single(v: JobView, vm: JobViewModel, rename: (String) -> Unit) {
    val nav = LocalNavigator.current
    val j = v.job
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(Space.l), Alignment.CenterHorizontally) {
        when (j.status) {
            JobStatus.QUEUED, JobStatus.RUNNING -> {
                Text(if (j.status == JobStatus.QUEUED) "Waiting to start" else "Working on it", Modifier.padding(top = 48.dp), style = MaterialTheme.typography.titleLarge)
                Text(j.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                if (j.total > 0) {
                    LinearProgressIndicator({ (j.done / j.total.toFloat()).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                    Text("Step ${j.done} of ${j.total}", style = MaterialTheme.typography.labelLarge)
                } else LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("You can leave this screen. The work continues.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TonalButton("Cancel", { vm.cancel(j.id) }, icon = Icons.Rounded.Close)
            }
            JobStatus.FAILED -> {
                val m = Errors.describe(j.error, j.errorDetail)
                Icon(Icons.Rounded.ErrorOutline, null, Modifier.padding(top = 32.dp).size(56.dp), MaterialTheme.colorScheme.error)
                Text(m.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(m.body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                PrimaryButton("Try again", { vm.retry(j.id) }, icon = Icons.Rounded.Refresh)
                TonalButton("Back to settings", nav::back)
            }
            JobStatus.CANCELLED -> {
                Text("Canceled", Modifier.padding(top = 48.dp), style = MaterialTheme.typography.titleLarge)
                Text("No file was created. Your original is unchanged.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                PrimaryButton("Start again", { vm.retry(j.id) }, icon = Icons.Rounded.Refresh)
                TonalButton("Back to settings", nav::back)
            }
            JobStatus.SUCCEEDED -> Finished(v, vm, rename)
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
        Icon(Icons.Rounded.Info, null, Modifier.padding(top = 32.dp).size(56.dp), MaterialTheme.colorScheme.secondary)
        Text("No new file needed", style = MaterialTheme.typography.titleLarge)
        r.notes.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
        TonalButton("Back to settings", nav::back)
        return
    }
    if (first == null) {
        Text("The result was moved to the trash or deleted.", Modifier.padding(top = 48.dp), style = MaterialTheme.typography.bodyLarge)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.extra.success)
        Text(if (v.files.size == 1) "Your file is ready" else "${v.files.size} files are ready", style = MaterialTheme.typography.titleLarge)
    }
    if (v.files.size == 1 && first.isPdf && first.pages > 0) {
        Box(Modifier.heightIn(max = 320.dp).widthIn(max = 240.dp)) {
            PaperBox(Modifier.aspectRatio(0.72f)) { first.path?.let { PageImage(File(it), 0, Modifier.fillMaxSize()) } }
        }
    }
    if (v.files.size == 1) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(first.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(if (first.pages > 0) "${first.pages} ${if (first.pages == 1) "page" else "pages"}" else null, Sizes.format(first.bytes)).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (v.job.tool == Tool.COMPRESS.name && r.originalBytes > 0) {
        val now = r.outputs.sumOf { it.bytes }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) {
            SizeFact("Before", Sizes.format(r.originalBytes), Modifier.weight(1f))
            SizeFact("After", Sizes.format(now), Modifier.weight(1f))
            SizeFact("Saved", "${((r.originalBytes - now) * 100 / r.originalBytes).coerceAtLeast(0)} %", Modifier.weight(1f))
        }
    }
    r.notes.forEach { Notice(it) }
    SaveShare(v.files)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        if (v.files.size == 1) {
            LabeledAction(Icons.Rounded.Visibility, "Open", { if (first.isPdf) nav.viewer(first.id) else nav.openExternally(first.id) })
            LabeledAction(Icons.Rounded.Edit, "Rename", { rename(first.id) })
        }
    }
    Text("Also kept in Files until you delete it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (v.files.size > 1) for (f in v.files.take(50)) DocumentRow(f, vm.documents, { if (f.isPdf) nav.viewer(f.id) else nav.openExternally(f.id) })
    if (v.files.size > 50) Text("and ${v.files.size - 50} more in Files", style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Several(v: JobView, vm: JobViewModel, rename: (String) -> Unit) {
    val nav = LocalNavigator.current
    val j = v.job
    Panel {
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                when (j.status) {
                    JobStatus.SUCCEEDED -> Icon(Icons.Rounded.CheckCircle, "Finished", tint = MaterialTheme.extra.success)
                    JobStatus.FAILED -> Icon(Icons.Rounded.ErrorOutline, "Failed", tint = MaterialTheme.colorScheme.error)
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
