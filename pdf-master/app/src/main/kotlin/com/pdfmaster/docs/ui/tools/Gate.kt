package com.pdfmaster.docs.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdfmaster.core.domain.DocumentPermissions
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.Sizes
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Gate
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.tint
import java.io.File
import java.text.DateFormat
import java.util.Date

val PdfMimes = arrayOf("application/pdf")

@Composable
fun rememberPdfPicker(onPick: (android.net.Uri) -> Unit): () -> Unit {
    val current by rememberUpdatedState(onPick)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { u -> current(u) } }
    return { launcher.launch(PdfMimes) }
}

@Composable
fun rememberPdfsPicker(onPick: (List<android.net.Uri>) -> Unit): () -> Unit {
    val current by rememberUpdatedState(onPick)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) current(it) }
    return { launcher.launch(PdfMimes) }
}

/** Shows picker, loading, password and error states until a document is ready, then [content]. */
@Composable
fun DocGate(vm: ToolViewModel, need: (DocumentPermissions) -> Boolean = { true }, alternative: (@Composable () -> Unit)? = null, content: @Composable (WorkingDoc, List<SizePt>) -> Unit) {
    val nav = LocalNavigator.current
    LaunchedEffect(Unit) { vm.require(need) }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    when (val g = vm.gate) {
        is Gate.Ready -> content(g.doc, g.sizes)
        Gate.Loading -> AppScaffold(vm.tool.title, nav::back) { p -> LoadingState("Opening document…", Modifier.padding(p)) }
        is Gate.Failed -> AppScaffold(vm.tool.title, nav::back) { p ->
            ErrorState(g.message, Modifier.padding(p)) { PrimaryButton("Choose another file", vm::changeDocument) }
        }
        is Gate.Password -> {
            AppScaffold(vm.tool.title, nav::back) { p ->
                ErrorState(UserMessage(g.name, "This document is protected."), Modifier.padding(p)) { TonalButton("Choose another file", vm::changeDocument) }
            }
            PasswordDialog(
                if (g.owner) "Owner password required" else "Enter password",
                if (g.owner) "The author restricted this kind of change. Enter the owner password to continue." else "“${g.name}” is protected. The password stays on this device and isn’t stored.",
                g.error, { vm.open(g.docId, it) }, vm::changeDocument,
            )
        }
        Gate.Pick -> PickScreen(vm, alternative)
    }
}

@Composable
private fun PickScreen(vm: ToolViewModel, alternative: (@Composable () -> Unit)?) {
    val nav = LocalNavigator.current
    val recent by vm.recent.collectAsStateWithLifecycle()
    val pick = rememberPdfPicker(vm::pick)
    AppScaffold(vm.tool.title, nav::back) { p ->
        Box(Modifier.fillMaxSize().padding(p), Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = Space.column), contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                item {
                    Panel {
                        Column(Modifier.fillMaxWidth().padding(Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                            ToolBadge(vm.tool.icon, vm.tool.tint(), 64.dp)
                            Spacer(Modifier.height(Space.m))
                            Text(vm.tool.summary, style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Spacer(Modifier.height(Space.l))
                            PrimaryButton("Choose a PDF", pick, icon = Icons.Rounded.FolderOpen)
                            if (alternative != null) {
                                Spacer(Modifier.height(Space.s))
                                alternative()
                            }
                        }
                    }
                }
                if (recent.isNotEmpty()) {
                    item { SectionHeader("Recent documents", Modifier.padding(top = Space.m)) }
                    items(recent, key = { it.id }) { d -> DocumentRow(d, vm.documents, { vm.open(d.id) }) }
                }
            }
        }
    }
}

@Composable
fun ToolBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color, size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(color.copy(alpha = 0.13f)), Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.52f), tint = color)
    }
}

/** First page of a document, or an icon when it cannot be shown without opening it first. */
@Composable
fun DocThumb(d: DocumentEntity, repo: DocumentRepository, modifier: Modifier = Modifier) {
    var file by remember(d.id, d.path) { mutableStateOf<File?>(null) }
    LaunchedEffect(d.id, d.path, d.pages) { file = if (d.isPdf && d.pages > 0) repo.peekFile(d) else null }
    val f = file
    Box(
        modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        Alignment.Center,
    ) {
        if (f != null) {
            PageImage(f, 0, Modifier.fillMaxSize(), description = null)
        } else {
            val icon = when {
                d.isPdf && d.pages == 0 -> Icons.Rounded.Lock
                d.mime.startsWith("image/") -> Icons.Rounded.PhotoLibrary
                d.mime.startsWith("text/") -> Icons.Rounded.TextSnippet
                else -> Icons.Rounded.Description
            }
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun describe(d: DocumentEntity): String = listOfNotNull(
    if (d.pages > 0) "${d.pages} ${if (d.pages == 1) "page" else "pages"}" else if (d.isPdf) "Protected" else null,
    Sizes.format(d.bytes),
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(d.openedAt ?: d.createdAt)),
).joinToString(" · ")

@Composable
fun DocumentRow(d: DocumentEntity, repo: DocumentRepository, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Panel(modifier, onClick) {
        Row(Modifier.heightIn(min = 72.dp).padding(start = Space.m, top = Space.s, bottom = Space.s, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            DocThumb(d, repo, Modifier.size(42.dp, 56.dp))
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(describe(d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing()
        }
    }
}
