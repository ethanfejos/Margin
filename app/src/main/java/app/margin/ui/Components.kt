package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.margin.ui.theme.Bg0
import app.margin.ui.theme.Bg1
import app.margin.ui.theme.Card
import app.margin.ui.theme.CardBorder
import app.margin.ui.theme.Dot
import app.margin.ui.theme.Glow
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid

/** Deep green page with a soft glow near the top. */
@Composable
fun GreenBackground(
    modifier: Modifier = Modifier,
    glowY: Float = 0.12f,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Bg1, Bg0, Bg0)))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Glow.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * glowY),
                        radius = size.width * 0.95f,
                    )
                )
            },
        content = content,
    )
}

/** Frosted card: faint white fill and hairline border. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val base = modifier
        .clip(shape)
        .background(Card)
        .border(1.dp, CardBorder, shape)
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(padding),
        content = content,
    )
}

@Composable
fun LimeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingPlus: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
) {
    Row(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(if (enabled) Lime else Lime.copy(alpha = 0.3f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 20.dp, end = if (trailingPlus) 6.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (trailingPlus) Arrangement.SpaceBetween else Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = OnLime, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = OnLime, style = MaterialTheme.typography.titleSmall)
        if (trailingPlus) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(OnLime),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, null, tint = Lime) }
        }
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
) {
    Row(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(Color(0x1CFFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = TextHi, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = if (enabled) TextHi else TextLo, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
fun RoundButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    filled: Boolean = false,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) Lime else Color(0x1CFFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (filled) OnLime else TextHi, modifier = Modifier.size(size * 0.45f))
    }
}

/** Small tracked capitals, e.g. LIBRARY or WANTS TO COME BACK. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = TextLo) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, modifier = modifier)
}

/** Two-line headline: a bold line, then a light line with an optional lime, underlined word. */
@Composable
fun Headline(
    bold: String,
    light: String,
    modifier: Modifier = Modifier,
    accent: String? = null,
    size: TextUnit = 34.sp,
) {
    val style = MaterialTheme.typography.displaySmall.copy(fontSize = size, lineHeight = size * 1.08f)
    Column(modifier) {
        Text(bold, style = style, color = TextHi)
        Text(
            buildAnnotatedString {
                val i = if (accent != null) light.indexOf(accent) else -1
                if (accent == null || i < 0) {
                    append(light)
                } else {
                    append(light.substring(0, i))
                    withStyle(SpanStyle(color = Lime, textDecoration = TextDecoration.Underline)) { append(accent) }
                    append(light.substring(i + accent.length))
                }
            },
            style = style.copy(fontWeight = FontWeight.Light),
            color = TextHi,
        )
    }
}

/** Bold, underlined anchor, used as the title of a thought. */
@Composable
fun AnchorTitle(text: String, modifier: Modifier = Modifier, size: TextUnit = 16.sp) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = size,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
        ),
        color = TextHi,
    )
}

fun chapterNumber(chapter: String): String? = Regex("\\d+").find(chapter)?.value

/** CHAPTER label over a big number, aligned right. */
@Composable
fun ChapterBadge(chapter: String, modifier: Modifier = Modifier, size: TextUnit = 34.sp) {
    if (chapter.isBlank()) return
    val n = chapterNumber(chapter)
    Column(modifier, horizontalAlignment = Alignment.End) {
        Eyebrow("Chapter")
        if (n != null) {
            Text(n, style = MaterialTheme.typography.displaySmall.copy(fontSize = size, lineHeight = size), color = TextMid)
        } else {
            Text(chapter, style = MaterialTheme.typography.titleSmall, color = TextMid)
        }
    }
}

@Composable
fun DotLabel(text: String, modifier: Modifier = Modifier, color: Color = Dot) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Eyebrow(text, color = TextMid)
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    LIBRARY("Library", Icons.AutoMirrored.Filled.LibraryBooks),
    YOU("You", Icons.Filled.Person),
}

/** Floating pill tab bar with a round add button beside it. */
@Composable
fun FloatingNav(selected: Tab, onSelect: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(Color(0xE6143428))
                .border(1.dp, CardBorder, CircleShape)
                .padding(5.dp),
        ) {
            Tab.entries.forEach { tab ->
                val on = tab == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (on) Color(0x24FFFFFF) else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon, null, tint = if (on) TextHi else TextMid, modifier = Modifier.size(20.dp))
                    Text(tab.label, fontSize = 10.sp, color = if (on) TextHi else TextMid)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Color(0xE6143428))
                .border(1.dp, CardBorder, CircleShape)
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Add, "Add book", tint = TextHi) }
    }
}

// ---------------- Tags, links and small controls ----------------

/** Thought text with #tags and [[links]] in lime. */
fun taggedText(text: String): androidx.compose.ui.text.AnnotatedString = buildAnnotatedString {
    append(text)
    app.margin.data.Tags.tagRanges(text).forEach {
        addStyle(SpanStyle(color = Lime), it.first, it.last + 1)
    }
    app.margin.data.Tags.linkRanges(text).forEach {
        addStyle(SpanStyle(color = Lime, textDecoration = TextDecoration.Underline), it.first, it.last + 1)
    }
}

/** Colours #tags and [[links]] while typing. */
object TagHighlight : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText =
        androidx.compose.ui.text.input.TransformedText(taggedText(text.text), androidx.compose.ui.text.input.OffsetMapping.Identity)
}

@Composable
fun ThoughtText(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = app.margin.ui.theme.ThoughtStyle) {
    Text(taggedText(text), modifier = modifier, style = style)
}

@Composable
fun TagChip(tag: String, onClick: (() -> Unit)? = null) {
    Text(
        "#$tag",
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = Lime,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(Lime.copy(alpha = 0.12f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Small pill, e.g. a shelf name or a linked thought. */
@Composable
fun Pill(
    text: String,
    background: Color,
    color: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

/** Pill-shaped segmented switch, e.g. Books / Shelves / Tags. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(Card)
            .border(1.dp, CardBorder, CircleShape)
            .padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(if (on) Lime else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (on) OnLime else TextMid,
                )
            }
        }
    }
}
