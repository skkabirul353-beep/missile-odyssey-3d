package com.pdfmaster.docs.ui.settings

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.docs.BuildConfig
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
import com.pdfmaster.docs.ui.components.Group
import com.pdfmaster.docs.ui.components.MessageDialog
import com.pdfmaster.docs.ui.components.Panel
import com.pdfmaster.docs.ui.components.TonalButton
import com.pdfmaster.docs.ui.theme.Space
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: android.content.Context,
    private val settings: SettingsStore,
    private val languages: OcrLanguages,
    private val documents: DocumentRepository,
    private val storage: Storage,
) : ViewModel() {
    val theme = settings.theme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)
    var installed by mutableStateOf<List<String>>(emptyList())
        private set
    var message by mutableStateOf<UserMessage?>(null)
    var busy by mutableStateOf(false)
        private set

    init { viewModelScope.launch { installed = withContext(Dispatchers.IO) { languages.installed() } } }

    fun setTheme(m: ThemeMode) { viewModelScope.launch { settings.setTheme(m) } }

    fun addLanguage(uri: Uri) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val tmp = storage.tempFile("traineddata")
            try {
                val name = withContext(Dispatchers.IO) {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }.orEmpty()
                }
                documents.copy(uri, tmp)
                withContext(Dispatchers.IO) { languages.add(name, tmp) }
                installed = withContext(Dispatchers.IO) { languages.installed() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = Errors.describe(e)
            } finally {
                tmp.delete()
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
    Box(Modifier.fillMaxSize().padding(p), Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = Space.column).fillMaxWidth(), contentPadding = PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m), content = content)
    }
}

@Composable
private fun Link(icon: ImageVector, title: String, body: String, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(Modifier.heightIn(min = 64.dp).padding(horizontal = Space.l, vertical = Space.m), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(ads: Ads, vm: SettingsViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val activity = LocalActivity.current
    val theme by vm.theme.collectAsStateWithLifecycle()
    val options by ads.optionsRequired.collectAsStateWithLifecycle()
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    Page("Settings", null) {
        item {
            Group("Appearance") {
                ChoiceRow(ThemeMode.entries, theme, { when (it) { ThemeMode.SYSTEM -> "Like the device"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" } }, vm::setTheme)
            }
        }
        item { Link(Icons.Rounded.Language, "Text recognition languages", vm.installed.joinToString { OcrLanguages.displayName(it) }.ifEmpty { "Loading…" }) { nav.open(LanguagesRoute) } }
        item { Link(Icons.Rounded.PrivacyTip, "Privacy policy", "What stays on your device and what ads use") { nav.open(PrivacyRoute) } }
        if (options && activity != null) item {
            Link(Icons.Rounded.Campaign, "Ad privacy choices", "Change your consent for personalised ads") {
                ads.showPrivacyOptions(activity) { failed -> if (failed) vm.message = UserMessage("Not available right now", "The form needs an internet connection. Try again later.") }
            }
        }
        item { Link(Icons.Rounded.Gavel, "Open-source licenses", "Software and fonts used in PDF Master") { nav.open(LicencesRoute) } }
        item {
            Group("About") {
                Text("PDF Master ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Your documents are processed on this device and are never uploaded. Every tool is free, without an account." + if (ads.enabled) " The app is paid for by advertisements." else "", style = MaterialTheme.typography.bodyMedium)
                }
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
                    if (l !in OcrLanguages.BUNDLED) ActionIcon(Icons.Rounded.Delete, "Remove ${OcrLanguages.displayName(l)}", { vm.removeLanguage(l) })
                }
            }
        }
        item {
            Group("Add a language") {
                Text("Choose a Tesseract language file from this device, such as “fra.traineddata” for French. The Tesseract project offers them for free.", style = MaterialTheme.typography.bodyMedium)
                TonalButton(if (vm.busy) "Checking…" else "Choose file", { add.launch(arrayOf("*/*")) }, icon = Icons.Rounded.Add, enabled = !vm.busy)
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
