package com.pdfmaster.docs.ui.files

import com.pdfmaster.docs.ui.components.GlassSheet
import com.pdfmaster.docs.ui.components.shrink
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pdfmaster.docs.PdfMasterApp
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.ConfirmDialog
import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.SheetLine
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocThumb
import com.pdfmaster.docs.ui.tools.describe

/** Everything that can be done with a file, the same wherever files are listed. Shows nothing while [d] is null. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileSheet(d: DocumentEntity?, vm: FilesViewModel, onClose: () -> Unit) {
    val nav = LocalNavigator.current
    var dialog by rememberSaveable(d?.id) { mutableStateOf("") }
    if (d == null) return
    fun done(f: () -> Unit): () -> Unit = { onClose(); f() }
    when (dialog) {
        "rename" -> TextDialog("Rename", "File name", d.name.substringBeforeLast('.'), "Rename", { n -> onClose(); vm.rename(d, n) }, onClose)
        "forever" -> ConfirmDialog(
            "Delete for good?", if (d.path == null) "“${d.name}” will be removed from this list. The original file on your device is not deleted." else "“${d.name}” can’t be recovered afterwards.",
            "Delete", done { vm.delete(listOf(d)) }, onClose, destructive = true,
        )
        "trash" -> ConfirmDialog(
            "Move to trash?", "“${d.name}” stays in the trash for ${PdfMasterApp.TRASH_DAYS} days and can be restored until then.", "Move to trash", done { vm.trash(d) }, onClose, destructive = true,
        )
        "tools" -> GlassSheet(onClose) { ToolPicker { t -> onClose(); nav.tool(t, d.id) } }
        else -> GlassSheet(onClose) {
            LazyColumn(Modifier.padding(bottom = Space.xl)) {
                item {
                    Row(Modifier.padding(horizontal = Space.xl).padding(bottom = Space.m), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
                        DocThumb(d, vm.documents, Modifier.size(54.dp, 72.dp))
                        Column {
                            Text(d.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(describe(d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (d.trashedAt != null) {
                    item { SheetLine(Ic.Restore, "Restore", onClick = done { vm.restore(d) }) }
                    item { SheetLine(Ic.DeleteForever, "Delete for good", MaterialTheme.colorScheme.error) { dialog = "forever" } }
                } else {
                    if (d.isPdf) item { SheetLine(Ic.Eye, "Open", onClick = done { nav.viewer(d.id) }) }
                    if (d.isPdf) item { SheetLine(Ic.ToolsOn, "Edit or convert") { dialog = "tools" } }
                    if (d.isPdf) item { SheetLine(Ic.Print, "Print", onClick = done { nav.tool(Tool.PRINT, d.id) }) }
                    item { SheetLine(Ic.Share, "Share", onClick = done { nav.share(listOf(d.id)) }) }
                    item { SheetLine(Ic.Save, "Save a copy to device", onClick = done { nav.save(listOf(d.id)) }) }
                    item { SheetLine(Ic.OpenExternal, "Open with another app", onClick = done { nav.openExternally(d.id) }) }
                    item { SheetLine(if (d.favourite) Ic.Star else Ic.StarOn, if (d.favourite) "Remove from favorites" else "Add to favorites", onClick = done { vm.favourite(d) }) }
                    item { SheetLine(Ic.Edit, "Rename") { dialog = "rename" } }
                    item { SheetLine(Ic.Delete, "Move to trash", MaterialTheme.colorScheme.error) { dialog = "trash" } }
                }
            }
        }
    }
}

/** Tools for a PDF that is already chosen, by family. */
@Composable
fun ToolPicker(onPick: (Tool) -> Unit) = LazyVerticalGrid(
    GridCells.Adaptive(160.dp), contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = Space.xl), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs),
) {
    for (c in Category.entries) {
        val tools = Tool.entries.filter { it.category == c && (it.takesPdf || it == Tool.MERGE) }
        if (tools.isEmpty()) continue
        item(c.name, { GridItemSpan(maxLineSpan) }) { SectionHeader(c.title) }
        items(tools, { it.name }) { t ->
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onPick(t) }.padding(vertical = 6.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconBadge(t.icon, t.accent(), 40.dp)
                Text(t.title, style = MaterialTheme.typography.labelLarge, maxLines = 2)
            }
        }
    }
}

/** A file with a large picture of its first page. */
@Composable
fun FileTile(d: DocumentEntity, repo: DocumentRepository, onOpen: () -> Unit, modifier: Modifier = Modifier, onMenu: () -> Unit) = Panel(modifier, onOpen) {
    Box(Modifier.fillMaxWidth().aspectRatio(1.08f).background(MaterialTheme.extra.canvas).padding(top = Space.m, start = Space.xl, end = Space.xl).clipToBounds(), Alignment.TopCenter) {
        DocThumb(d, repo, Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).aspectRatio(0.707f))
        if (d.favourite) Icon(Ic.StarOn, "Favorite", Modifier.align(Alignment.TopEnd).size(18.dp), tint = MaterialTheme.extra.star)
    }
    Row(Modifier.padding(start = Space.m, top = Space.s, bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, minLines = if (LocalConfiguration.current.screenWidthDp >= 840) 1 else 2, overflow = TextOverflow.Ellipsis)
            Text(describe(d).substringBeforeLast(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, autoSize = shrink(MaterialTheme.typography.bodySmall))
            Text(describe(d).substringAfterLast(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, autoSize = shrink(MaterialTheme.typography.bodySmall))
        }
        ActionIcon(Ic.More, "Actions for ${d.name}", onMenu)
    }
}
