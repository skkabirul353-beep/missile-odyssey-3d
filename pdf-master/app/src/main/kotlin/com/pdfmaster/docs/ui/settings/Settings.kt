package com.pdfmaster.docs.ui.settings

import com.pdfmaster.docs.ui.theme.glass
import com.pdfmaster.docs.ui.theme.backdrop
import com.pdfmaster.docs.ui.theme.PdfMasterTheme
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.components.brandFill
import com.pdfmaster.docs.ui.ThemeRoute
import com.pdfmaster.docs.data.Look
import com.pdfmaster.docs.ui.theme.Accent
import com.pdfmaster.docs.ui.components.LocalDock
import com.pdfmaster.docs.ui.components.ToggleRow
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.PaperSize
import com.pdfmaster.core.domain.Region
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.docs.BuildConfig
import com.pdfmaster.docs.R
import com.pdfmaster.docs.ads.Ads
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.data.Storage
import com.pdfmaster.docs.data.ThemeMode
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LanguagesRoute
import com.pdfmaster.docs.ui.LicencesRoute
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PrivacyRoute
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.ActionIcon
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ChoiceRow
import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.compose.ui.platform.LocalConfiguration
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: android.content.Context,
    private val settings: SettingsStore,
    private val languages: OcrLanguages,
    private val documents: DocumentRepository,
    private val storage: Storage,
) : ViewModel() {
    val look = settings.look.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Look())
    var installed by mutableStateOf<List<String>>(emptyList())
        private set
    var message by mutableStateOf<UserMessage?>(null)
    var busy by mutableStateOf(false)
        private set

    init { viewModelScope.launch { installed = withContext(Dispatchers.IO) { languages.installed() } } }

    fun setSolid(on: Boolean) { viewModelScope.launch { settings.setSolidSurfaces(on) } }
    val paper = settings.defaultPaper.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val unit = settings.defaultUnit.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun setPaper(id: String?) { viewModelScope.launch { settings.setDefaultPaper(id) } }
    fun setUnit(u: String?) { viewModelScope.launch { settings.setDefaultUnit(u) } }
    fun setTheme(m: ThemeMode) { viewModelScope.launch { settings.setTheme(m) } }

    fun addLanguage(uri: Uri) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            var tmp: File? = null
            try {
                val file = withContext(Dispatchers.IO) { storage.tempFile("traineddata") }.also { tmp = it }
                val name = withContext(Dispatchers.IO) {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }.orEmpty()
                }
                documents.copy(uri, file)
                withContext(Dispatchers.IO) { languages.add(name, file) }
                installed = withContext(Dispatchers.IO) { languages.installed() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = Errors.describe(e)
            } finally {
                tmp?.delete()
                busy = false
            }
        }
    }

    fun removeLanguage(code: String) {
        viewModelScope.launch { installed = withContext(Dispatchers.IO) { languages.remove(code); languages.installed() } }
    }
}

@Composable
private fun Page(title: String, back: (() -> Unit)?, content: LazyListScope.() -> Unit) = AppScaffold(title, back) { p ->
    Box(Modifier.fillMaxSize().padding(top = p.calculateTopPadding()), Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = Space.column).fillMaxWidth(), contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Space.l + LocalDock.current), verticalArrangement = Arrangement.spacedBy(Space.m), content = content)
    }
}

@Composable
private fun Link(icon: ImageVector, title: String, body: String, accent: Accent = MaterialTheme.extra.create, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = Space.l, vertical = Space.m), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
        IconBadge(icon, accent, 40.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Ic.ChevronRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

/** A small picture of the app with the light or dark side of the color theme in use. */
@Composable
private fun ThemeCard(look: Look, mode: ThemeMode, modifier: Modifier, onClick: () -> Unit) {
    val (name, icon) = when (mode) { ThemeMode.SYSTEM -> "Automatic" to Ic.Auto; ThemeMode.LIGHT -> "Light" to Ic.Sun; ThemeMode.DARK -> "Dark" to Ic.Moon }
    val c = MaterialTheme.colorScheme
    val selected = mode == look.mode
    Column(
        modifier.glass(GlassShape.card, if (selected) Glass.TINT else Glass.INSET).clip(GlassShape.card).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(Space.s), Arrangement.spacedBy(Space.s), Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp).clip(GlassShape.chip)) {
            for (dark in when (mode) { ThemeMode.SYSTEM -> listOf(false, true); ThemeMode.LIGHT -> listOf(false); ThemeMode.DARK -> listOf(true) }) PdfMasterTheme(look, dark) {
                Column(Modifier.weight(1f).fillMaxHeight().backdrop(whole = true).padding(7.dp), Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.fillMaxWidth().height(14.dp).brandFill(RoundedCornerShape(5.dp)))
                    Box(Modifier.fillMaxWidth().weight(1f).glass(RoundedCornerShape(6.dp)))
                }
            }
        }
        Row(Modifier.padding(bottom = 2.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(16.dp), tint = if (selected) c.onPrimaryContainer else c.onSurfaceVariant)
            Text(name, style = MaterialTheme.typography.labelMedium, color = if (selected) c.onPrimaryContainer else c.onSurface, maxLines = 1)
        }
    }
}

@Composable
fun SettingsScreen(ads: Ads, vm: SettingsViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val activity = LocalActivity.current
    val look by vm.look.collectAsStateWithLifecycle()
    val paper by vm.paper.collectAsStateWithLifecycle()
    val unit by vm.unit.collectAsStateWithLifecycle()
    val options by ads.optionsRequired.collectAsStateWithLifecycle()
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    Page("Settings", null) {
        item {
            SettingsCard("Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { for (m in ThemeMode.entries) ThemeCard(look, m, Modifier.weight(1f)) { vm.setTheme(m) } }
                ToggleRow("Reduce transparency", look.solid, vm::setSolid, "Solid surfaces without blur, for easier reading")
            }
        }
        item { Panel { Link(Ic.Palette, "Theme Studio", "${look.theme.title} · colors, background and glass", MaterialTheme.extra.create) { nav.open(ThemeRoute) } } }
        item {
            val region = Region(LocalConfiguration.current.locales[0].country)
            SettingsCard("Default PDF settings") {
                Text("Paper size for new layouts", style = MaterialTheme.typography.bodyMedium)
                ChoiceRow(listOf(null) + PaperSize.PRESETS.map { it.id }, paper, { id -> PaperSize.PRESETS.firstOrNull { it.id == id }?.label ?: "Automatic (${region.paper.label})" }, vm::setPaper)
                Text("Units", style = MaterialTheme.typography.bodyMedium)
                ChoiceRow(listOf(null, Region.MM, Region.INCH), unit, { when (it) { Region.MM -> "Millimeters"; Region.INCH -> "Inches"; else -> "Automatic (${region.unit})" } }, vm::setUnit)
            }
        }
        item { Panel { Link(Ic.Language, "Text recognition languages", vm.installed.joinToString { OcrLanguages.displayName(it) }.ifEmpty { "Loading…" }, MaterialTheme.extra.enhance) { nav.open(LanguagesRoute) } } }
        item {
            Panel {
                Link(Ic.Shield, "Privacy policy", "What stays on your device and what ads use", MaterialTheme.extra.secure) { nav.open(PrivacyRoute) }
                if (options && activity != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Link(Ic.Campaign, "Ad privacy choices", "Change your consent for personalized ads", MaterialTheme.extra.edit) {
                        ads.showPrivacyOptions(activity) { failed -> if (failed) vm.message = UserMessage("Not available right now", "The form needs an internet connection. Try again later.") }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Link(Ic.Licence, "Open-source licenses", "Software and fonts used in PDF Master", MaterialTheme.extra.manage) { nav.open(LicencesRoute) }
            }
        }
        item {
            SettingsCard("About") {
                Row(Modifier, Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_mark), null, Modifier.size(52.dp))
                    Column {
                        Text("PDF Master", style = MaterialTheme.typography.titleMedium)
                        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("Your documents are processed on this device and are never uploaded. Every tool is free, without an account." + if (ads.enabled) " The app is supported by ads." else "", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun LanguagesScreen(vm: SettingsViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val add = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::addLanguage) }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    Page("Text recognition", nav::back) {
        item { Text("These languages work offline. Results are best for clear, printed text; handwriting is usually not recognized.", style = MaterialTheme.typography.bodyLarge) }
        items(vm.installed) { l ->
            Panel {
                Row(Modifier.heightIn(min = 56.dp).padding(start = Space.l, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(OcrLanguages.displayName(l), style = MaterialTheme.typography.titleSmall)
                        Text(if (l in OcrLanguages.BUNDLED) "Included" else "Added by you", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (l !in OcrLanguages.BUNDLED) ActionIcon(Ic.Delete, "Remove ${OcrLanguages.displayName(l)}", { vm.removeLanguage(l) }, enabled = !vm.busy)
                }
            }
        }
        item {
            SettingsCard("Add a language") {
                Text("Choose a Tesseract language file from this device, such as “fra.traineddata” for French. The Tesseract project offers them for free.", style = MaterialTheme.typography.bodyMedium)
                SecondaryButton(if (vm.busy) "Checking…" else "Choose file", { add.launch(arrayOf("*/*")) }, icon = Ic.Add, enabled = !vm.busy)
            }
        }
    }
}

/** Shows a text asset; lines starting with "# " are headings. */
private fun LazyListScope.asset(text: List<String>) = items(text) { l ->
    if (l.startsWith("# ")) Text(l.drop(2), Modifier.padding(top = Space.m).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    else Text(l, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun readLines(path: String): List<String> {
    val context = LocalContext.current
    val lines by produceState(emptyList<String>(), path) {
        value = withContext(Dispatchers.IO) { context.assets.open(path).bufferedReader().use { it.readText() }.split(Regex("\n\\s*\n")).map { it.trim('\n') }.filter { it.isNotBlank() } }
    }
    return lines
}

@Composable
fun PrivacyScreen() {
    val nav = LocalNavigator.current
    val text = readLines("privacy_policy.txt")
    Page("Privacy policy", nav::back) { asset(text) }
}

@Composable
fun LicencesScreen() {
    val nav = LocalNavigator.current
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val file = open
    if (file != null) {
        androidx.activity.compose.BackHandler { open = null }
        val text = readLines("licenses/$file")
        Page("License text", { open = null }) { asset(text) }
        return
    }
    val index = readLines("licenses/index.txt").flatMap { it.lines() }.map { it.split('|') }.filter { it.size == 4 }
    Page("Open-source licenses", nav::back) {
        items(index) { (name, holder, licence, f) ->
            Column(Modifier.fillMaxWidth().clickable { open = f }.padding(vertical = Space.s).testTag("license")) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text("$licence · $holder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
