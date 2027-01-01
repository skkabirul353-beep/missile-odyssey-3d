package com.pdfmaster.docs.ui.files

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.docs.PdfMasterApp
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.Origin
import com.pdfmaster.docs.data.ProjectEntity
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ConfirmDialog
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.TextDialog
import com.pdfmaster.docs.ui.home.toolOf
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.tint
import com.pdfmaster.docs.ui.tools.DocumentRow
import com.pdfmaster.docs.ui.tools.ToolBadge
import com.pdfmaster.docs.ui.tools.rememberPdfPicker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

enum class FileTab(val label: String) { RECENT("Recent"), ALL("All files"), CREATED("Created"), IMPORTED("Imported"), FAVOURITE("Favourites"), PROJECTS("Projects"), TRASH("Trash") }
enum class FileSort(val label: String) { NEWEST("Newest first"), OLDEST("Oldest first"), NAME("Name"), LARGEST("Largest first"), SMALLEST("Smallest first") }
enum class FileKind(val label: String) { ANY("All types"), PDF("PDF"), PICTURES("Pictures"), OTHER("Text and ZIP") }

/** What a tab shows after searching, filtering and sorting. */
fun select(all: List<DocumentEntity>, tab: FileTab, kind: FileKind, sort: FileSort, query: String): List<DocumentEntity> {
    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    val list = all.filter { d ->
        (d.trashedAt != null) == (tab == FileTab.TRASH) && when (tab) {
            FileTab.RECENT -> d.openedAt != null
            FileTab.CREATED -> d.origin == Origin.CREATED
            FileTab.IMPORTED -> d.origin == Origin.IMPORTED
            FileTab.FAVOURITE -> d.favourite
            else -> true
        } && when (kind) {
            FileKind.ANY -> true
            FileKind.PDF -> d.isPdf
            FileKind.PICTURES -> d.mime.startsWith("image/")
            FileKind.OTHER -> !d.isPdf && !d.mime.startsWith("image/")
        } && d.name.lowercase().let { n -> words.all { it in n } }
    }
    val time: (DocumentEntity) -> Long = { it.trashedAt ?: if (tab == FileTab.RECENT) it.openedAt ?: it.createdAt else it.createdAt }
    return when (sort) {
        FileSort.NEWEST -> list.sortedByDescending(time)
        FileSort.OLDEST -> list.sortedBy(time)
        FileSort.NAME -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        FileSort.LARGEST -> list.sortedByDescending { it.bytes }
        FileSort.SMALLEST -> list.sortedBy { it.bytes }
    }
}

@HiltViewModel
class FilesViewModel @Inject constructor(val documents: DocumentRepository, private val projectStore: ProjectStore) : ViewModel() {
    val all = documents.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val projects = projectStore.projects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var message by mutableStateOf<UserMessage?>(null)

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = Errors.describe(e)
            }
        }
    }

    fun favourite(d: DocumentEntity) = run { documents.setFavourite(d.id, !d.favourite) }
    fun rename(d: DocumentEntity, name: String) = run { documents.rename(d.id, name) }
    fun trash(d: DocumentEntity) = run { documents.moveToTrash(d.id) }
    fun restore(d: DocumentEntity) = run { documents.restore(d.id) }
    fun delete(l: List<DocumentEntity>) = run { l.forEach { documents.deleteForever(it.id) } }
    fun delete(p: ProjectEntity) = run { projectStore.delete(p.id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(onOpen: (Uri) -> Unit, vm: FilesViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val all by vm.all.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(FileTab.RECENT) }
    var kind by rememberSaveable { mutableStateOf(FileKind.ANY) }
    var sort by rememberSaveable { mutableStateOf(FileSort.NEWEST) }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var sheetId by rememberSaveable { mutableStateOf<String?>(null) }
    var dialog by rememberSaveable { mutableStateOf("") }
    var project by remember { mutableStateOf<ProjectEntity?>(null) }
    val pick = rememberPdfPicker(onOpen)
    BackHandler(query != null) { query = null }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    val docs = remember(all, tab, kind, sort, query) { select(all.orEmpty(), tab, kind, sort, query.orEmpty()) }

    AppScaffold("Files", null, actions = {
        ActionIcon(if (query == null) Icons.Rounded.Search else Icons.Rounded.Close, if (query == null) "Search files" else "Close search", { query = if (query == null) "" else null })
        Box {
            ActionIcon(Icons.AutoMirrored.Rounded.Sort, "Sort", { menu = true })
            DropdownMenu(menu, { menu = false }) { for (s in FileSort.entries) DropdownMenuItem({ Text(s.label, color = if (s == sort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }, { sort = s; menu = false }) }
        }
        ActionIcon(Icons.Rounded.FolderOpen, "Open a PDF from this device", pick)
    }) { p ->
        Column(Modifier.fillMaxSize().padding(p)) {
            query?.let { q -> AppTextField(q, { query = it }, "Search files", Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s)) }
            PrimaryScrollableTabRow(tab.ordinal, edgePadding = Space.s, containerColor = MaterialTheme.colorScheme.background) {
                for (t in FileTab.entries) Tab(t == tab, { tab = t }, text = { Text(t.label) })
            }
            when {
                all == null -> LoadingState("Loading files…")
                tab == FileTab.PROJECTS -> {
                    val shown = projects.filter { it.title.contains(query.orEmpty().trim(), true) }
                    if (shown.isEmpty()) EmptyState(Icons.Rounded.Edit, "No projects", "Everything you edit is saved here automatically, so you can continue later.", Modifier.padding(top = 48.dp))
                    else LazyVerticalGrid(GridCells.Adaptive(320.dp), contentPadding = PaddingValues(Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        items(shown, { it.id }) { pr ->
                            val t = toolOf(pr)
                            Panel(onClick = { nav.tool(t, projectId = pr.id) }) {
                                Row(Modifier.padding(Space.m), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
                                    ToolBadge(t.icon, t.tint())
                                    Column(Modifier.weight(1f)) {
                                        Text(pr.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                        Text(
                                            "${t.title} · ${pr.pageCount} ${if (pr.pageCount == 1) "page" else "pages"} · ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(pr.updatedAt))}" + if (pr.exportedAt != null) " · exported" else "",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    ActionIcon(Icons.Rounded.Delete, "Delete project ${pr.title}", { project = pr })
                                }
                            }
                        }
                    }
                }
                else -> {
                    ChoiceRow(FileKind.entries, kind, { it.label }, { kind = it }, Modifier.padding(horizontal = Space.l, vertical = Space.s))
                    if (tab == FileTab.TRASH && docs.isNotEmpty()) Row(Modifier.padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically) {
                        Text("Deleted for good after ${PdfMasterApp.TRASH_DAYS} days", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton({ dialog = "empty" }) { Text("Empty trash") }
                    }
                    if (docs.isEmpty()) Empty(tab, !query.isNullOrBlank() || kind != FileKind.ANY, pick)
                    else LazyVerticalGrid(GridCells.Adaptive(320.dp), Modifier.testTag("files"), contentPadding = PaddingValues(Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        items(docs, { it.id }) { d ->
                            DocumentRow(d, vm.documents, { if (tab == FileTab.TRASH) sheetId = d.id else if (d.isPdf) nav.viewer(d.id) else nav.openExternally(d.id) }) {
                                if (d.favourite) Icon(Icons.Rounded.Star, "Favourite", tint = MaterialTheme.colorScheme.tertiary)
                                ActionIcon(Icons.Rounded.MoreVert, "Actions for ${d.name}", { sheetId = d.id })
                            }
                        }
                    }
                }
            }
        }
    }

    project?.let { pr -> ConfirmDialog("Delete project?", "“${pr.title}” and its unsaved edits will be removed. Finished PDFs stay in Files.", "Delete", { vm.delete(pr); project = null }, { project = null }, destructive = true) }
    if (dialog == "empty") ConfirmDialog("Empty trash?", "All files in the trash will be deleted for good.", "Delete all", { vm.delete(select(all.orEmpty(), FileTab.TRASH, FileKind.ANY, FileSort.NEWEST, "")); dialog = "" }, { dialog = "" }, destructive = true)
    val d = all?.firstOrNull { it.id == sheetId } ?: return
    when (dialog) {
        "rename" -> TextDialog("Rename", "File name", d.name.substringBeforeLast('.'), "Rename", { vm.rename(d, it); dialog = ""; sheetId = null }, { dialog = ""; sheetId = null })
        "forever" -> ConfirmDialog("Delete for good?", if (d.path == null) "“${d.name}” will be removed from this list. The original file on your device is not deleted." else "“${d.name}” can’t be recovered afterwards.", "Delete", { vm.delete(listOf(d)); dialog = ""; sheetId = null }, { dialog = ""; sheetId = null }, destructive = true)
        "tools" -> ModalBottomSheet({ dialog = ""; sheetId = null }) {
            LazyColumn(Modifier.padding(bottom = Space.xl)) {
                items(Tool.entries.filter { it.takesPdf } + Tool.MERGE) { t -> Line(t.icon, t.title) { dialog = ""; sheetId = null; nav.tool(t, d.id) } }
            }
        }
        else -> ModalBottomSheet({ sheetId = null }) {
            fun done(f: () -> Unit): () -> Unit = { sheetId = null; f() }
            LazyColumn(Modifier.padding(bottom = Space.xl)) {
                item { Text(d.name, Modifier.padding(horizontal = Space.l, vertical = Space.s), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                if (d.trashedAt != null) {
                    item { Line(Icons.Rounded.RestoreFromTrash, "Restore", done { vm.restore(d) }) }
                    item { Line(Icons.Rounded.DeleteForever, "Delete for good") { dialog = "forever" } }
                } else {
                    if (d.isPdf) item { Line(Icons.Rounded.Visibility, "Open", done { nav.viewer(d.id) }) }
                    if (d.isPdf) item { Line(Icons.Rounded.Widgets, "Edit or convert") { dialog = "tools" } }
                    item { Line(Icons.Rounded.Share, "Share", done { nav.share(listOf(d.id)) }) }
                    item { Line(Icons.Rounded.SaveAlt, "Save a copy to device", done { nav.save(listOf(d.id)) }) }
                    item { Line(Icons.AutoMirrored.Rounded.OpenInNew, "Open with another app", done { nav.openExternally(d.id) }) }
                    item { Line(if (d.favourite) Icons.Rounded.StarBorder else Icons.Rounded.Star, if (d.favourite) "Remove from favourites" else "Add to favourites", done { vm.favourite(d) }) }
                    item { Line(Icons.Rounded.Edit, "Rename") { dialog = "rename" } }
                    item { Line(Icons.Rounded.Delete, "Move to trash", done { vm.trash(d) }) }
                }
            }
        }
    }
}

@Composable
private fun Line(icon: ImageVector, text: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = Space.l), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }

@Composable
private fun Empty(tab: FileTab, filtered: Boolean, pick: () -> Unit) {
    val (title, body) = when {
        filtered -> "Nothing found" to "Change the search or the file type."
        tab == FileTab.TRASH -> "Trash is empty" to "Files you delete stay here for ${PdfMasterApp.TRASH_DAYS} days."
        tab == FileTab.FAVOURITE -> "No favourites yet" to "Add files from their menu to find them quickly."
        tab == FileTab.CREATED -> "Nothing created yet" to "Documents you make with the tools appear here."
        else -> "No files yet" to "Open a PDF from your device to get started."
    }
    EmptyState(Icons.AutoMirrored.Rounded.InsertDriveFile, title, body, Modifier.padding(top = 48.dp), if (!filtered && tab in setOf(FileTab.RECENT, FileTab.ALL, FileTab.IMPORTED)) ({ PrimaryButton("Open PDF", pick, icon = Icons.Rounded.FolderOpen) }) else null)
}
