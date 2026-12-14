package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.margin.data.AppData
import app.margin.data.Book
import app.margin.data.Shelf
import app.margin.ui.theme.Lime

data class SpineColor(val bg: Color, val fg: Color, val band: Color)

private val Gold = Color(0xD9D6BE82)
private val InkBand = Color(0x8C1E140A)

val SpinePalette = listOf(
    SpineColor(Color(0xFF24324F), Color(0xFFE6DDC8), Gold),
    SpineColor(Color(0xFF6E2B2B), Color(0xFFEBD9B4), Gold),
    SpineColor(Color(0xFF2F4A36), Color(0xFFE6DDC8), Gold),
    SpineColor(Color(0xFF285457), Color(0xFFF1EBDD), InkBand),
    SpineColor(Color(0xFFA8813A), Color(0xFF1F160A), InkBand),
    SpineColor(Color(0xFFE6DDC8), Color(0xFF2B2620), InkBand),
    SpineColor(Color(0xFF2B2B2B), Color(0xFFD4BF8A), Gold),
    SpineColor(Color(0xFF3A2E4A), Color(0xFFE6DDC8), Gold),
    SpineColor(Color(0xFF8C2F2A), Color(0xFFF4EBDD), InkBand),
    SpineColor(Color(0xFFB5542F), Color(0xFFF4EBDD), InkBand),
)

val Wood = Color(0xFF6E4B2E)
val WoodLight = Color(0xFF93693F)
val Brass = Color(0xFFD4BF8A)
val BrassInk = Color(0xFF2A1E10)
val ShelfBack = Color(0xFF0A1F17)

/** Volumes of a set share a colour; other books get one from their id. */
fun colorIndex(book: Book): Int = Math.floorMod((book.setId ?: book.id).hashCode(), SpinePalette.size)

fun spineColor(book: Book): SpineColor = SpinePalette[colorIndex(book)]

/** Thicker books get wider spines. */
fun spineWidth(book: Book): Dp = (18 + (book.totalPages ?: 300) / 22).coerceIn(18, 46).dp

private fun heightFraction(book: Book): Float =
    if (book.setId != null) 0.96f else 0.78f + Math.floorMod(book.id.hashCode() / 7, 22) / 100f

/** One book standing on a shelf. */
@Composable
fun Spine(
    book: Book,
    shelfHeight: Dp,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = spineColor(book)
    val w = spineWidth(book) * scale
    val h = shelfHeight * heightFraction(book) - 8.dp
    val shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
    val inSet = book.setId != null
    Box(
        modifier
            .offset(y = if (selected) (-16).dp else 0.dp)
            .width(w)
            .height(h)
            .clip(shape)
            .background(c.bg)
            .then(if (selected) Modifier.border(2.dp, Lime, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .drawBehind {
                val band = 2.dp.toPx()
                drawRect(c.band, topLeft = Offset(0f, 10.dp.toPx()), size = Size(size.width, band))
                drawRect(c.band, topLeft = Offset(0f, size.height - 16.dp.toPx()), size = Size(size.width, band))
                drawRect(Color.Black.copy(alpha = 0.22f), topLeft = Offset(size.width - 3.dp.toPx(), 0f), size = Size(3.dp.toPx(), size.height))
                drawRect(Color.White.copy(alpha = 0.07f), size = Size(2.dp.toPx(), size.height))
                if (inSet) drawRect(Lime, topLeft = Offset(0f, size.height - 4.dp.toPx()), size = Size(size.width, 4.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        val label = if (book.volume != null) "${book.title}" else book.title
        Text(
            label,
            color = c.fg,
            fontFamily = FontFamily.Serif,
            fontSize = (8.5f * scale.coerceAtMost(1.25f)).sp,
            letterSpacing = 0.02.em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .requiredWidth((h - 36.dp).coerceAtLeast(20.dp))
                .graphicsLayer { rotationZ = -90f },
        )
    }
}

/** A shelf: dark back panel holding the books, a wooden ledge, and a brass nameplate. */
@Composable
fun Bookcase(
    height: Dp,
    plaque: String?,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                .background(ShelfBack)
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), endY = 18.dp.toPx()))
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent), endX = 12.dp.toPx())
                    )
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f)),
                            startX = size.width - 12.dp.toPx(), endX = size.width,
                        )
                    )
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(Wood)
                .drawBehind { drawRect(WoodLight, size = Size(size.width, 3.dp.toPx())) },
            contentAlignment = Alignment.Center,
        ) {
            if (!plaque.isNullOrBlank()) {
                Text(
                    plaque.uppercase(),
                    color = BrassInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.12.em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Brass)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** Books on a shelf in the shelf's sort order, with each set kept together in volume order. */
fun shelfBooks(shelf: Shelf, data: AppData): List<Book> {
    val books = shelf.bookIds.mapNotNull { data.book(it) }
    val sorted = when (shelf.sort) {
        "title" -> books.sortedBy { (data.set(it.setId ?: "")?.title ?: it.title).lowercase() }
        "author" -> books.sortedWith(compareBy<Book> { it.author.lowercase() }.thenBy { it.title.lowercase() })
        "colour" -> books.sortedBy { colorIndex(it) }
        else -> books
    }
    val out = ArrayList<Book>()
    val seen = HashSet<String>()
    for (b in sorted) {
        val sid = b.setId
        if (sid == null) {
            out.add(b)
        } else if (seen.add(sid)) {
            out.addAll(sorted.filter { it.setId == sid }.sortedBy { it.volume ?: Int.MAX_VALUE })
        }
    }
    return out
}
