package com.pdfmaster.docs.ui.shell

import com.pdfmaster.docs.ui.settings.ThemeStudioScreen
import com.pdfmaster.docs.ui.ThemeRoute
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.pdfmaster.docs.ui.components.LocalDock
import com.pdfmaster.docs.ui.components.shrink
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassScene
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.backdrop
import com.pdfmaster.docs.ui.theme.chosenColor
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.theme.glass
import com.pdfmaster.docs.ui.theme.glassScene
import com.pdfmaster.docs.ui.theme.rememberGlassScene
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.docs.R
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.FilesRoute
import com.pdfmaster.docs.ui.HomeRoute
import com.pdfmaster.docs.ui.Inbox
import com.pdfmaster.docs.ui.JobRoute
import com.pdfmaster.docs.work.JobNotices
import com.pdfmaster.docs.ui.LanguagesRoute
import com.pdfmaster.docs.ui.LicencesRoute
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.LocalPdf
import com.pdfmaster.docs.ui.Navigator
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.ui.PrivacyRoute
import com.pdfmaster.docs.ui.SettingsRoute
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolRoute
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.ToolsRoute
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.ViewerRoute
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.editor.AnnotateScreen
import com.pdfmaster.docs.ui.editor.OrganizerScreen
import com.pdfmaster.docs.ui.files.FilesScreen
import com.pdfmaster.docs.ui.home.HomeScreen
import com.pdfmaster.docs.ui.home.ToolsScreen
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.images.CardsScreen
import com.pdfmaster.docs.ui.images.ImagesScreen
import com.pdfmaster.docs.ui.job.JobScreen
import com.pdfmaster.docs.ui.settings.LanguagesScreen
import com.pdfmaster.docs.ui.settings.LicencesScreen
import com.pdfmaster.docs.ui.settings.PrivacyScreen
import com.pdfmaster.docs.ui.settings.SettingsScreen
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.tools.BatchScreen
import com.pdfmaster.docs.ui.tools.BlankScreen
import com.pdfmaster.docs.ui.tools.BookletScreen
import com.pdfmaster.docs.ui.tools.CompressScreen
import com.pdfmaster.docs.ui.tools.CropScreen
import com.pdfmaster.docs.ui.tools.ExtractScreen
import com.pdfmaster.docs.ui.tools.GrayscaleScreen
import com.pdfmaster.docs.ui.tools.HeaderFooterScreen
import com.pdfmaster.docs.ui.tools.MergeScreen
import com.pdfmaster.docs.ui.tools.MetadataScreen
import com.pdfmaster.docs.ui.tools.NumbersScreen
import com.pdfmaster.docs.ui.tools.NupScreen
import com.pdfmaster.docs.ui.tools.FormScreen
import com.pdfmaster.docs.ui.tools.PrintScreen
import com.pdfmaster.docs.ui.tools.PropertiesScreen
import com.pdfmaster.docs.ui.tools.ProtectScreen
import com.pdfmaster.docs.ui.tools.RepairScreen
import com.pdfmaster.docs.ui.tools.SearchableScreen
import com.pdfmaster.docs.ui.tools.SplitScreen
import com.pdfmaster.docs.ui.tools.TextScreen
import com.pdfmaster.docs.ui.tools.ToImagesScreen
import com.pdfmaster.docs.ui.tools.UnlockScreen
import com.pdfmaster.docs.ui.tools.WatermarkScreen
import com.pdfmaster.docs.ui.viewer.ViewerScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import java.nio.file.Files
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** One-time request of a screen or another app that the shell has to carry out. */
sealed interface Order {
    data class View(val docId: String) : Order
    data class Result(val batch: String) : Order
    data object Pictures : Order
    data class Start(val intent: Intent) : Order
    data class SaveOne(val name: String, val mime: String) : Order
    data object SaveMany : Order
}

@HiltViewModel
class ShellViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val documents: DocumentRepository,
    private val inbox: Inbox,
    val sessions: PdfSessions,
    val ads: Ads,
    settings: SettingsStore,
) : ViewModel() {
    /** Null until the saved look has been read. */
    val look = settings.look.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    var message by mutableStateOf<UserMessage?>(null)
    var toast by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)
        private set
    var order by mutableStateOf<Order?>(null)

    private fun work(label: String?, block: suspend () -> Unit) = viewModelScope.launch {
        busy = label
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = Errors.describe(e)
        } finally {
            busy = null
        }
    }

    /** Documents and pictures handed over by another app. Only content links are accepted, never file paths. */
    @Suppress("DEPRECATION")
    fun receive(intent: Intent) {
        if (intent.action == JobNotices.SHOW_JOB) {
            intent.getStringExtra(JobNotices.BATCH)?.let { order = Order.Result(it) }
            return
        }
        val uris = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            else -> return
        }.filter { it.scheme == "content" }
        if (uris.isEmpty()) {
            message = UserMessage("Nothing to open", "The other app didn’t hand over a readable file.")
        } else if (intent.type?.startsWith("image/") == true) {
            inbox.putImages(uris)
            order = Order.Pictures
        } else {
            open(uris[0])
        }
    }

    fun open(uri: Uri) = work("Opening document…") { order = Order.View(documents.importPdf(uri).id) }

    fun share(context: Context, ids: List<String>) = work("Preparing…") {
        val files = ids.map { documents.shareable(it) }
        val uris = files.map { (f, _) -> FileProvider.getUriForFile(context, context.packageName + ".files", f) }
        val types = files.map { it.second }.distinct()
        val i = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = types.singleOrNull() ?: if (types.all { it.startsWith("image/") }) "image/*" else "*/*"
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0]) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        order = Order.Start(Intent.createChooser(i, null))
    }

    fun openExternally(context: Context, id: String) = work("Preparing…") {
        val (f, mime) = documents.shareable(id)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        order = Order.Start(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    /** Remembers what to save, because the app can be stopped while the system's file dialog is open. */
    fun save(ids: List<String>) = work(null) {
        if (ids.isEmpty()) return@work
        saved["saving"] = ArrayList(ids)
        order = if (ids.size == 1) documents.get(ids[0]).let { d ->
            if (d == null) throw PdfMasterException(ErrorCode.SOURCE_MISSING)
            Order.SaveOne(d.name, d.mime)
        } else Order.SaveMany
    }

    fun saveTo(target: Uri?, folder: Boolean) {
        val ids = saved.remove<ArrayList<String>>("saving") ?: return
        if (target == null) return
        work("Saving…") {
            val files = ids.map { id ->
                val d = documents.get(id) ?: throw PdfMasterException(ErrorCode.SOURCE_MISSING)
                documents.localFile(d) to d.mime
            }
            if (folder) documents.exportAll(files, target) { busy = "Saving, $it of ${files.size}…" } else documents.export(files[0].first, target)
            toast = if (files.size == 1) "Saved to your device" else "${files.size} files saved to your device"
        }
    }
}

private enum class Section(val route: Any, val label: String, val on: ImageVector, val off: ImageVector) {
    HOME(HomeRoute, "Home", Ic.HomeOn, Ic.Home),
    TOOLS(ToolsRoute, "Tools", Ic.ToolsOn, Ic.Tools),
    FILES(FilesRoute, "Files", Ic.FilesOn, Ic.Files),
    SETTINGS(SettingsRoute, "Settings", Ic.SettingsOn, Ic.Settings);

    fun matches(d: NavDestination?) = d?.hasRoute(route::class) == true
}

private class ShellNavigator(private val controller: () -> NavHostController, private val vm: ShellViewModel, private val context: () -> Context) : Navigator {
    override fun back() {
        val c = controller()
        if (c.previousBackStackEntry != null) c.popBackStack() else (context() as? Activity)?.finish()
    }

    override fun home() {
        val c = controller()
        if (!c.popBackStack(HomeRoute, false)) open(HomeRoute)
    }

    override fun tool(tool: Tool, docId: String?, projectId: String?, incoming: Boolean) = open(ToolRoute(tool.name, docId, projectId, incoming))
    override fun viewer(docId: String) = open(ViewerRoute(docId))
    override fun job(batchId: String) = open(JobRoute(batchId))
    override fun open(route: Any) {
        val now = controller().currentBackStackEntry
        // A second tap must not open the same screen twice. Another tool or file is a new screen, though, even if it
        // belongs to the same destination: reusing the current one would leave it exactly as it is.
        val same = runCatching {
            when (route) {
                is ToolRoute -> now?.toRoute<ToolRoute>() == route
                is ViewerRoute -> now?.toRoute<ViewerRoute>() == route
                is JobRoute -> now?.toRoute<JobRoute>() == route
                else -> true
            }
        }.getOrDefault(false)
        controller().navigate(route) { launchSingleTop = same }
    }
    override fun share(docIds: List<String>) { vm.share(context(), docIds) }
    override fun openExternally(docId: String) { vm.openExternally(context(), docId) }
    override fun save(docIds: List<String>) { vm.save(docIds) }

    fun section(s: Section) = controller().navigate(s.route) {
        popUpTo(controller().graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Shell(vm: ShellViewModel) {
    val controller = rememberNavController()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentContext by rememberUpdatedState(activity ?: context)
    val nav = remember(controller) { ShellNavigator({ controller }, vm) { currentContext } }
    val entry by controller.currentBackStackEntryAsState()
    val section = Section.entries.firstOrNull { it.matches(entry?.destination) }
    val snack = remember { SnackbarHostState() }
    val saveOne = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.saveTo(it.data?.data, false) }
    val saveMany = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { vm.saveTo(it, true) }

    LaunchedEffect(vm.order) {
        val o = vm.order ?: return@LaunchedEffect
        vm.order = null
        try {
            when (o) {
                is Order.View -> nav.viewer(o.docId)
                is Order.Result -> nav.job(o.batch)
                Order.Pictures -> nav.tool(Tool.IMAGES, incoming = true)
                is Order.Start -> currentContext.startActivity(o.intent)
                is Order.SaveOne -> saveOne.launch(
                    Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(o.mime).putExtra(Intent.EXTRA_TITLE, o.name),
                )
                Order.SaveMany -> saveMany.launch(null)
            }
        } catch (_: ActivityNotFoundException) {
            vm.message = UserMessage("No matching app", "No app on this device can do this.")
        }
    }
    LaunchedEffect(vm.toast) { vm.toast?.let { snack.showSnackbar(it); vm.toast = null } }

    CompositionLocalProvider(LocalNavigator provides nav, LocalPdf provides vm.sessions) {
        BoxWithConstraints(Modifier.fillMaxSize().backdrop()) {
            val wide = maxWidth >= Space.expanded
            val bar = section != null && !wide
            val below = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val dock = if (bar) below + NAV + Space.m + Space.s else below
            val scene = rememberGlassScene()
            Row {
                if (section != null && wide) SideRail(section, nav::section)
                // While a main screen is open, its content runs on below the floating bar.
                Box(Modifier.weight(1f).then(if (bar) Modifier.glassScene(scene) else Modifier)) { CompositionLocalProvider(LocalDock provides dock, LocalBringIntoViewSpec provides aboveDock(if (bar) dock else 0.dp)) { Screens(controller, vm) } }
            }
            AnimatedVisibility(bar, Modifier.align(Alignment.BottomCenter), fadeIn(tween(180)) + slideInVertically { it / 2 }, fadeOut(tween(120)) + slideOutVertically { it / 2 }) {
                BottomNavigationBar(section, below, scene, nav::section)
            }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = if (bar) dock else 88.dp))
            vm.busy?.let { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)), Alignment.Center) { LoadingState(it) } }
            vm.message?.let { MessageDialog(it) { vm.message = null } }
        }
    }
}

/** What gets the focus of a keyboard is scrolled to where the floating bar doesn’t cover it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun aboveDock(dock: Dp): BringIntoViewSpec {
    val covered = with(LocalDensity.current) { dock.toPx() }
    return remember(covered) { object : BringIntoViewSpec { override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = (containerSize - covered).coerceAtLeast(size)
        return if (offset >= 0 && offset + size <= end) 0f else if (offset < 0) offset else offset + size - end
    } } }
}

private val NAV = 66.dp

/** Floating glass with the four main screens. The mark below the chosen one slides to the next. */
@Composable
private fun BottomNavigationBar(current: Section?, below: Dp, scene: GlassScene?, onSelect: (Section) -> Unit) {
    val base = MaterialTheme.extra.glass.baseEnd
    // What scrolls below the bar fades out towards the edge of the screen.
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to base.copy(alpha = 0f), 0.6f to base.copy(alpha = 0.5f), 1f to base.copy(alpha = 0.82f))).padding(start = Space.l, end = Space.l, top = Space.l, bottom = below + Space.m), Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max = 460.dp).fillMaxWidth().height(NAV).glass(GlassShape.capsule, Glass.FLOAT, scene = scene).padding(5.dp)) {
            val item = maxWidth / Section.entries.size
            var last by remember { mutableIntStateOf(current?.ordinal ?: 0) }
            LaunchedEffect(current) { current?.let { last = it.ordinal } }
            val x by animateDpAsState(item * (current?.ordinal ?: last), spring(0.75f, 420f), label = "mark")
            Box(Modifier.offset(x).width(item).fillMaxHeight().glass(GlassShape.capsule, Glass.TINT))
            Row(Modifier.selectableGroup()) { for (s in Section.entries) NavItem(s, s == current, Modifier.width(item).fillMaxHeight()) { onSelect(s) } }
        }
    }
}

@Composable
private fun NavItem(s: Section, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val fg by animateColorAsState(if (on) c.onPrimaryContainer else c.onSurface, label = "ink")
    val k by animateFloatAsState(if (on) 1.08f else 1f, spring(0.5f, 500f), label = "grow")
    Column(modifier.clip(GlassShape.capsule).selectable(on, role = Role.Tab, onClick = onClick), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(if (on) s.on else s.off, null, Modifier.size(24.dp).graphicsLayer { scaleX = k; scaleY = k }, tint = fg)
        Text(s.label, Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp), style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, autoSize = shrink(MaterialTheme.typography.labelSmall))
    }
}

/** The same four places on tablets, as a glass column beside the content. */
@Composable
private fun SideRail(current: Section?, onSelect: (Section) -> Unit) = Column(
    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)).padding(start = Space.m, top = Space.m, bottom = Space.m).width(84.dp).fillMaxHeight()
        .glass(GlassShape.panel, Glass.FLOAT).verticalScroll(rememberScrollState()).padding(vertical = Space.m, horizontal = 6.dp).selectableGroup(),
    Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally,
) {
    Image(painterResource(R.drawable.ic_mark), null, Modifier.padding(bottom = Space.m).size(44.dp))
    for (s in Section.entries) {
        val on by animateColorAsState(chosenColor().let { if (s == current) it else it.copy(alpha = 0f) }, label = "mark")
        NavItem(s, s == current, Modifier.background(on, GlassShape.card).fillMaxWidth().height(64.dp)) { onSelect(s) }
    }
}

@Composable
private fun Screens(controller: NavHostController, shell: ShellViewModel) {
    NavHost(
        controller, HomeRoute, enterTransition = { fadeIn(tween(200)) + scaleIn(tween(240), 0.97f) }, exitTransition = { fadeOut(tween(120)) },
        popEnterTransition = { fadeIn(tween(180)) }, popExitTransition = { fadeOut(tween(140)) + scaleOut(tween(200), 0.97f) },
    ) {
        composable<HomeRoute> { HomeScreen(shell.ads, shell::open) }
        composable<ToolsRoute> { ToolsScreen() }
        composable<FilesRoute> { FilesScreen(shell::open) }
        composable<SettingsRoute> { SettingsScreen(shell.ads) }
        composable<PrivacyRoute> { PrivacyScreen() }
        composable<LicencesRoute> { LicencesScreen() }
        composable<ThemeRoute> { ThemeStudioScreen() }
        composable<LanguagesRoute> { LanguagesScreen() }
        composable<ViewerRoute> { ViewerScreen() }
        composable<JobRoute> { JobScreen(shell.ads) }
        composable<ToolRoute> { entry ->
            val r = entry.toRoute<ToolRoute>()
            val vm: ToolViewModel = hiltViewModel()
            when (vm.tool) {
                Tool.IMAGES, Tool.SCAN -> ImagesScreen(vm)
                Tool.CARDS -> CardsScreen(vm)
                Tool.ANNOTATE, Tool.SIGN -> AnnotateScreen(vm, r.project != null)
                Tool.ORGANIZE, Tool.ROTATE, Tool.DELETE, Tool.DUPLICATE, Tool.REORDER, Tool.ADD_BLANK -> OrganizerScreen(vm, r.project != null)
                Tool.EXTRACT -> ExtractScreen(vm)
                Tool.CROP -> CropScreen(vm)
                Tool.GRAYSCALE -> GrayscaleScreen(vm)
                Tool.BLANK -> BlankScreen(vm)
                Tool.REPAIR -> RepairScreen(vm)
                Tool.PROPERTIES -> PropertiesScreen(vm)
                Tool.FORM -> FormScreen(vm)
                Tool.PRINT -> PrintScreen(vm)
                Tool.WATERMARK -> WatermarkScreen(vm)
                Tool.NUMBERS -> NumbersScreen(vm)
                Tool.HEADER -> HeaderFooterScreen(vm)
                Tool.MERGE -> MergeScreen(vm)
                Tool.SPLIT -> SplitScreen(vm)
                Tool.NUP, Tool.LAYOUT -> NupScreen(vm)
                Tool.BOOKLET -> BookletScreen(vm)
                Tool.TO_IMAGES -> ToImagesScreen(vm)
                Tool.TEXT, Tool.OCR -> TextScreen(vm)
                Tool.SEARCHABLE -> SearchableScreen(vm)
                Tool.COMPRESS -> CompressScreen(vm)
                Tool.PROTECT -> ProtectScreen(vm)
                Tool.UNLOCK -> UnlockScreen(vm)
                Tool.METADATA -> MetadataScreen(vm)
                Tool.BATCH -> BatchScreen(vm)
            }
        }
    }
}
