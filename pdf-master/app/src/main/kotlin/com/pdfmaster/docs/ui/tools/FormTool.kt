package com.pdfmaster.docs.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.FieldKind
import com.pdfmaster.core.domain.FormField
import com.pdfmaster.core.domain.FormInfo
import com.pdfmaster.core.domain.FormRules
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.domain.XfaForm
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.ui.Errors
import com.pdfmaster.docs.ui.LocalNavigator
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.ToolViewModel
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.components.AppScaffold
import com.pdfmaster.docs.ui.components.AppTextField
import com.pdfmaster.docs.ui.components.ErrorState
import com.pdfmaster.docs.ui.components.GlassDialog
import com.pdfmaster.docs.ui.components.LoadingState
import com.pdfmaster.docs.ui.components.Notice
import com.pdfmaster.docs.ui.components.PreviewPager
import com.pdfmaster.docs.ui.components.PrimaryButton
import com.pdfmaster.docs.ui.components.SecondaryButton
import com.pdfmaster.docs.ui.components.ToggleRow
import com.pdfmaster.docs.ui.components.ToolTab
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.work.NewJob
import java.io.File
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

private val Values = MapSerializer(String.serializer(), ListSerializer(String.serializer()))

@Composable
fun FormScreen(vm: ToolViewModel) = DocGate(vm, { it.fill }) { doc, sizes ->
    val nav = LocalNavigator.current
    val read by produceState<Result<FormInfo>?>(null, doc.file) { value = vm.fields(doc) }
    val info = read?.getOrNull()
    when {
        read == null -> AppScaffold(vm.tool.title, nav::back) { p -> LoadingState("Looking for fields…", Modifier.padding(p)) }
        info == null -> AppScaffold(vm.tool.title, nav::back) { p -> ErrorState(Errors.describe(read!!.exceptionOrNull()!!), Modifier.padding(p)) { PrimaryButton("Choose another file", vm::changeDocument) } }
        info.fields.isEmpty() -> AppScaffold(vm.tool.title, nav::back) { p ->
            ErrorState(
                if (info.xfa == XfaForm.ONLY) UserMessage("This kind of form isn’t supported", "It is an XFA form, a special format that only Adobe’s own programs can show and fill in. Ask the sender for an ordinary PDF form.")
                else UserMessage("No fields to fill in", "This PDF has no form fields. You can still write on it with Annotate."),
                Modifier.padding(p).testTag("nofields"),
            ) {
                if (info.xfa == XfaForm.NONE) PrimaryButton("Write with Annotate", { nav.tool(Tool.ANNOTATE, doc.docId) }, icon = Ic.Annotate)
                SecondaryButton("Choose another file", vm::changeDocument)
            }
        }
        else -> FormEditor(vm, doc, sizes, info)
    }
}

@Composable
private fun FormEditor(vm: ToolViewModel, doc: WorkingDoc, sizes: List<SizePt>, info: FormInfo) {
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val form = vm.form("fill_${doc.docId}", Values, emptyMap(), remember = false)
    val changes = FormRules.changes(info.fields, form.value)
    fun values(f: FormField) = form.value[f.name] ?: f.values
    fun set(f: FormField, v: List<String>) { form.update { it + (f.name to v) } }
    val shown by rememberFilled(vm, doc, changes)
    val pager = rememberPagerState(info.fields[0].page) { sizes.size }
    val here = remember(info, pager.currentPage) { info.fields.filter { f -> f.places.any { it.page == pager.currentPage } } }
    val pages = remember(info) { info.fields.flatMap { f -> f.places.map { it.page } }.distinct().sorted() }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var flatten by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("${doc.baseName}_filled") }
    val missing = FormRules.missing(info.fields, form.value)
    fun tap(f: FormField, option: String?) {
        if (f.readOnly) return
        when {
            f.kind == FieldKind.CHECK -> set(f, if (values(f).isEmpty()) listOf(f.options[0].value) else emptyList())
            f.kind == FieldKind.RADIO && option != null -> if (values(f) != listOf(option)) set(f, listOf(option)) else if (f.canClear) set(f, emptyList())
            else -> editing = f.name
        }
    }
    info.fields.firstOrNull { it.name == editing }?.let { f ->
        if (f.kind == FieldKind.TEXT) TextFieldDialog(f, values(f).firstOrNull().orEmpty(), { set(f, listOf(it).filter { t -> t.isNotEmpty() }); editing = null }) { editing = null }
        else OptionDialog(f, values(f), { set(f, it); editing = null }) { editing = null }
    }
    PdfToolScaffold(
        vm, doc,
        when {
            changes.isEmpty() && !flatten -> "Tap a field on the page or in the list"
            missing.isNotEmpty() -> "${missing.size} required ${if (missing.size == 1) "field is" else "fields are"} still empty"
            else -> "Saved as a new PDF"
        },
        "Save form", (changes.isNotEmpty() || flatten) && name.isNotBlank(),
        { vm.submit(NewJob(name, JobSpec.FillForm(doc.source, changes, flatten, name)), nav::job) },
        listOf(
            ToolTab("Fields", Ic.Form) {
                val p = pager.currentPage
                if (info.signed) Notice("This document is digitally signed. Filling it in makes that signature invalid in the copy.", warning = true)
                if (info.scripts) Notice("This form has scripts that calculate or check values. PDF Master doesn’t run scripts, so check sums and dates yourself.")
                if (info.xfa == XfaForm.WITH_FIELDS) Notice("This form also has an XFA version. The copy keeps only the ordinary form, so that every app shows your answers.")
                if (here.isEmpty()) Text("Page ${p + 1} has no fields.", style = MaterialTheme.typography.bodyMedium)
                for (f in here) androidx.compose.runtime.key(f.name) { FieldRow(f, values(f), f in missing) { tap(f, null) } }
                if (info.unsupported > 0) Text("${info.unsupported} ${if (info.unsupported == 1) "field" else "fields"} for signatures or passwords can’t be filled in here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (pages.size > 1 || here.isEmpty()) {
                    val next = pages.firstOrNull { it > p } ?: pages.first()
                    if (next != p) SecondaryButton("Fields on page ${next + 1}", { scope.launch { pager.animateScrollToPage(next) } }, icon = Ic.ChevronRight)
                }
                if (changes.isNotEmpty()) SecondaryButton("Undo all answers", { form.value = emptyMap() }, icon = Ic.Reset)
            },
            saveTab(name, { name = it }) {
                ToggleRow("Make answers permanent", flatten, { flatten = it }, "Turns the form into ordinary page content, so nobody can change the fields any more.")
            },
        ),
    ) {
        PreviewPager(sizes.size, { sizes[it].run { width / height } }, { "Page ${it + 1} of ${sizes.size}" }, pager) { i ->
            val onPage = remember(info, i) { info.fields.filter { !it.readOnly }.flatMap { f -> f.places.filter { it.page == i }.map { f to it } } }
            val color = MaterialTheme.colorScheme.primary
            val act by rememberUpdatedState<(FormField, String?) -> Unit> { f, o -> tap(f, o) }
            Box(Modifier.fillMaxSize().testTag("formpage${i + 1}").pointerInput(onPage) {
                detectTapGestures { o ->
                    val k = size.width / sizes[i].width
                    fun far(r: com.pdfmaster.core.domain.RectPt) = maxOf(r.left * k - o.x, o.x - r.right * k, r.top * k - o.y, o.y - r.bottom * k)
                    // Boxes are often smaller than a fingertip.
                    onPage.minByOrNull { far(it.second.rect) }?.takeIf { far(it.second.rect) < 16.dp.toPx() }?.let { (f, p) -> act(f, p.option) }
                }
            }) {
                PageImage(shown, i, Modifier.fillMaxSize(), keep = true)
                Canvas(Modifier.fillMaxSize()) {
                    val k = size.width / sizes[i].width
                    for ((_, p) in onPage) {
                        val at = Offset(p.rect.left * k, p.rect.top * k)
                        val s = Size(p.rect.width * k, p.rect.height * k)
                        drawRect(color.copy(alpha = 0.10f), at, s)
                        drawRect(color.copy(alpha = 0.55f), at, s, style = Stroke(1.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** The document with the answers in it, written by the same code that saves the form. */
@Composable
private fun rememberFilled(vm: ToolViewModel, doc: WorkingDoc, changes: Map<String, List<String>>): androidx.compose.runtime.State<File> {
    val current = remember(doc.file) { mutableStateOf(doc.file) }
    fun drop(f: File) { if (f != doc.file) f.parentFile?.deleteRecursively() }
    LaunchedEffect(doc.file, changes) {
        val old = current.value
        // Also without changes: some forms come without a picture of the answers they already have.
        if (changes.isNotEmpty()) delay(200)
        current.value = vm.tryFill(doc, changes) ?: return@LaunchedEffect
        // The old picture may still be read for a moment.
        withContext(NonCancellable) { delay(400); if (old != current.value) drop(old) }
    }
    DisposableEffect(doc.file) { onDispose { drop(current.value) } }
    return current
}

@Composable
private fun FieldRow(f: FormField, values: List<String>, missing: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val check = f.kind == FieldKind.CHECK
    Row(
        Modifier.fillMaxWidth().heightIn(min = Space.touch).clip(MaterialTheme.shapes.small)
            .then(if (check) Modifier.toggleable(values.isNotEmpty(), !f.readOnly, Role.Checkbox) { onClick() } else Modifier.clickable(!f.readOnly, onClickLabel = "Fill in", onClick = onClick)).padding(vertical = Space.xs),
        Arrangement.spacedBy(Space.m), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(f.label + if (f.required) " *" else "", style = MaterialTheme.typography.labelMedium, color = if (missing) c.error else c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!check) Text(f.shown(values).ifBlank { if (f.readOnly) "–" else if (f.kind == FieldKind.TEXT) "Tap to write" else "Tap to choose" }, style = MaterialTheme.typography.bodyLarge, color = if (values.isEmpty()) c.onSurfaceVariant else c.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        when {
            check -> Checkbox(values.isNotEmpty(), null, enabled = !f.readOnly)
            f.readOnly -> Icon(Ic.Protected, "Can’t be changed", Modifier.size(20.dp), tint = c.onSurfaceVariant)
            f.kind == FieldKind.TEXT -> Icon(Ic.Edit, null, Modifier.size(20.dp), tint = c.primary)
            else -> Icon(Ic.ChevronDown, null, Modifier.size(20.dp), tint = c.primary)
        }
    }
}

@Composable
private fun TextFieldDialog(f: FormField, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val problem = FormRules.problem(f, listOf(text))
    GlassDialog(
        onDismissRequest = onDismiss, title = { Text(f.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                AppTextField(text, { text = it }, "Your answer", singleLine = !f.multiline, error = problem, support = if (f.maxLength > 0) "${text.codePointCount(0, text.length)} of ${f.maxLength} characters" else null)
            }
        },
        confirmButton = { TextButton({ onDone(text) }, enabled = problem == null) { Text("Done") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun OptionDialog(f: FormField, initial: List<String>, onDone: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(initial) }
    val own = f.custom && chosen.none { v -> f.options.any { it.value == v } }
    GlassDialog(
        onDismissRequest = onDismiss, title = { Text(f.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                if (f.custom) AppTextField(if (own) chosen.firstOrNull().orEmpty() else "", { chosen = listOf(it).filter { t -> t.isNotEmpty() } }, "Other answer")
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(f.options) { o ->
                        val on = o.value in chosen
                        val m = Modifier.fillMaxWidth().heightIn(min = Space.touch).clip(MaterialTheme.shapes.small)
                        Row(
                            if (f.multiple) m.toggleable(on, role = Role.Checkbox) { chosen = if (on) chosen - o.value else chosen + o.value } else m.selectable(on, role = Role.RadioButton) { chosen = listOf(o.value) },
                            Arrangement.spacedBy(Space.m), Alignment.CenterVertically,
                        ) {
                            if (f.multiple) Checkbox(on, null) else RadioButton(on, null)
                            Text(o.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onDone(f.options.map { it.value }.filter { it in chosen }.ifEmpty { chosen }) }, enabled = FormRules.problem(f, chosen) == null) { Text("Done") } },
        dismissButton = {
            Row {
                if (f.canClear && chosen.isNotEmpty()) TextButton({ chosen = emptyList() }) { Text("Clear") }
                TextButton(onDismiss) { Text("Cancel") }
            }
        },
    )
}
