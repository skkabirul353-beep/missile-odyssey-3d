package com.pdfmaster.docs.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.AppJson
import com.pdfmaster.docs.data.ColorTheme
import com.pdfmaster.docs.data.CustomColors
import com.pdfmaster.docs.data.Look
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.data.ThemeMode
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.ExportBar
import com.pdfmaster.docs.ui.components.GlassDialog
import com.pdfmaster.docs.ui.components.GlassTabs
import com.pdfmaster.docs.ui.components.IconBadge
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.SectionHeader
import com.pdfmaster.docs.ui.components.SettingsCard
import com.pdfmaster.docs.ui.components.SliderRow
import com.pdfmaster.docs.ui.components.brandFill
import com.pdfmaster.docs.ui.components.formWidth
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Accent
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.Hue
import com.pdfmaster.docs.ui.theme.PdfMasterTheme
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.backdrop
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.theme.glass
import com.pdfmaster.docs.ui.theme.hue
import com.pdfmaster.docs.ui.theme.isDark
import com.pdfmaster.docs.ui.theme.themeColors
import com.pdfmaster.docs.ui.theme.tone
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Holds the look that is being tried out. The app itself changes only with [apply]. */
@HiltViewModel
class ThemeStudioViewModel @Inject constructor(private val saved: SavedStateHandle, private val settings: SettingsStore) : ViewModel() {
    val current = settings.look.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    var draft by mutableStateOf(saved.get<String>("draft")?.let { runCatching { AppJson.decodeFromString(Look.serializer(), it) }.getOrNull() })
        private set

    init {
        // The cards show every theme at once; their colors are prepared aside from the screen.
        viewModelScope.launch(Dispatchers.Default) { for (t in ColorTheme.entries) for (dark in listOf(false, true)) themeColors(t, dark) }
    }

    fun preview(look: Look) {
        draft = look
        saved["draft"] = AppJson.encodeToString(Look.serializer(), look)
    }

    fun apply() { val l = draft ?: return; viewModelScope.launch { settings.setLook(l) } }
}

internal val ThemeMode.title get() = when (this) { ThemeMode.SYSTEM -> "System default"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" }

@Composable
fun ThemeStudioScreen(vm: ThemeStudioViewModel = hiltViewModel()) {
    val nav = LocalNavigator.current
    val current = vm.current.collectAsStateWithLifecycle().value
    // “Reduce transparency” is a setting of its own and always follows the app.
    val look = (vm.draft ?: current)?.copy(solid = current?.solid == true)
    val changed = look != null && current != null && look != current
    AppScaffold("Theme Studio", nav::back, bottomBar = {
        ExportBar(
            when {
                look == null -> null
                changed -> "Preview of ${look.theme.title}. Tap Apply to use it in the whole app."
                else -> "${look.theme.title} is in use"
            }, "Apply", vm::apply, changed, icon = Ic.Check,
        )
    }) { p ->
        if (look == null) return@AppScaffold
        BoxWithConstraints(Modifier.fillMaxSize().padding(p)) {
            val large = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val roomy = maxHeight >= 520.dp
            val options: @Composable () -> Unit = { Options(look, maxWidth / large >= 340.dp, vm::preview) }
            if (maxWidth >= 700.dp || maxWidth > maxHeight * 1.2f) Row(Modifier.padding(horizontal = Space.l), Arrangement.spacedBy(Space.l)) {
                Box(Modifier.weight(0.85f).fillMaxHeight().padding(bottom = Space.l), Alignment.TopCenter) { ThemePreview(look, Modifier.fillMaxWidth().heightIn(max = 460.dp).fillMaxHeight()) }
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = Space.l)) { options() }
            } else Column(Modifier.padding(horizontal = Space.l)) {
                // Stays in sight while the options scroll.
                if (roomy) ThemePreview(look, Modifier.fillMaxWidth().height(262.dp))
                Spacer(Modifier.height(Space.s))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = Space.l)) {
                    if (!roomy) ThemePreview(look, Modifier.fillMaxWidth().height(262.dp))
                    options()
                }
            }
        }
    }
}

@Composable
private fun Options(look: Look, three: Boolean, onChange: (Look) -> Unit) = Column(Modifier.formWidth(), Arrangement.spacedBy(Space.s)) {
    val scope = rememberCoroutineScope()
    val editor = remember { BringIntoViewRequester() }
    SectionHeader("Appearance")
    GlassTabs(ThemeMode.entries, look.mode, { it.title }, { onChange(look.copy(mode = it)) })
    SectionHeader("Color theme", Modifier.padding(top = Space.s))
    Column(Modifier.selectableGroup().testTag("themes"), Arrangement.spacedBy(Space.m)) {
        for (row in ColorTheme.entries.chunked(if (three) 3 else 2)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            for (t in row) ThemePreviewCard(look.copy(theme = t), t == look.theme, Modifier.weight(1f)) {
                onChange(look.copy(theme = t))
                // The colors of the custom theme open below the themes.
                if (t == ColorTheme.CUSTOM) scope.launch { withFrameNanos { }; withFrameNanos { }; editor.bringIntoView() }
            }
            repeat((if (three) 3 else 2) - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (look.theme == ColorTheme.CUSTOM) CustomEditor(look.custom, Modifier.bringIntoViewRequester(editor)) { onChange(look.copy(custom = it)) }
    Text("Every theme has a light and a dark side. “System default” changes between them together with your phone.", Modifier.padding(top = Space.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A theme in small: its background, its glass and its accents. */
@Composable
private fun ThemePreviewCard(look: Look, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val frame = MaterialTheme.colorScheme
    val dark = look.isDark()
    Column(
        modifier.clip(GlassShape.card).selectable(selected, role = Role.RadioButton, onClick = onClick).testTag("theme_${look.theme.name}").semantics(mergeDescendants = true) { contentDescription = look.theme.title }.padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PdfMasterTheme(look, dark) {
            val x = MaterialTheme.extra
            Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(19.dp)).backdrop(whole = true).border(if (selected) 2.5.dp else 1.dp, if (selected) frame.primary else frame.outlineVariant, RoundedCornerShape(19.dp)).padding(10.dp)) {
                Column(Modifier.fillMaxSize().clearAndSetSemantics { }, Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth().height(34.dp).glass(RoundedCornerShape(11.dp)).padding(horizontal = 7.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).background(Brush.linearGradient(listOf(x.create.light, x.create.deep)), RoundedCornerShape(6.dp)))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(34.dp, 4.dp).background(MaterialTheme.colorScheme.onSurface, CircleShape))
                            Box(Modifier.size(22.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(20.dp).brandFill(CircleShape))
                        Box(Modifier.size(14.dp).background(MaterialTheme.colorScheme.primary.hue().tone(62f), CircleShape))
                        Box(Modifier.size(14.dp).background(MaterialTheme.colorScheme.secondary.hue().tone(62f), CircleShape))
                    }
                }
                if (selected) Box(Modifier.align(Alignment.TopEnd).size(22.dp).background(frame.primary, CircleShape), Alignment.Center) { Icon(Ic.Check, null, Modifier.size(15.dp), tint = frame.onPrimary) }
            }
        }
        Text(look.theme.title, Modifier.clearAndSetSemantics { }.padding(top = 6.dp, bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = if (selected) frame.primary else frame.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The app in the chosen look, made of its real parts. It is a picture: nothing in it can be tapped. */
@Composable
private fun ThemePreview(look: Look, modifier: Modifier) {
    val dark = look.isDark()
    val edge = MaterialTheme.colorScheme.outlineVariant
    Box(modifier.testTag("preview").clearAndSetSemantics { contentDescription = "Preview of ${look.theme.title}, ${if (dark) "dark" else "light"}" }) {
        PdfMasterTheme(look, dark) {
            val x = MaterialTheme.extra
            val c = MaterialTheme.colorScheme
            val t = MaterialTheme.typography
            BoxWithConstraints(Modifier.fillMaxSize().clip(GlassShape.panel).backdrop(whole = true).border(1.dp, edge, GlassShape.panel).padding(Space.m)) {
              val tall = maxHeight > 340.dp
              val narrow = maxWidth / LocalDensity.current.fontScale < 300.dp
              Column(Modifier.fillMaxSize(), Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(look.theme.title, style = t.titleLarge, color = c.onSurface, maxLines = 1)
                        Text("3 pages · 1.2 MB · today", style = t.bodySmall, color = c.onSurfaceVariant, maxLines = 1)
                    }
                    Box(Modifier.size(38.dp).glass(GlassShape.circle), Alignment.Center) { Icon(Ic.Search, null, Modifier.size(20.dp), tint = c.primary) }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) {
                    for ((icon, name, accent) in listOf(Triple(Ic.Annotate, "Annotate", x.edit), Triple(Ic.Merge, "Merge", x.manage), Triple(Ic.ImagesToPdf, "Convert", x.create)).take(if (narrow) 2 else 3)) Sample(icon, name, accent, Modifier.weight(1f))
                }
                if (tall) Column(Modifier.fillMaxWidth().glass(GlassShape.card).padding(Space.l), Arrangement.spacedBy(Space.xs)) {
                    Text("Easy to read", style = t.titleMedium, color = c.onSurface)
                    Text("This is how text looks on the glass of this theme.", style = t.bodyMedium, color = c.onSurface)
                    Text("Small notes are a little quieter.", style = t.bodySmall, color = c.onSurfaceVariant)
                    Text("Links have the main color", style = t.labelLarge, color = c.primary)
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s), Alignment.CenterVertically) {
                    Box(Modifier.height(38.dp).glass(GlassShape.chip, Glass.TINT).padding(horizontal = Space.m), Alignment.Center) { Text("Selected", style = t.labelMedium, color = c.onPrimaryContainer, maxLines = 1) }
                    if (!narrow) Box(Modifier.height(38.dp).glass(GlassShape.chip, Glass.INSET).padding(horizontal = Space.m), Alignment.Center) { Text("Option", style = t.labelMedium, color = c.onSurface, maxLines = 1) }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.height(40.dp).brandFill(GlassShape.capsule).padding(horizontal = 18.dp), Alignment.Center) { Text("Create PDF", style = t.labelLarge, color = c.onPrimary, maxLines = 1) }
                }
                Row(Modifier.fillMaxWidth().height(50.dp).glass(GlassShape.capsule, Glass.FLOAT).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(Ic.HomeOn, Ic.Tools, Ic.Files, Ic.Settings).forEachIndexed { i, icon ->
                        Box(Modifier.weight(1f).fillMaxHeight().then(if (i == 0) Modifier.glass(GlassShape.capsule, Glass.TINT) else Modifier), Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = if (i == 0) c.onPrimaryContainer else c.onSurface) }
                    }
                }
              }
            }
        }
    }
}

@Composable
private fun Sample(icon: ImageVector, name: String, accent: Accent, modifier: Modifier) = Row(modifier.height(52.dp).glass(RoundedCornerShape(17.dp)).padding(horizontal = Space.s), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
    IconBadge(icon, accent, 32.dp)
    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

// -------------------------------------------------------------------- custom theme

private val hues = listOf("Blue" to 262f, "Sky" to 235f, "Teal" to 195f, "Green" to 155f, "Lime" to 125f, "Amber" to 75f, "Orange" to 50f, "Red" to 25f, "Rose" to 5f, "Magenta" to 335f, "Violet" to 300f, "Indigo" to 280f)
private val combos = listOf(
    Triple("Aurora", Hue(300f, 0.16f), Hue(262f, 0.16f)), Triple("Lagoon", Hue(235f, 0.13f), Hue(185f, 0.12f)), Triple("Sunrise", Hue(50f, 0.15f), Hue(5f, 0.16f)),
    Triple("Meadow", Hue(150f, 0.13f), Hue(200f, 0.1f)), Triple("Berry", Hue(345f, 0.17f), Hue(295f, 0.16f)), Triple("Twilight", Hue(275f, 0.17f), Hue(20f, 0.14f)), Triple("Mist", Hue(250f, 0.025f), Hue(280f, 0.02f)),
)
private fun Hue.argb() = tone(68f).toArgb()

@Composable
private fun CustomEditor(u: CustomColors, modifier: Modifier, onChange: (CustomColors) -> Unit) = SettingsCard("Your colors", modifier.padding(top = Space.s)) {
    HueRow("Main color", u.primary, 0.19f) { onChange(u.copy(primary = it)) }
    HueRow("Second color", u.secondary, 0.17f) { onChange(u.copy(secondary = it)) }
    HueRow("Background", u.background, 0.08f) { onChange(u.copy(background = it)) }
    HueRow("Glass tint", u.tint, 0.08f) { onChange(u.copy(tint = it)) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text("Gradient", style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(Space.s)) {
            for ((name, a, b) in combos) {
                val on = u.glowA == a.argb() && u.glowB == b.argb()
                Column(Modifier.clip(GlassShape.chip).selectable(on, role = Role.RadioButton) { onChange(u.copy(glowA = a.argb(), glowB = b.argb())) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(66.dp, 40.dp).background(Brush.linearGradient(listOf(a.tone(72f), b.tone(72f))), RoundedCornerShape(12.dp)).border(if (on) 2.5.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)), Alignment.Center) {
                        if (on) Icon(Ic.Check, null, Modifier.size(20.dp), tint = Color.Black)
                    }
                    Text(name, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
    SliderRow("Glass transparency", u.clear, 0f..1f, { onChange(u.copy(clear = it)) }, { "${(it * 100).toInt()} %" })
    Text("You choose the colors. The app keeps them light or dark enough for easy reading.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SecondaryButton("Start over", { onChange(CustomColors()) }, icon = Ic.Reset, enabled = u != CustomColors())
}

/** Hues to choose from, and one place at the end to mix any other. */
@Composable
private fun HueRow(title: String, color: Int, strength: Float, onChange: (Int) -> Unit) {
    var mixing by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val ready = remember(strength) { hues.map { (n, h) -> n to Hue(h, strength).argb() } }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(2.dp)) {
            val own = ready.none { it.second == color }
            Dot("$title: mix your own", Color(color).takeIf { own }, own, Ic.Palette) { mixing = true }
            for ((name, v) in ready) Dot("$title: $name", Color(v), v == color, null) { onChange(v) }
        }
    }
    if (mixing) {
        val start = remember { Color(color).hue() }
        var h by remember { mutableFloatStateOf(start.h) }
        var s by remember { mutableFloatStateOf((start.c / 0.22f).coerceIn(0f, 1f)) }
        val mixed = Hue(h, s * 0.22f)
        GlassDialog({ mixing = false }, { TextButton({ mixing = false; onChange(mixed.argb()) }) { Text("Use color") } }, { TextButton({ mixing = false }) { Text("Cancel") } }, { Text(title) }, {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(Space.m)) {
                Box(Modifier.fillMaxWidth().height(64.dp).background(mixed.tone(68f), GlassShape.chip).border(1.dp, c.outlineVariant, GlassShape.chip))
                SliderRow("Hue", h, 0f..360f, { h = it }, { "${it.toInt()}°" })
                Box(Modifier.fillMaxWidth().height(8.dp).background(Brush.horizontalGradient((0..12).map { Hue(it * 30f, 0.15f).tone(68f) }), CircleShape))
                SliderRow("Strength", s, 0f..1f, { s = it }, { "${(it * 100).toInt()} %" })
            }
        })
    }
}

@Composable
private fun Dot(label: String, color: Color?, on: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(Space.touch).clip(CircleShape).selectable(on, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label }, Alignment.Center) {
        Box(Modifier.size(36.dp).then(if (color != null) Modifier.background(color, CircleShape) else Modifier.glass(CircleShape, Glass.INSET)).border(if (on) 3.dp else 1.dp, if (on) c.primary else c.outlineVariant, CircleShape), Alignment.Center) {
            val mark = icon ?: Ic.Check.takeIf { on }
            if (mark != null) Icon(mark, null, Modifier.size(20.dp), tint = if (color == null) c.onSurface else if (color.luminance() < 0.18f) Color.White else Color.Black)
        }
    }
}
