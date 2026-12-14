package app.margin.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.Repository
import app.margin.data.Tags
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import app.margin.ui.theme.ThoughtStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagScreen(tag: String, back: () -> Unit, openTag: (String) -> Unit, openBook: (String) -> Unit, openGraph: (String) -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val thoughts = data.thoughts.filter { Tags.has(it, tag) }
    val byBook = thoughts.groupBy { it.bookId }
    val parent = tag.substringBeforeLast('/', "").ifEmpty { null }
    val counts = Tags.counts(data.thoughts)
    val children = counts.keys.filter { it.startsWith("$tag/") && !it.removePrefix("$tag/").contains('/') }.sorted()
    val together = thoughts.flatMap { Tags.of(it) }
        .filter { it != tag && !it.startsWith("$tag/") && !tag.startsWith("$it/") }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key }

    GreenBackground(glowY = 0.05f) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back, size = 44.dp)
                    Spacer(Modifier.weight(1f))
                    GhostButton("See in graph", onClick = { openGraph(tag) }, icon = Icons.Filled.AccountTree, height = 38.dp)
                }
            }
            item {
                Column(Modifier.padding(top = 10.dp)) {
                    Eyebrow("Tag")
                    Text(
                        buildAnnotatedString {
                            if (parent != null) withStyle(SpanStyle(color = TextLo, fontWeight = FontWeight.Light)) { append("#$parent/") }
                            append(if (parent != null) tag.substringAfterLast('/') else "#$tag")
                        },
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 36.sp),
                        color = TextHi,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    val booksLabel = if (byBook.size == 1) "1 book." else "${byBook.size} books."
                    Text(
                        buildAnnotatedString {
                            append(if (thoughts.size == 1) "1 thought in " else "${thoughts.size} thoughts in ")
                            withStyle(SpanStyle(color = app.margin.ui.theme.Lime, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)) { append(booksLabel) }
                        },
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Light),
                        color = TextHi,
                    )
                    FlowRow(
                        Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (parent != null) Pill("Up: #$parent", androidx.compose.ui.graphics.Color(0x14FFFFFF), TextMid, onClick = { openTag(parent) })
                        children.forEach { c -> TagChip(c) { openTag(c) } }
                        together.forEach { o -> Pill("Often with #$o", androidx.compose.ui.graphics.Color(0x14FFFFFF), TextMid, onClick = { openTag(o) }) }
                    }
                }
            }
            byBook.forEach { (bookId, list) ->
                val book = data.book(bookId) ?: return@forEach
                item(key = "b-$bookId") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp).clickable { openBook(bookId) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Cover(book, 22.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(book.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextHi, modifier = Modifier.weight(1f), maxLines = 1)
                        if (book.author.isNotBlank()) Text(book.author, fontSize = 12.sp, color = TextLo, maxLines = 1)
                    }
                }
                items(list.sortedBy { it.createdAt }, key = { it.id }) { t ->
                    GlassCard(onClick = { openBook(bookId) }, modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                if (t.anchor.isNotBlank()) {
                                    AnchorTitle(t.anchor, size = 15.sp)
                                    Spacer(Modifier.height(6.dp))
                                }
                                ThoughtText(t.text, style = ThoughtStyle.copy(fontSize = 13.sp, lineHeight = 20.sp))
                            }
                            Spacer(Modifier.width(10.dp))
                            ChapterBadge(t.chapter, size = 18.sp)
                        }
                    }
                }
            }
        }
    }
}
