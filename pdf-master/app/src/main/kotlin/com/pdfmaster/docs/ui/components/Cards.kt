package com.pdfmaster.docs.ui.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import com.pdfmaster.docs.ui.theme.GlassShape
import com.pdfmaster.docs.ui.theme.glass
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.ui.Category
import com.pdfmaster.docs.ui.PageImage
import com.pdfmaster.docs.ui.Tool
import com.pdfmaster.docs.ui.accent
import com.pdfmaster.docs.ui.icons.Ic
import com.pdfmaster.docs.ui.theme.Accent
import com.pdfmaster.docs.ui.theme.Space
import com.pdfmaster.docs.ui.theme.extra
import com.pdfmaster.docs.ui.theme.tileColor
import com.pdfmaster.docs.ui.tools.DocThumb
import com.pdfmaster.docs.ui.tools.describe
import java.io.File

/** White icon on a small coloured glass of its family, with light falling in from above. */
@Composable
fun IconBadge(icon: ImageVector, accent: Accent, size: Dp = 44.dp) {
    val shape = RoundedCornerShape(size * 0.31f)
    Box(
        Modifier.size(size).background(Brush.linearGradient(listOf(accent.light, accent.deep)), shape)
            .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.5f to Color.Transparent), shape)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.08f))), shape),
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(size * 0.58f), tint = Color.White) }
}

/** Search field that filters while typing. */
@Composable
fun SearchBar(query: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    val c = MaterialTheme.colorScheme
    TextField(
        query, onChange, modifier.fillMaxWidth().glass(GlassShape.capsule),
        placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, shape = GlassShape.capsule, textStyle = LocalTextStyle.current,
        leadingIcon = { Icon(Ic.Search, null, Modifier.padding(start = Space.xs), tint = c.primary) },
        trailingIcon = { if (query.isNotEmpty()) ActionIcon(Ic.Close, "Clear search", { onChange("") }) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions { focus.clearFocus() },
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        ),
    )
}

/** The first thing most people want, on coloured glass. */
@Composable
fun HeroCard(title: String, body: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val x = MaterialTheme.extra
    val source = remember { MutableInteractionSource() }
    val shape = GlassShape.card
    Column(
        modifier.pressScale(source).background(Brush.linearGradient(listOf(x.heroStart, x.heroEnd)), shape).clip(shape)
            .drawBehind {
                // Light that falls through the glass from the upper right.
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), Offset(size.width, 0f), size.maxDimension * 0.75f), size.maxDimension * 0.75f, Offset(size.width, 0f))
            }
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.34f))), shape)
            .clickable(source, ripple(color = Color.White), role = Role.Button, onClick = onClick).padding(Space.l),
        Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier.size(52.dp).background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(17.dp)).border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(17.dp)), Alignment.Center,
        ) { Icon(icon, null, Modifier.size(28.dp), tint = Color.White) }
        Column(Modifier.padding(top = Space.m)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, autoSize = shrink(MaterialTheme.typography.titleLarge))
            Text(body, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun QuickActionCard(text: String, icon: ImageVector, accent: Accent, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier.pressScale(source).glass(GlassShape.card).clip(GlassShape.card).clickable(source, ripple(), role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 10.dp, vertical = Space.s),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        IconBadge(icon, accent, 40.dp)
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, autoSize = shrink(MaterialTheme.typography.labelLarge))
    }
}

/** A tool on Home. Touch and hold opens the favorites menu; a star marks favorites. */
@Composable
fun ToolCard(t: Tool, favourite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    var menu by remember { mutableStateOf(false) }
    Box(
        modifier.testTag("tool_${t.name}").fillMaxWidth().pressScale(source).glass(GlassShape.card).clip(GlassShape.card)
            .combinedClickable(source, ripple(), onLongClickLabel = if (favourite) "Remove from favorites" else "Add to favorites", onLongClick = { menu = true }, onClick = onClick)
            .semantics { if (favourite) stateDescription = "Favorite" },
    ) {
            Column(Modifier.fillMaxWidth().padding(Space.m)) {
                IconBadge(t.icon, t.accent(), 48.dp)
                Spacer(Modifier.height(10.dp))
                Text(t.title, style = MaterialTheme.typography.labelLarge, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (favourite) Icon(Ic.StarOn, null, Modifier.align(Alignment.TopEnd).padding(Space.m).size(16.dp), tint = MaterialTheme.extra.star)
            GlassMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Open") }, { menu = false; onClick() }, leadingIcon = { Icon(t.icon, null) })
                DropdownMenuItem({ Text(if (favourite) "Remove from favorites" else "Add to favorites") }, { menu = false; onToggle() }, leadingIcon = { Icon(if (favourite) Ic.Star else Ic.StarOn, null) })
            }
    }
}

/** A tool with its explanation, for lists and search results. */
@Composable
fun ToolRow(t: Tool, favourite: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onToggle: () -> Unit) = Panel(modifier, onClick) {
    Row(Modifier.padding(start = Space.m, top = 10.dp, bottom = 10.dp, end = Space.xs), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
        IconBadge(t.icon, t.accent())
        Column(Modifier.weight(1f)) {
            Text(t.title, style = MaterialTheme.typography.titleSmall)
            Text(t.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ActionIcon(
            if (favourite) Ic.StarOn else Ic.Star, if (favourite) "Remove ${t.title} from favorites" else "Add ${t.title} to favorites", onToggle,
            tint = if (favourite) MaterialTheme.extra.star else MaterialTheme.colorScheme.outline,
        )
    }
}

/** Title of a tool family. Tapping it folds the family away. */
@Composable
fun ToolCategoryHeader(c: Category, count: Int, open: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    val a = c.accent(MaterialTheme.extra)
    val turn by animateFloatAsState(if (open) 0f else -90f, label = "chevron")
    Row(
        modifier.fillMaxWidth().heightIn(min = Space.touch).clip(MaterialTheme.shapes.small).clickable(onClickLabel = if (open) "Collapse" else "Expand", onClick = onToggle)
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).background(a.soft, RoundedCornerShape(10.dp)), Alignment.Center) { Icon(c.icon, null, Modifier.size(18.dp), tint = a.ink) }
        Text(c.title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Box(Modifier.clip(RoundedCornerShape(50)).background(a.soft).padding(horizontal = 10.dp, vertical = 3.dp)) { Text("$count", style = MaterialTheme.typography.labelMedium, color = a.ink) }
        Icon(Ic.ChevronDown, null, Modifier.padding(end = Space.xs).size(20.dp).graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Small card of a document for horizontal lists. */
@Composable
fun RecentFileCard(d: DocumentEntity, repo: DocumentRepository, onOpen: () -> Unit, modifier: Modifier = Modifier, onMenu: () -> Unit) = Panel(modifier.width(252.dp), onOpen) {
    Row(Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        DocThumb(d, repo, Modifier.size(46.dp, 62.dp))
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val (facts, date) = describe(d).let { it.substringBeforeLast(" · ") to it.substringAfterLast(" · ") }
            Text(facts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        ActionIcon(Ic.More, "Actions for ${d.name}", onMenu)
    }
}

/** Real progress of a job. Without a known total it only shows that work is going on. */
@Composable
fun ProcessingIndicator(title: String, done: Int, total: Int, modifier: Modifier = Modifier, detail: String? = null) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (total <= 0) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (total > 0) Text("$done of $total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (total > 0) {
            val k by animateFloatAsState(done / total.toFloat(), label = "progress")
            LinearProgressIndicator({ k }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
        }
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One line of an action sheet. */
@Composable
fun SheetLine(icon: ImageVector, text: String, tint: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = Space.xl), Arrangement.spacedBy(Space.l), Alignment.CenterVertically) {
        Icon(icon, null, tint = tint)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }

/** One fact with its value, in tables of document details. */
@Composable
fun FactRow(label: String, value: String) = Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.spacedBy(Space.m)) {
    Text(label, Modifier.weight(0.42f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, Modifier.weight(0.58f), style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), Alignment.Center) { content() }

/** A page in a grid, framed in [color] while it is [marked]. The [caption] says what the mark means. */
@Composable
fun PdfPageThumbnail(file: File, page: Int, size: SizePt, marked: Boolean, color: Color, caption: String, modifier: Modifier = Modifier, dim: Boolean = false) {
    val ratio = (size.width / size.height).coerceIn(0.1f, 10f)
    Column(modifier.clip(MaterialTheme.shapes.small), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.76f).clip(MaterialTheme.shapes.small).background(if (marked) color.copy(alpha = 0.16f) else tileColor())
                .border(if (marked) 2.5.dp else 1.dp, if (marked) color else Color.Transparent, MaterialTheme.shapes.small).padding(9.dp),
            Alignment.Center,
        ) { PageImage(file, page, Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 0.76f).alpha(if (marked || !dim) 1f else 0.6f)) }
        Text(caption, Modifier.padding(vertical = 3.dp), style = MaterialTheme.typography.labelMedium, color = if (marked) color else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
