package com.pdfmaster.docs.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pdfmaster.docs.ui.UserMessage
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra

/** Slim bar: title, an optional line of detail, and the few actions a screen needs all the time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(title: String, onBack: (() -> Unit)?, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) = TopAppBar(
    title = {
        Column {
            Text(title, style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    },
    navigationIcon = { if (onBack != null) ActionIcon(Ic.Back, "Back", onBack) },
    actions = actions, expandedHeight = 56.dp,
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
)

@Composable
fun AppScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = { AppTopBar(title, onBack, subtitle, actions) },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        content = content,
    )
}

/** Gives way a little under the finger. Stands still when the system's animations are turned off. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "press")
    return graphicsLayer { scaleX = k; scaleY = k }
}

@Composable
fun ActionIcon(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true, selected: Boolean = false, tint: Color? = null) {
    IconButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.size(Space.touch).then(
            if (selected) Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer) else Modifier,
        ).semantics { if (selected) stateDescription = "Selected" },
    ) {
        Icon(
            icon, contentDescription = label,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                tint != null -> tint
                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/** Lets short captions shrink a little instead of losing letters when the user's text size is large. */
internal fun shrink(style: TextStyle) = TextAutoSize.StepBased(7.sp, style.fontSize, 0.5.sp)

/** Icon with a caption for contextual toolbars. */
@Composable
fun LabeledAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true, selected: Boolean = false, modifier: Modifier = Modifier) {
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier
            .widthIn(min = 64.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = fg)
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, autoSize = shrink(MaterialTheme.typography.labelSmall))
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false) {
    Button(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled && !busy, shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrink(LocalTextStyle.current))
    }
}

/** Centers forms and lists in a comfortable width on tablets. */
fun Modifier.formWidth() = fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = Space.column).fillMaxWidth()

/** With [onTint] the button stands on a colored card and is as tall as the main button beside it. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onTint: Boolean = false) {
    androidx.compose.material3.FilledTonalButton(
        onClick, modifier.heightIn(min = if (onTint) 52.dp else Space.touch), enabled = enabled, shape = MaterialTheme.shapes.medium,
        colors = if (onTint) ButtonDefaults.filledTonalButtonColors(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.onSurface) else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrink(LocalTextStyle.current))
    }
}

/** Fixed bar that always names the result of the main action. */
@Composable
fun ExportBar(hint: String?, label: String, onClick: () -> Unit, enabled: Boolean = true, busy: Boolean = false, icon: ImageVector? = null) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.navigationBarsPadding().padding(horizontal = Space.l, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Text(
                hint.orEmpty(), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            PrimaryButton(label, onClick, Modifier.testTag("export"), icon, enabled, busy)
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        action?.invoke()
    }
}

/** Card with a fine border. Reacts to touch when it can be tapped. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Surface(onClick, modifier.fillMaxWidth().pressScale(source), shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, border = border, interactionSource = source) { Column(content = content) }
    } else {
        Surface(modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, border = border) { Column(content = content) }
    }
}

/** Settings group with a title inside one panel. */
@Composable
fun SettingsCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Panel(modifier) {
        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

/** All options side by side, in more lines when needed. With [scroll] they stay in one line that can be moved. */
@Composable
fun <T> ChoiceRow(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, scroll: Boolean = false, icon: (T) -> ImageVector? = { null }) {
    if (scroll) {
        Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            for (o in options) ChoiceChip(label(o), o == selected, icon = icon(o)) { onSelect(o) }
        }
    } else {
        FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            for (o in options) ChoiceChip(label(o), o == selected, icon = icon(o)) { onSelect(o) }
        }
    }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.primary else colors.surfaceContainerHigh,
        contentColor = if (selected) colors.onPrimary else colors.onSurface,
        modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, color = if (enabled) Color.Unspecified else colors.onSurface.copy(alpha = .4f))
        }
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, description: String? = null, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Space.touch).clip(RoundedCornerShape(10.dp)).toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Space.m)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, null, enabled = enabled)
    }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, format: (Float) -> String, steps: Int = 0) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(format(value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value.coerceIn(range), onChange, valueRange = range, steps = steps,
            modifier = Modifier.semantics { contentDescription = title; stateDescription = format(value) },
        )
    }
}

@Composable
fun AppTextField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, support: String? = null,
    number: Boolean = false, singleLine: Boolean = true, placeholder: String? = null, suffix: String? = null,
) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine, isError = error != null,
        supportingText = (error ?: support)?.let { { Text(it) } }, placeholder = placeholder?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } }, shape = MaterialTheme.shapes.small,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
    )
}

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, support: String? = null) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, isError = error != null,
        supportingText = (error ?: support)?.let { { Text(it) } }, shape = MaterialTheme.shapes.small,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            ActionIcon(if (visible) Ic.EyeOff else Ic.Eye, if (visible) "Hide password" else "Show password", { visible = !visible })
        },
    )
}

@Composable
fun Notice(text: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    val bg = if (warning) MaterialTheme.extra.warningContainer else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (warning) MaterialTheme.extra.onWarningContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(Space.m), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(if (warning) Ic.Warning else Ic.Info, null, Modifier.size(20.dp), tint = fg)
        Text(text, style = MaterialTheme.typography.bodySmall, color = fg)
    }
}

@Composable
fun LoadingState(text: String = "Opening…", modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(Space.l))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
            Icon(icon, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(Space.l))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Space.xs))
        Text(body, Modifier.widthIn(max = 380.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(Space.xl))
            action()
        }
    }
}

@Composable
fun ErrorState(message: UserMessage, modifier: Modifier = Modifier, action: @Composable () -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.Center, Alignment.CenterHorizontally) {
        EmptyState(Ic.Warning, message.title, message.body, action = action)
    }
}

@Composable
fun MessageDialog(message: UserMessage, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(message.title) }, text = { Text(message.body) },
        confirmButton = { TextButton(onDismiss) { Text("OK") } },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, dismiss: String = "Cancel", destructive: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(body) },
        confirmButton = {
            TextButton({ onConfirm() }) { Text(confirm, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
        },
        dismissButton = { TextButton(onDismiss) { Text(dismiss) } },
    )
}

@Composable
fun TextDialog(title: String, label: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, number: Boolean = false, support: String? = null, multiline: Boolean = false, validate: (String) -> String? = { null }) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val error = validate(text)
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { AppTextField(text, { text = it }, label, number = number, support = support, singleLine = !multiline, error = error.takeIf { text.isNotEmpty() }) },
        confirmButton = { TextButton({ onConfirm(text) }, enabled = text.isNotBlank() && error == null) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PasswordDialog(title: String, body: String, error: String?, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Text(body)
                PasswordField(text, { text = it }, "Password", error = error)
            }
        },
        confirmButton = { TextButton({ onSubmit(text) }, enabled = text.isNotEmpty()) { Text("Open") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

private val swatches = listOf(0xFF101828, 0xFFFFFFFF, 0xFFD92D20, 0xFFF79009, 0xFFFFD60A, 0xFF12B76A, 0xFF0BA5EC, 0xFF1D4ED8, 0xFF7A5AF8, 0xFFEE46BC, 0xFF8B5E34, 0xFF667085)
private val swatchNames = listOf("Black", "White", "Red", "Orange", "Yellow", "Green", "Sky blue", "Blue", "Violet", "Pink", "Brown", "Gray")

/** Colour picker. Keeps the alpha of [color] unchanged. */
@Composable
fun ColorRow(color: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    // The chosen color is in sight from the start.
    val first = swatches.indexOfFirst { (it and 0xFFFFFF).toInt() == (color and 0xFFFFFF) }
    val scroll = rememberScrollState(with(LocalDensity.current) { ((first - 3).coerceAtLeast(0) * 50).dp.roundToPx() })
    Row(modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        swatches.forEachIndexed { i, c ->
            val rgb = (c and 0xFFFFFF).toInt()
            val on = (color and 0xFFFFFF) == rgb
            Box(
                Modifier.size(Space.touch).clip(CircleShape).selectable(on, role = Role.RadioButton) { onChange((color and 0xFF000000.toInt()) or rgb) }
                    .semantics { contentDescription = swatchNames[i] },
                Alignment.Center,
            ) {
                Surface(Modifier.size(size), CircleShape, Color(c), border = BorderStroke(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                    if (on) Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(Ic.Check, null, Modifier.size(18.dp), tint = if (i == 1 || i == 4) Color.Black else Color.White) }
                }
            }
        }
    }
}

@Composable
fun FoldSection(title: String, initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Panel {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = if (open) "Collapse" else "Expand") { open = !open }.padding(horizontal = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(if (open) Ic.ChevronUp else Ic.ChevronDown, null)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = Space.l, end = Space.l, bottom = Space.l), verticalArrangement = Arrangement.spacedBy(Space.m), content = content)
        }
    }
}

/** A chip that is on or off by itself. */
@Composable
fun ToggleChip(text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) c.primaryContainer else c.surfaceContainerHigh).toggleable(on, role = Role.Checkbox, onValueChange = onChange).padding(horizontal = 14.dp, vertical = 10.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        if (on) Icon(Ic.Check, null, Modifier.size(18.dp), tint = c.onPrimaryContainer)
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) c.onPrimaryContainer else c.onSurface)
    }
}

/** A small whole number with buttons for one more and one less. */
@Composable
fun Stepper(title: String, value: Int, range: IntRange, onChange: (Int) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Ic.Minus, "Fewer ${title.lowercase()}", { onChange(value - 1) }, enabled = value > range.first)
        Text("$value", Modifier.widthIn(min = 36.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        ActionIcon(Ic.Add, "More ${title.lowercase()}", { onChange(value + 1) }, enabled = value < range.last)
    }
}
