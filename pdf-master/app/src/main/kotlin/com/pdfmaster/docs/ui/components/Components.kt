package com.pdfmaster.docs.ui.components

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ripple
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import com.pdfmaster.docs.ui.theme.BlurBehind
import com.pdfmaster.docs.ui.theme.canBlurBehind
import com.pdfmaster.docs.ui.theme.Glass
import com.pdfmaster.docs.ui.theme.GlassLevel
import com.pdfmaster.docs.ui.theme.LocalGlass
import com.pdfmaster.docs.ui.theme.chosenColor
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.backdrop
import com.pdfmaster.docs.ui.theme.glass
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

/** Slim bar: a round back button, the title with an optional line of detail, and the few actions a screen needs all the time in one capsule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(title: String, onBack: (() -> Unit)?, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null, actions: (@Composable RowScope.() -> Unit)? = null) = TopAppBar(
    title = {
        Column(Modifier.padding(start = if (onBack == null) 0.dp else Space.xs, end = Space.xs)) {
            Text(title, style = if (onBack == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge, maxLines = 1, autoSize = TextAutoSize.StepBased(14.sp, if (onBack == null) MaterialTheme.typography.headlineMedium.fontSize else MaterialTheme.typography.titleLarge.fontSize, 1.sp), overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    },
    navigationIcon = { if (onBack != null) BackButton(onBack) },
    actions = {
        if (actions != null) Capsule(Modifier.padding(end = Space.xs), content = actions)
        trailing?.invoke()
        Spacer(Modifier.width(Space.xs))
    },
    expandedHeight = 60.dp,
    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
)

/** The way back, on a round glass. */
@Composable
fun BackButton(onBack: () -> Unit, icon: ImageVector = Ic.Back, label: String = "Back") = Box(Modifier.size(Space.touch), Alignment.Center) {
    Box(Modifier.size(42.dp).glass(GlassShape.circle))
    ActionIcon(icon, label, onBack)
}

/** Icon buttons that belong together, on one glass. */
@Composable
fun Capsule(modifier: Modifier = Modifier, kind: Glass = Glass.CARD, content: @Composable RowScope.() -> Unit) = Box(modifier, Alignment.Center) {
    Box(Modifier.matchParentSize().padding(vertical = 3.dp).glass(GlassShape.capsule, kind))
    Row(verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun AppScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        Modifier.backdrop(),
        topBar = { AppTopBar(title, onBack, subtitle, trailing, actions) },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground,
        content = content,
    )
}

/** Height that the floating navigation covers at the bottom of the main screens, including the system's own bar. */
val LocalDock = compositionLocalOf { 0.dp }

/** Gives way a little under the finger. Stands still when the system's animations are turned off. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 0.965f else 1f, spring(0.6f, 900f), label = "press")
    return graphicsLayer { scaleX = k; scaleY = k }
}

@Composable
fun ActionIcon(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true, selected: Boolean = false, tint: Color? = null) {
    IconButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.size(Space.touch).then(
            if (selected) Modifier.padding(3.dp).clip(CircleShape).background(chosenColor()) else Modifier,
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
    val on by animateColorAsState(chosenColor().let { if (selected) it else it.copy(alpha = 0f) }, tween(180), label = "selected")
    val lift by animateFloatAsState(if (selected) 1.08f else 1f, spring(0.55f, 600f), label = "lift")
    Column(
        modifier
            .widthIn(min = 64.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
            .background(on)
            .selectable(selected, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(23.dp).graphicsLayer { scaleX = lift; scaleY = lift }, tint = fg)
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, autoSize = shrink(MaterialTheme.typography.labelSmall))
    }
}

/** The main action: a capsule in the brand's blue with light on its upper edge. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false) {
    val on = enabled && !busy
    val source = remember { MutableInteractionSource() }
    Button(
        onClick, modifier.heightIn(min = 52.dp).pressScale(source).then(if (on) Modifier.brandFill(GlassShape.capsule) else Modifier), enabled = on, shape = GlassShape.capsule,
        colors = ButtonDefaults.buttonColors(Color.Transparent, MaterialTheme.colorScheme.onPrimary), interactionSource = source,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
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

/** The fill of main buttons. */
@Composable
fun Modifier.brandFill(shape: Shape): Modifier = glass(shape, Glass.HIGHLIGHT)

/** Centers forms and lists in a comfortable width on tablets. */
fun Modifier.formWidth() = fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = Space.column).fillMaxWidth()

/** With [onTint] the button stands on a colored card and is as tall as the main button beside it. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onTint: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick, modifier.heightIn(min = if (onTint) 52.dp else Space.touch).pressScale(source).glass(GlassShape.capsule, wash = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.07f else 0f)), enabled = enabled, shape = GlassShape.capsule,
        colors = ButtonDefaults.buttonColors(Color.Transparent, MaterialTheme.colorScheme.onPrimaryContainer, Color.Transparent), interactionSource = source,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrink(LocalTextStyle.current))
    }
}

/** A dividing line that fades out at both ends. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.outlineVariant
    Box(modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, c, c, Color.Transparent))))
}

/** Fixed bar that always names the result of the main action. */
@Composable
fun ExportBar(hint: String?, label: String, onClick: () -> Unit, enabled: Boolean = true, busy: Boolean = false, icon: ImageVector? = null) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.extra.glass.sheet)) {
        Hairline()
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

/** A card of glass. Reacts to touch when it can be tapped. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = GlassShape.card
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Column(modifier.fillMaxWidth().pressScale(source).glass(shape).clip(shape).clickable(source, ripple(), role = Role.Button, onClick = onClick), content = content)
    } else {
        Column(modifier.fillMaxWidth().glass(shape).clip(shape), content = content)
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
    val c = MaterialTheme.colorScheme
    val fg = if (selected) c.onPrimaryContainer else if (enabled) c.onSurface else c.onSurface.copy(alpha = .4f)
    Row(
        Modifier.heightIn(min = 44.dp).glass(GlassShape.chip, if (selected) Glass.TINT else Glass.INSET).clip(GlassShape.chip)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = fg)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, color = fg)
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

/** Fields are pressed into the glass; the edge becomes clear as soon as one is in use. */
@Composable
private fun fieldColors() = MaterialTheme.extra.glass.inset.top.let {
    OutlinedTextFieldDefaults.colors(focusedContainerColor = it, unfocusedContainerColor = it, errorContainerColor = it, unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
}

@Composable
fun AppTextField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, support: String? = null,
    number: Boolean = false, singleLine: Boolean = true, placeholder: String? = null, suffix: String? = null,
) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine, isError = error != null,
        supportingText = (error ?: support)?.let { { Text(it) } }, placeholder = placeholder?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } }, shape = GlassShape.chip, colors = fieldColors(),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
    )
}

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, support: String? = null) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, isError = error != null,
        supportingText = (error ?: support)?.let { { Text(it) } }, shape = GlassShape.chip, colors = fieldColors(),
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
        Box(Modifier.size(92.dp).glass(GlassShape.panel), Alignment.Center) {
            CircularProgressIndicator(Modifier.size(56.dp), strokeWidth = 3.dp, trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            Icon(Ic.Document, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(Space.l))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).glass(GlassShape.panel, wash = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)), Alignment.Center) {
            Icon(icon, null, Modifier.size(38.dp), tint = MaterialTheme.colorScheme.primary)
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

/** What a dialog or sheet is made of: clearer where the phone blurs the page behind it, and dense where it can't. */
@Composable
private fun dense(blurred: Boolean = canBlurBehind()): Color {
    if (LocalGlass.current == GlassLevel.SOLID) return MaterialTheme.colorScheme.surfaceContainerLow
    return MaterialTheme.extra.glass.float.top.copy(alpha = if (!blurred) 0.985f else if (MaterialTheme.extra.dark) 0.86f else 0.82f)
}

/** Dialogs stand on dense glass, because what they say matters more than what is behind them. */
@Composable
fun GlassDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, dismissButton: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null, text: (@Composable () -> Unit)? = null) =
    AlertDialog(onDismissRequest, { BlurBehind(); confirmButton() }, Modifier.border(1.dp, MaterialTheme.extra.glass.float.let { Brush.verticalGradient(listOf(it.lit, it.mid)) }, MaterialTheme.shapes.extraLarge), dismissButton, title = title, text = text, containerColor = dense(), tonalElevation = 0.dp)

@Composable
fun GlassMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = DropdownMenu(
    expanded, onDismiss, shape = MaterialTheme.shapes.medium, containerColor = dense(false), tonalElevation = 0.dp, shadowElevation = 6.dp,
    border = BorderStroke(1.dp, MaterialTheme.extra.glass.float.shade), content = content,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(onDismiss, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), containerColor = dense(), tonalElevation = 0.dp) { BlurBehind(); content() }

@Composable
fun MessageDialog(message: UserMessage, onDismiss: () -> Unit) {
    GlassDialog(
        onDismissRequest = onDismiss, title = { Text(message.title) }, text = { Text(message.body) },
        confirmButton = { TextButton(onDismiss) { Text("OK") } },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, dismiss: String = "Cancel", destructive: Boolean = false) {
    GlassDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(body) },
        confirmButton = {
            TextButton({ onConfirm() }) { Text(confirm, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
        },
        dismissButton = { TextButton(onDismiss) { Text(dismiss) } },
    )
}

@Composable
fun TextDialog(title: String, label: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, number: Boolean = false, support: String? = null, multiline: Boolean = false, validate: (String) -> String? = { null }, extra: @Composable () -> Unit = {}) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val error = validate(text)
    GlassDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                AppTextField(text, { text = it }, label, number = number, support = support, singleLine = !multiline, error = error.takeIf { text.isNotEmpty() })
                extra()
            }
        },
        confirmButton = { TextButton({ onConfirm(text) }, enabled = text.isNotBlank() && error == null) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PasswordDialog(title: String, body: String, error: String?, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    GlassDialog(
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
        Modifier.heightIn(min = 44.dp).glass(GlassShape.chip, if (on) Glass.TINT else Glass.INSET).clip(GlassShape.chip).toggleable(on, role = Role.Checkbox, onValueChange = onChange).padding(horizontal = 14.dp, vertical = 10.dp),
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
    Row(Modifier.glass(GlassShape.capsule, Glass.INSET), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Ic.Minus, "Fewer ${title.lowercase()}", { onChange(value - 1) }, enabled = value > range.first)
        Text("$value", Modifier.widthIn(min = 36.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        ActionIcon(Ic.Add, "More ${title.lowercase()}", { onChange(value + 1) }, enabled = value < range.last)
    }
}

/** Views of one screen side by side on a glass rail. The chosen one stands on a raised piece that slides along. */
@Composable
fun <T> GlassTabs(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val at = remember { mutableStateMapOf<Int, Pair<Dp, Dp>>() }
    val scroll = rememberScrollState()
    val d = LocalDensity.current
    val index = options.indexOf(selected)
    val goal = at[index]
    LaunchedEffect(index, goal) { goal?.let { (x, w) -> with(d) { scroll.animateScrollTo((x.roundToPx() + w.roundToPx() / 2 - scroll.viewportSize / 2).coerceAtLeast(0)) } } }
    Box(modifier.glass(GlassShape.capsule, Glass.INSET).clip(GlassShape.capsule).horizontalScroll(scroll).padding(4.dp)) {
        if (goal != null) {
            val x by animateDpAsState(goal.first, spring(0.8f, 500f), label = "x")
            val w by animateDpAsState(goal.second, spring(0.8f, 500f), label = "width")
            Box(Modifier.offset(x).width(w).height(42.dp).glass(GlassShape.capsule))
        }
        Row {
            options.forEachIndexed { i, o ->
                val fg by animateColorAsState(if (i == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, label = "tab")
                Box(
                    Modifier.onGloballyPositioned { c -> with(d) { at[i] = c.positionInParent().x.toDp() to c.size.width.toDp() } }.height(42.dp).clip(GlassShape.capsule)
                        .selectable(i == index, role = Role.Tab) { onSelect(o) }.padding(horizontal = 16.dp),
                    Alignment.Center,
                ) { Text(label(o), style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1) }
            }
        }
    }
}
