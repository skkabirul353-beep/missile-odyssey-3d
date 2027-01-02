package com.pdfmaster.docs.ui.files

import com.pdfmaster.docs.ui.components.GlassMenu
import com.pdfmaster.docs.ui.components.LocalDock
import com.pdfmaster.docs.ui.components.GlassTabs
import androidx.compose.ui.platform.LocalConfiguration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.ConfirmDialog
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SearchBar
import com.pdfmaster.docs.ui.home.toolOf
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocumentRow
import com.pdfmaster.docs.ui.tools.rememberPdfPicker
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FileTab(val label: String) { RECENT("Recent"), ALL("All files"), CREATED("Created"), IMPORTED("Imported"), FAVOURITE("Favorites"), PROJECTS("Projects"), TRASH("Trash") }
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
class FilesViewModel @Inject constructor(val documents: DocumentRepository, private val projectStore: ProjectStore, private val settings: SettingsStore) : ViewModel() {
    val grid = settings.filesAsGrid.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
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

    fun showGrid(on: Boolean) = run { settings.setFilesAsGrid(on) }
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
    val asGrid by vm.grid.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(FileTab.RECENT) }
    var kind by rememberSaveable { mutableStateOf(FileKind.ANY) }
    var sort by rememberSaveable { mutableStateOf(FileSort.NEWEST) }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var sheetId by rememberSaveable { mutableStateOf<String?>(null) }
    var emptying by rememberSaveable { mutableStateOf(false) }
    var project by remember { mutableStateOf<ProjectEntity?>(null) }
    val pick = rememberPdfPicker(onOpen)
    BackHandler(query != null) { query = null }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    val docs = remember(all, tab, kind, sort, query) { select(all.orEmpty(), tab, kind, sort, query.orEmpty()) }

    AppScaffold("Files", null, actions = {
        ActionIcon(if (query == null) Ic.Search else Ic.Close, if (query == null) "Search files" else "Close search", { query = if (query == null) "" else null })
        Box {
            ActionIcon(Ic.Sort, "Sort", { menu = true })
            GlassMenu(menu, { menu = false }) { for (s in FileSort.entries) DropdownMenuItem({ Text(s.label, color = if (s == sort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }, { sort = s; menu = false }) }
        }
        ActionIcon(if (asGrid == true) Ic.List else Ic.Grid, if (asGrid == true) "Show as list" else "Show as grid", { vm.showGrid(asGrid != true) })
        ActionIcon(Ic.FolderOpen, "Open a PDF from this device", pick)
    }) { p ->
        Column(Modifier.fillMaxSize().padding(top = p.calculateTopPadding())) {
            val inner = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.l + LocalDock.current)
            query?.let { q ->
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                SearchBar(q, { query = it }, "Search files", Modifier.padding(horizontal = Space.l, vertical = Space.s).focusRequester(focus))
            }
            GlassTabs(FileTab.entries, tab, { it.label }, { tab = it }, Modifier.padding(horizontal = Space.l, vertical = Space.xs))
            when {
                all == null || asGrid == null -> LoadingState("Loading files…")
                tab == FileTab.PROJECTS -> {
                    val shown = projects.filter { it.title.contains(query.orEmpty().trim(), true) }
                    if (shown.isEmpty()) EmptyState(Ic.Edit, "No projects", "Everything you edit is saved here automatically, so you can continue later.", Modifier.padding(top = 48.dp))
                    else LazyVerticalGrid(GridCells.Adaptive(320.dp), contentPadding = inner, horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        items(shown, { it.id }) { pr ->
                            val t = toolOf(pr)
                            Panel(onClick = { nav.tool(t, projectId = pr.id) }) {
                                Row(Modifier.padding(Space.m), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
                                    IconBadge(t.icon, t.accent())
                                    Column(Modifier.weight(1f)) {
                                        Text(pr.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                        Text(
                                            "${t.title} · ${pr.pageCount} ${if (pr.pageCount == 1) "page" else "pages"} · ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(pr.updatedAt))}" + if (pr.exportedAt != null) " · exported" else "",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    ActionIcon(Ic.Delete, "Delete project ${pr.title}", { project = pr })
                                }
                            }
                        }
                    }
                }
                else -> {
                    ChoiceRow(FileKind.entries, kind, { it.label }, { kind = it }, Modifier.padding(horizontal = Space.l, vertical = Space.s), scroll = true)
                    if (tab == FileTab.TRASH && docs.isNotEmpty()) Row(Modifier.padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically) {
                        Text("Deleted for good after ${PdfMasterApp.TRASH_DAYS} days", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton({ emptying = true }) { Text("Empty trash") }
                    }
                    if (docs.isEmpty()) Empty(tab, !query.isNullOrBlank() || kind != FileKind.ANY, pick)
                    else {
                        val open = { d: DocumentEntity -> if (tab == FileTab.TRASH) sheetId = d.id else if (d.isPdf) nav.viewer(d.id) else nav.openExternally(d.id) }
                        LazyVerticalGrid(
                            if (asGrid == true) GridCells.Adaptive(if (LocalConfiguration.current.screenWidthDp >= 840) 190.dp else 136.dp) else GridCells.Adaptive(320.dp), Modifier.testTag("files"), contentPadding = inner,
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(docs, { it.id }, contentType = { asGrid }) { d ->
                                if (asGrid == true) FileTile(d, vm.documents, { open(d) }, Modifier.animateItem()) { sheetId = d.id }
                                else DocumentRow(d, vm.documents, { open(d) }, Modifier.animateItem()) {
                                    if (d.favourite) Icon(Ic.StarOn, "Favorite", Modifier.size(18.dp), tint = MaterialTheme.extra.star)
                                    ActionIcon(Ic.More, "Actions for ${d.name}", { sheetId = d.id })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    project?.let { pr -> ConfirmDialog("Delete project?", "“${pr.title}” and its unsaved edits will be removed. Finished PDFs stay in Files.", "Delete", { vm.delete(pr); project = null }, { project = null }, destructive = true) }
    if (emptying) ConfirmDialog("Empty trash?", "All files in the trash will be deleted for good.", "Delete all", { vm.delete(select(all.orEmpty(), FileTab.TRASH, FileKind.ANY, FileSort.NEWEST, "")); emptying = false }, { emptying = false }, destructive = true)
    FileSheet(all?.firstOrNull { it.id == sheetId }, vm) { sheetId = null }
}

@Composable
private fun Empty(tab: FileTab, filtered: Boolean, pick: () -> Unit) {
    val (title, body) = when {
        filtered -> "Nothing found" to "Change the search or the file type."
        tab == FileTab.TRASH -> "Trash is empty" to "Files you delete stay here for ${PdfMasterApp.TRASH_DAYS} days."
        tab == FileTab.FAVOURITE -> "No favorites yet" to "Add files from their menu to find them quickly."
        tab == FileTab.CREATED -> "Nothing created yet" to "Documents you make with the tools appear here."
        else -> "No files yet" to "Open a PDF from your device to get started."
    }
    EmptyState(Ic.Document, title, body, Modifier.padding(top = 48.dp), if (!filtered && tab in setOf(FileTab.RECENT, FileTab.ALL, FileTab.IMPORTED)) ({ PrimaryButton("Open PDF", pick, icon = Ic.FolderOpen) }) else null)
}
