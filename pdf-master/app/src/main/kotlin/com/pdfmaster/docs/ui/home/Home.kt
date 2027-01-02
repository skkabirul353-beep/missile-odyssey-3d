package com.pdfmaster.docs.ui.home

import androidx.compose.foundation.layout.aspectRatio
import com.pdfmaster.docs.ui.tools.DocThumb
import com.pdfmaster.docs.ui.tools.describe
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.pdfmaster.docs.ui.components.BackButton
import com.pdfmaster.docs.ui.components.LocalDock
import com.pdfmaster.docs.ui.components.shrink
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.ui.platform.LocalConfiguration
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.ProjectKind
import com.pdfmaster.docs.R
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.ads.BannerAd
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.ProjectEntity
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.FilesRoute
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.SettingsRoute
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.EmptyState
import com.pdfmaster.docs.ui.components.HeroCard
import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.ProcessingIndicator
import com.pdfmaster.docs.ui.components.QuickActionCard
import com.pdfmaster.docs.ui.components.RecentFileCard
import com.pdfmaster.docs.ui.components.SearchBar
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.ToolCard
import com.pdfmaster.docs.ui.components.ToolCategoryHeader
import com.pdfmaster.docs.ui.components.ToolRow
import com.pdfmaster.docs.ui.files.FileKind
import com.pdfmaster.docs.ui.files.FileSheet
import com.pdfmaster.docs.ui.files.FileSort
import com.pdfmaster.docs.ui.files.FileTab
import com.pdfmaster.docs.ui.files.FilesViewModel
import com.pdfmaster.docs.ui.files.select
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.tools.DocumentRow
import com.pdfmaster.docs.ui.tools.rememberPdfPicker
import com.pdfmaster.docs.work.JobQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(val documents: DocumentRepository, projects: ProjectStore, queue: JobQueue, private val settings: SettingsStore) : ViewModel() {
    private fun <T> Flow<T>.keep(initial: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)
    /** Null until the list is known, so that nothing jumps while the screen opens. */
    val recent = documents.recent(10).map<List<DocumentEntity>, List<DocumentEntity>?> { it }.keep(null)
    val files = documents.all.keep(emptyList())
    val unfinished = projects.projects.map { l -> l.firstOrNull { it.exportedAt == null } }.keep(null)
    val active = queue.active.keep(emptyList())
    val favourites = settings.favouriteTools.map { s -> Tool.entries.filter { it.name in s } }.keep(emptyList())
    val folded = settings.foldedFamilies.keep(emptySet())
    fun toggle(t: Tool) { viewModelScope.launch { settings.toggleFavourite(t.name) } }
    fun fold(c: Category, folded: Boolean) { viewModelScope.launch { settings.setFolded(c.name, folded) } }
}

internal fun toolOf(p: ProjectEntity): Tool = when (ProjectKind.entries.firstOrNull { it.name == p.kind }) {
    ProjectKind.ANNOTATE -> Tool.ANNOTATE
    ProjectKind.IMAGES -> Tool.IMAGES
    ProjectKind.SCAN -> Tool.SCAN
    ProjectKind.CARDS -> Tool.CARDS
    else -> Tool.ORGANIZE
}

private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) = item(key, { GridItemSpan(maxLineSpan) }, "wide") { content() }

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

/** Everything the app can do, on one screen: search, quick actions, favorites, recent files and all tools by family. */
@Composable
fun HomeScreen(ads: Ads, onOpen: (Uri) -> Unit, vm: HomeViewModel = hiltViewModel(), files: FilesViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val recent by vm.recent.collectAsStateWithLifecycle()
    val project by vm.unfinished.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val favourites by vm.favourites.collectAsStateWithLifecycle()
    val folded by vm.folded.collectAsStateWithLifecycle()
    val all by vm.files.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val grid = rememberLazyGridState()
    val pick = rememberPdfPicker(onOpen)
    BackHandler(query.isNotEmpty()) { query = "" }
    val inset = WindowInsets.safeDrawing.asPaddingValues()
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.TopCenter) {
        val rail = LocalConfiguration.current.screenWidthDp.dp >= Space.expanded
        val large = LocalDensity.current.fontScale > 1.25f
        val cells = when {
            maxWidth < 340.dp || (large && maxWidth < Space.expanded) -> GridCells.Fixed(2)
            maxWidth < Space.expanded -> GridCells.Fixed(3)
            else -> GridCells.Adaptive(if (large) 168.dp else 136.dp)
        }
        val phone = maxWidth < Space.expanded
        val side = if (maxWidth < Space.expanded) Space.l else Space.xl
        LazyVerticalGrid(
            cells, Modifier.widthIn(max = Space.wide).testTag("home"), grid,
            contentPadding = PaddingValues(start = side, end = side, top = inset.calculateTopPadding() + Space.xs, bottom = LocalDock.current + Space.l),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            wide("top") { Greeting(rail) { nav.open(SettingsRoute) } }
            wide("search") { SearchBar(query, { query = it }, "Search tools", Modifier.testTag("toolsearch")) }
            if (query.isNotBlank()) {
                found(query, favourites, nav::tool, vm::toggle)
                val hits = select(all, FileTab.ALL, FileKind.ANY, FileSort.NEWEST, query).take(5)
                if (hits.isNotEmpty()) wide("files") { SectionHeader("Files", Modifier.padding(top = Space.s)) }
                items(hits, { "d" + it.id }, { GridItemSpan(maxLineSpan) }, { "file" }) { d ->
                    DocumentRow(d, vm.documents, { if (d.isPdf) nav.viewer(d.id) else nav.openExternally(d.id) }) { ActionIcon(Ic.More, "Actions for ${d.name}", { menuFor = d.id }) }
                }
                return@LazyVerticalGrid
            }
            wide("quick") {
                val x = MaterialTheme.extra
                val scan = @Composable { m: Modifier -> QuickActionCard("Scan document", Ic.ScanDoc, x.manage, m) { nav.tool(Tool.SCAN) } }
                val images = @Composable { m: Modifier -> QuickActionCard("Images to PDF", Ic.ImagesToPdf, x.enhance, m) { nav.tool(Tool.IMAGES) } }
                val latest = @Composable { m: Modifier -> QuickActionCard("Recent documents", Ic.Recent, x.edit, m) { nav.open(FilesRoute) } }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    HeroCard("Open PDF", "Read, mark and edit a file from this device", Ic.FolderOpen, Modifier.weight(if (phone) 0.88f else 1.1f).fillMaxHeight(), pick)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) { for (q in listOf(scan, images, latest)) q(Modifier.fillMaxWidth()) }
                    // Wide screens have room to go on with the last document.
                    if (!phone) recent?.firstOrNull()?.let { d -> LastOpened(d, vm.documents, Modifier.weight(1f).fillMaxHeight()) { if (d.isPdf) nav.viewer(d.id) else nav.openExternally(d.id) } }
                }
            }
            active.firstOrNull()?.let { j ->
                wide("active") {
                    Panel(onClick = { nav.job(j.batchId) }) {
                        ProcessingIndicator("Working on ${j.title}", j.done, j.total, Modifier.padding(Space.l), if (active.size > 1) "${active.size - 1} more waiting" else null)
                    }
                }
            }
            project?.let { p -> wide("project") { Unfinished(p) { nav.tool(toolOf(p), projectId = p.id) } } }
            if (favourites.isNotEmpty()) {
                wide("favtitle") { SectionHeader("Favorites", Modifier.padding(top = Space.xs)) }
                items(favourites, { "f" + it.name }, contentType = { "tool" }) { t -> ToolCard(t, true, { vm.toggle(t) }) { nav.tool(t) } }
            }
            recent?.takeIf { it.isNotEmpty() }?.let { l ->
                wide("recent") {
                    Column {
                        SectionHeader("Recent files") { TextButton({ nav.open(FilesRoute) }) { Text("All files") } }
                        LazyRow(Modifier.edgeToEdge(side), contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(l, { it.id }) { d ->
                                RecentFileCard(d, vm.documents, { if (d.isPdf) nav.viewer(d.id) else nav.openExternally(d.id) }) { menuFor = d.id }
                            }
                        }
                    }
                }
            }
            wide("families") {
                Column {
                    SectionHeader("All tools")
                    if (favourites.isEmpty()) Text("Touch and hold a tool to add it to your favorites.", Modifier.padding(bottom = Space.s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(Modifier.edgeToEdge(side), contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        items(Category.entries, { it.name }) { c ->
                            FamilyChip(c) {
                                vm.fold(c, false)
                                scope.launch { grid.scrollToFamily(c) }
                            }
                        }
                    }
                }
            }
            for (c in Category.entries) {
                val tools = Tool.entries.filter { it.category == c }
                val open = c.name !in folded
                wide("c" + c.name) { ToolCategoryHeader(c, tools.size, open, Modifier.padding(top = if (c.ordinal == 0) 0.dp else Space.xs)) { vm.fold(c, open) } }
                if (open) items(tools, { it.name }, contentType = { "tool" }) { t -> ToolCard(t, t in favourites, { vm.toggle(t) }, Modifier.animateItem()) { nav.tool(t) } }
                // In the middle of browsing, away from anything that is being edited.
                if (c == Category.MANAGE) wide("ad") { BannerAd(ads) }
            }
            wide("promise") {
                Row(Modifier.padding(top = Space.m), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Icon(Ic.Shield, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Your documents are processed on this device and never uploaded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    FileSheet(all.firstOrNull { it.id == menuFor }, files) { menuFor = null }
}

/** Lets a row of cards scroll up to the screen edge although its parent has side padding. */
private fun Modifier.edgeToEdge(side: Dp): Modifier = layout { m, c ->
    val s = side.roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + 2 * s, maxWidth = c.maxWidth + 2 * s))
    layout(c.maxWidth, p.height) { p.place(-s, 0) }
}

/** Family headers far down aren’t laid out yet, so the list moves on until the wanted one appears. */
private suspend fun LazyGridState.scrollToFamily(c: Category) {
    fun find() = layoutInfo.visibleItemsInfo.firstOrNull { it.key == "c" + c.name }
    while (find() == null && canScrollForward) if (scrollBy(layoutInfo.viewportSize.height * 0.7f) == 0f) break
    find()?.let { animateScrollToItem(it.index) }
}

@Composable
private fun Greeting(rail: Boolean, onSettings: () -> Unit) = Row(Modifier.heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
    // Beside the navigation rail, which carries the logo and the settings already, the greeting is enough.
    if (!rail) {
        Box(Modifier.size(52.dp).glass(RoundedCornerShape(17.dp)), Alignment.Center) { Image(painterResource(R.drawable.ic_mark), null, Modifier.size(38.dp)) }
        Spacer(Modifier.width(Space.m))
    }
    Column(Modifier.weight(1f)) {
        Text("PDF Master", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(greeting(), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, maxLines = 1, autoSize = shrink(MaterialTheme.typography.headlineMedium))
    }
    if (!rail) BackButton(onSettings, Ic.Settings, "Settings")
}

@Composable
private fun LastOpened(d: DocumentEntity, repo: DocumentRepository, modifier: Modifier, onOpen: () -> Unit) = Panel(modifier, onOpen) {
    Row(Modifier.fillMaxSize().padding(Space.m), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
        DocThumb(d, repo, Modifier.fillMaxHeight().aspectRatio(0.707f))
        Column(Modifier.weight(1f)) {
            Text("Last opened", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(d.name, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(describe(d).substringBeforeLast(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Unfinished(p: ProjectEntity, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(Modifier.padding(Space.m), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
        IconBadge(toolOf(p).icon, toolOf(p).accent())
        Column(Modifier.weight(1f)) {
            Text("Continue where you stopped", style = MaterialTheme.typography.titleSmall)
            Text("${toolOf(p).title}: ${p.title}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        }
        Icon(Ic.ChevronRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FamilyChip(c: Category, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).glass(GlassShape.capsule).clip(GlassShape.capsule).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "Go to ${c.title}" }.padding(start = Space.m, end = Space.l),
        Arrangement.spacedBy(Space.s), Alignment.CenterVertically,
    ) {
        Icon(c.icon, null, Modifier.size(19.dp), tint = c.accent(MaterialTheme.extra).ink)
        Text(c.short, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelLarge)
    }
}

private fun LazyGridScope.found(query: String, favourites: List<Tool>, open: (Tool) -> Unit, toggle: (Tool) -> Unit) {
    val hits = Tool.search(query)
    if (hits.isEmpty()) wide("none") { EmptyState(Ic.SearchOff, "No tool found", "Try another word, for example “join”, “sign” or “photo”.", Modifier.padding(top = Space.l)) }
    items(hits, { "s" + it.name }, { GridItemSpan(maxLineSpan) }, { "row" }) { t -> ToolRow(t, t in favourites, { open(t) }) { toggle(t) } }
}

/** The complete catalogue with explanations. */
@Composable
fun ToolsScreen(vm: HomeViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val favourites by vm.favourites.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var only by rememberSaveable { mutableStateOf<Category?>(null) }
    BackHandler(query.isNotEmpty() || only != null) { if (query.isNotEmpty()) query = "" else only = null }
    AppScaffold("Tools", null) { p ->
        Column(Modifier.fillMaxSize().padding(top = p.calculateTopPadding()), horizontalAlignment = Alignment.CenterHorizontally) {
            SearchBar(query, { query = it }, "Search tools", Modifier.padding(horizontal = Space.l).widthIn(max = Space.wide).testTag("toolsearch"))
            if (query.isBlank()) ChoiceRow(listOf(null) + Category.entries, only, { it?.short ?: "All" }, { only = it }, Modifier.padding(top = 10.dp).padding(horizontal = Space.l), scroll = true)
            LazyVerticalGrid(
                GridCells.Adaptive(320.dp), Modifier.fillMaxSize().widthIn(max = Space.wide).testTag("tools"), contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.m, bottom = Space.l + LocalDock.current),
                horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                if (query.isNotBlank()) found(query, favourites, nav::tool, vm::toggle)
                else for (c in Category.entries) if (only == null || only == c) {
                    wide("c" + c.name) { SectionHeader(c.title) }
                    items(Tool.entries.filter { it.category == c }, { it.name }, contentType = { "row" }) { t -> ToolRow(t, t in favourites, { nav.tool(t) }) { vm.toggle(t) } }
                }
            }
        }
    }
}
