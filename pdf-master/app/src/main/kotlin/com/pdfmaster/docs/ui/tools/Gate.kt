package com.pdfmaster.docs.ui.tools

import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import com.pdfmaster.docs.ui.components.formWidth
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PasswordDialog
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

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
                ErrorState(UserMessage(g.name, "This document is protected."), Modifier.padding(p)) { SecondaryButton("Choose another file", vm::changeDocument) }
            }
            PasswordDialog(
                if (g.owner) "Owner password required" else "Enter password",
                if (g.owner) "The author of this document doesn’t allow this to everyone. Enter the owner password to continue." else "“${g.name}” is protected. The password stays on this device and isn’t stored.",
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
        LazyVerticalGrid(
            GridCells.Adaptive(320.dp), Modifier.fillMaxSize().padding(p), contentPadding = PaddingValues(Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ToolIntro(vm.tool) {
                    // Text recognition mostly starts from photos, everything else from a PDF.
                    if (vm.tool == Tool.OCR) alternative?.invoke()
                    if (vm.tool == Tool.OCR) SecondaryButton("Choose a PDF", pick, icon = Ic.FolderOpen) else PrimaryButton("Choose a PDF", pick, icon = Ic.FolderOpen)
                    if (vm.tool != Tool.OCR) alternative?.invoke()
                }
            }
            if (recent.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Recent documents", Modifier.padding(top = Space.s)) }
                items(recent, { it.id }) { d -> DocumentRow(d, vm.documents, { vm.open(d.id) }) }
            }
        }
    }
}

/** What a tool does and how to begin. */
@Composable
fun ToolIntro(tool: Tool, actions: @Composable () -> Unit) {
    val a = tool.accent()
    Box(Modifier.formWidth().glass(GlassShape.panel, wash = a.light.copy(alpha = 0.10f))) {
        Column(Modifier.fillMaxWidth().padding(Space.xl), Arrangement.spacedBy(Space.m), Alignment.CenterHorizontally) {
            IconBadge(tool.icon, a, 72.dp)
            Text(tool.summary, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            FlowRow(Modifier, Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally), Arrangement.spacedBy(Space.s)) { actions() }
        }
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
        val pdf = LocalPdf.current
        val picture by produceState<Bitmap?>(null, d.path, d.mime) { value = if (d.mime.startsWith("image/")) d.path?.let { pdf.picture(File(it), 360) } else null }
        val p = picture
        if (f != null) {
            PageImage(f, 0, Modifier.fillMaxSize(), description = null)
        } else if (p != null) {
            Image(p.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val icon = when {
                d.isPdf && d.pages == 0 -> Ic.Protected
                d.mime.startsWith("image/") -> Ic.Picture
                d.mime.startsWith("text/") -> Ic.ExtractText
                else -> Ic.Document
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
