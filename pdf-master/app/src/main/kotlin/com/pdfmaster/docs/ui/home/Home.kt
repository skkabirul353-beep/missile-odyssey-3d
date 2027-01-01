package com.pdfmaster.docs.ui.home

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.ProjectKind
import com.pdfmaster.docs.R
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.ads.BannerAd
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.ProjectEntity
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.FilesRoute
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.SettingsRoute
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolsRoute
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.tint
import com.pdfmaster.docs.ui.tools.DocumentRow
import com.pdfmaster.docs.ui.tools.ToolBadge
import com.pdfmaster.docs.ui.tools.rememberPdfPicker
import com.pdfmaster.docs.work.JobQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(val documents: DocumentRepository, projects: ProjectStore, queue: JobQueue, private val settings: SettingsStore) : ViewModel() {
    private fun <T> Flow<T>.keep(initial: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)
    val recent = documents.recent(6).keep(emptyList())
    val unfinished = projects.projects.map { l -> l.firstOrNull { it.exportedAt == null } }.keep(null)
    val active = queue.active.keep(emptyList())
    val favourites = settings.favouriteTools.map { s -> Tool.entries.filter { it.name in s } }.keep(emptyList())
    fun toggle(t: Tool) { viewModelScope.launch { settings.toggleFavourite(t.name) } }
}

/** Tools most people look for first; all others are one tap away. */
private val MAIN = listOf(Tool.IMAGES, Tool.ANNOTATE, Tool.ORGANIZE, Tool.NUP, Tool.MERGE, Tool.SPLIT, Tool.COMPRESS, Tool.TO_IMAGES, Tool.TEXT, Tool.PROTECT, Tool.CARDS, Tool.BOOKLET)

internal fun toolOf(p: ProjectEntity): Tool = when (ProjectKind.entries.firstOrNull { it.name == p.kind }) {
    ProjectKind.ANNOTATE -> Tool.ANNOTATE
    ProjectKind.IMAGES -> Tool.IMAGES
    ProjectKind.SCAN -> Tool.SCAN
    ProjectKind.CARDS -> Tool.CARDS
    else -> Tool.ORGANIZE
}

private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) = item(key, { GridItemSpan(maxLineSpan) }) { content() }

@Composable
fun HomeScreen(ads: Ads, onOpen: (Uri) -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val recent by vm.recent.collectAsStateWithLifecycle()
    val project by vm.unfinished.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val favourites by vm.favourites.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val pick = rememberPdfPicker(onOpen)
    BackHandler(query.isNotEmpty()) { query = "" }
    val inset = WindowInsets.safeDrawing.asPaddingValues()
    Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.padding(horizontal = Space.l).testTag("home"),
            contentPadding = PaddingValues(top = inset.calculateTopPadding() + Space.s, bottom = inset.calculateBottomPadding() + Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            wide("top") {
                Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_mark), null, Modifier.size(36.dp))
                    Spacer(Modifier.width(Space.m))
                    Text("PDF Master", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    ActionIcon(Icons.Rounded.Settings, "Settings", { nav.open(SettingsRoute) })
                }
            }
            wide("search") { ToolSearch(query) { query = it } }
            if (query.isNotBlank()) {
                found(query, favourites, nav::tool, vm::toggle)
                return@LazyVerticalGrid
            }
            wide("quick") {
                Row(Modifier.padding(vertical = Space.s), Arrangement.spacedBy(Space.s)) {
                    Quick("Open PDF", Icons.Rounded.FolderOpen, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.weight(1f), pick)
                    Quick("Scan", Icons.Rounded.DocumentScanner, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f)) { nav.tool(Tool.SCAN) }
                    Quick("From photos", Icons.Rounded.PhotoLibrary, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f)) { nav.tool(Tool.IMAGES) }
                }
            }
            active.firstOrNull()?.let { j ->
                wide("active") {
                    Panel(onClick = { nav.job(j.batchId) }) {
                        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                            Text("Working on ${j.title}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            if (j.total > 0) LinearProgressIndicator({ j.done / j.total.toFloat() }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (active.size > 1) Text("${active.size - 1} more waiting", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            project?.let { p ->
                wide("project") {
                    Panel(onClick = { nav.tool(toolOf(p), projectId = p.id) }) {
                        Row(Modifier.padding(Space.m), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
                            ToolBadge(Icons.Rounded.History, MaterialTheme.colorScheme.tertiary)
                            Column(Modifier.weight(1f)) {
                                Text("Continue where you stopped", style = MaterialTheme.typography.titleSmall)
                                Text("${toolOf(p).title}: ${p.title}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            }
                        }
                    }
                }
            }
            if (favourites.isNotEmpty()) {
                wide("favtitle") { SectionHeader("Favorite tools", Modifier.padding(top = Space.m)) }
                items(favourites, { "f" + it.name }) { t -> ToolTile(t) { nav.tool(t) } }
            }
            wide("tooltitle") { SectionHeader("Tools", Modifier.padding(top = Space.m)) { TextButton({ nav.open(ToolsRoute) }) { Text("All tools") } } }
            items(MAIN, { it.name }) { t -> ToolTile(t) { nav.tool(t) } }
            wide("ad") { BannerAd(ads) }
            if (recent.isNotEmpty()) {
                wide("recenttitle") { SectionHeader("Recent files", Modifier.padding(top = Space.m)) { TextButton({ nav.open(FilesRoute) }) { Text("All files") } } }
                items(recent, { "d" + it.id }, { GridItemSpan(maxLineSpan) }) { d -> DocumentRow(d, vm.documents, { nav.viewer(d.id) }) }
            }
        }
    }
}

@Composable
private fun Quick(text: String, icon: ImageVector, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick, modifier.height(92.dp), shape = MaterialTheme.shapes.large, color = bg, contentColor = fg) {
        Column(Modifier.padding(Space.m), Arrangement.SpaceBetween) {
            Icon(icon, null, Modifier.size(28.dp))
            Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 2)
        }
    }

@Composable
private fun ToolTile(t: Tool, onClick: () -> Unit) = Panel(Modifier.testTag("tool_${t.name}"), onClick) {
    Column(Modifier.fillMaxWidth().heightIn(min = 104.dp).padding(Space.m), Arrangement.SpaceBetween) {
        ToolBadge(t.icon, t.tint(), 40.dp)
        Spacer(Modifier.height(Space.s))
        Text(t.title, style = MaterialTheme.typography.labelLarge, maxLines = 2)
    }
}

@Composable
private fun ToolSearch(query: String, onChange: (String) -> Unit) = TextField(
    query, onChange, Modifier.fillMaxWidth().testTag("toolsearch"), placeholder = { Text("Search tools") }, singleLine = true, shape = RoundedCornerShape(50),
    leadingIcon = { Icon(Icons.Rounded.Search, null) },
    trailingIcon = { if (query.isNotEmpty()) ActionIcon(Icons.Rounded.Close, "Clear search", { onChange("") }) },
    colors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ),
)

private fun LazyGridScope.found(query: String, favourites: List<Tool>, open: (Tool) -> Unit, toggle: (Tool) -> Unit) {
    val hits = Tool.entries.filter { it.matches(query) }
    if (hits.isEmpty()) wide("none") { EmptyState(Icons.Rounded.SearchOff, "No tool found", "Try another word, for example “join”, “sign” or “photo”.", Modifier.padding(top = Space.xl)) }
    items(hits, { "s" + it.name }, { GridItemSpan(maxLineSpan) }) { t -> ToolRow(t, t in favourites, { open(t) }) { toggle(t) } }
}

@Composable
private fun ToolRow(t: Tool, favourite: Boolean, onClick: () -> Unit, onToggle: () -> Unit) = Panel(onClick = onClick) {
    Row(Modifier.padding(start = Space.m, top = Space.s, bottom = Space.s, end = Space.xs), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
        ToolBadge(t.icon, t.tint())
        Column(Modifier.weight(1f)) {
            Text(t.title, style = MaterialTheme.typography.titleSmall)
            Text(t.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ActionIcon(if (favourite) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (favourite) "Remove ${t.title} from favorites" else "Add ${t.title} to favorites", onToggle, tint = if (favourite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ToolsScreen(vm: HomeViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val favourites by vm.favourites.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(query.isNotEmpty()) { query = "" }
    AppScaffold("Tools", null) { p ->
        LazyVerticalGrid(
            GridCells.Adaptive(320.dp), Modifier.fillMaxSize().padding(p).testTag("tools"), contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = Space.xl),
            horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            wide("search") { ToolSearch(query) { query = it } }
            if (query.isNotBlank()) found(query, favourites, nav::tool, vm::toggle)
            else for (c in Category.entries) {
                wide("c" + c.name) { SectionHeader(c.title, Modifier.padding(top = Space.m)) }
                items(Tool.entries.filter { it.category == c }, { it.name }) { t -> ToolRow(t, t in favourites, { nav.tool(t) }) { vm.toggle(t) } }
            }
        }
    }
}
