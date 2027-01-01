package com.pdfmaster.docs.ui.shell

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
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
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.FilesRoute
import com.pdfmaster.docs.ui.HomeRoute
import com.pdfmaster.docs.ui.Inbox
import com.pdfmaster.docs.ui.JobRoute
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
import com.pdfmaster.docs.ui.images.CardsScreen
import com.pdfmaster.docs.ui.images.ImagesScreen
import com.pdfmaster.docs.ui.job.JobScreen
import com.pdfmaster.docs.ui.settings.LanguagesScreen
import com.pdfmaster.docs.ui.settings.LicencesScreen
import com.pdfmaster.docs.ui.settings.PrivacyScreen
import com.pdfmaster.docs.ui.settings.SettingsScreen
import com.pdfmaster.docs.ui.tools.BatchScreen
import com.pdfmaster.docs.ui.tools.BookletScreen
import com.pdfmaster.docs.ui.tools.CompressScreen
import com.pdfmaster.docs.ui.tools.HeaderFooterScreen
import com.pdfmaster.docs.ui.tools.MergeScreen
import com.pdfmaster.docs.ui.tools.MetadataScreen
import com.pdfmaster.docs.ui.tools.NumbersScreen
import com.pdfmaster.docs.ui.tools.NupScreen
import com.pdfmaster.docs.ui.tools.ProtectScreen
import com.pdfmaster.docs.ui.tools.SearchableScreen
import com.pdfmaster.docs.ui.tools.SplitScreen
import com.pdfmaster.docs.ui.tools.TextScreen
import com.pdfmaster.docs.ui.tools.ToImagesScreen
import com.pdfmaster.docs.ui.tools.UnlockScreen
import com.pdfmaster.docs.ui.tools.WatermarkScreen
import com.pdfmaster.docs.ui.viewer.ViewerScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One-time request of a screen or another app that the shell has to carry out. */
sealed interface Order {
    data class View(val docId: String) : Order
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
    val theme = settings.theme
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
    HOME(HomeRoute, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    TOOLS(ToolsRoute, "Tools", Icons.Rounded.Widgets, Icons.Outlined.Widgets),
    FILES(FilesRoute, "Files", Icons.AutoMirrored.Rounded.InsertDriveFile, Icons.AutoMirrored.Outlined.InsertDriveFile),
    SETTINGS(SettingsRoute, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings);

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
    override fun open(route: Any) = controller().navigate(route) { launchSingleTop = true }
    override fun share(docIds: List<String>) { vm.share(context(), docIds) }
    override fun openExternally(docId: String) { vm.openExternally(context(), docId) }
    override fun save(docIds: List<String>) { vm.save(docIds) }

    fun section(s: Section) = controller().navigate(s.route) {
        popUpTo(controller().graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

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
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val wide = maxWidth >= 600.dp
            Row {
                if (section != null && wide) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    for (s in Section.entries) NavigationRailItem(s == section, { nav.section(s) }, { Icon(if (s == section) s.on else s.off, null) }, label = { Text(s.label) })
                }
                Column(Modifier.weight(1f)) {
                    val bar = section != null && !wide
                    Box(Modifier.weight(1f).then(if (bar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) { Screens(controller, vm) }
                    if (bar) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        for (s in Section.entries) NavigationBarItem(s == section, { nav.section(s) }, { Icon(if (s == section) s.on else s.off, null) }, label = { Text(s.label) })
                    }
                }
            }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
            vm.busy?.let { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)), Alignment.Center) { LoadingState(it) } }
            vm.message?.let { MessageDialog(it) { vm.message = null } }
        }
    }
}

@Composable
private fun Screens(controller: NavHostController, shell: ShellViewModel) {
    NavHost(controller, HomeRoute) {
        composable<HomeRoute> { HomeScreen(shell.ads, shell::open) }
        composable<ToolsRoute> { ToolsScreen() }
        composable<FilesRoute> { FilesScreen(shell::open) }
        composable<SettingsRoute> { SettingsScreen(shell.ads) }
        composable<PrivacyRoute> { PrivacyScreen() }
        composable<LicencesRoute> { LicencesScreen() }
        composable<LanguagesRoute> { LanguagesScreen() }
        composable<ViewerRoute> { ViewerScreen() }
        composable<JobRoute> { JobScreen(shell.ads) }
        composable<ToolRoute> { entry ->
            val r = entry.toRoute<ToolRoute>()
            val vm: ToolViewModel = hiltViewModel()
            when (vm.tool) {
                Tool.IMAGES, Tool.SCAN -> ImagesScreen(vm)
                Tool.CARDS -> CardsScreen(vm)
                Tool.ANNOTATE -> AnnotateScreen(vm, r.project != null)
                Tool.ORGANIZE -> OrganizerScreen(vm, r.project != null)
                Tool.WATERMARK -> WatermarkScreen(vm)
                Tool.NUMBERS -> NumbersScreen(vm)
                Tool.HEADER -> HeaderFooterScreen(vm)
                Tool.MERGE -> MergeScreen(vm)
                Tool.SPLIT -> SplitScreen(vm)
                Tool.NUP -> NupScreen(vm)
                Tool.BOOKLET -> BookletScreen(vm)
                Tool.TO_IMAGES -> ToImagesScreen(vm)
                Tool.TEXT -> TextScreen(vm)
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
