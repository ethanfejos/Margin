package app.margin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.Book
import app.margin.data.BookStatus
import app.margin.data.Exporter
import app.margin.data.Repository
import app.margin.data.Srs
import app.margin.data.Tags
import app.margin.data.Thought
import app.margin.share.ShareCard
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import app.margin.ui.theme.ThoughtStyle
import kotlinx.coroutines.launch

@Composable
fun BookScreen(
    bookId: String,
    back: () -> Unit,
    keep: () -> Unit,
    read: () -> Unit,
    revisit: () -> Unit,
    openShelf: (String) -> Unit,
    openSet: (String) -> Unit,
    openTag: (String) -> Unit,
    openBook: (String) -> Unit,
) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val book = data.book(bookId)
    LaunchedEffect(book == null) { if (book == null) back() }
    if (book == null) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val timer = data.activeTimer?.takeIf { it.bookId == bookId }
    val now = rememberTicker(timer != null)
    val readMillis = data.readingMillis(bookId) + (timer?.let { now - it.startedAt } ?: 0L)
    val thoughts = data.thoughtsFor(bookId)
    val byChapter = thoughts.groupBy { it.chapter.ifBlank { "No chapter" } }.toSortedMap(Exporter.chapterOrder)

    var menu by remember { mutableStateOf(false) }
    var editProgress by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var openThought by remember { mutableStateOf<Thought?>(null) }
    var shelving by remember { mutableStateOf(false) }
    var setting by remember { mutableStateOf(false) }

    GreenBackground(glowY = 0.1f) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back, size = 40.dp)
                    Spacer(Modifier.weight(1f))
                    Box {
                        RoundButton(Icons.Filled.MoreVert, "More", onClick = { menu = true }, size = 40.dp)
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (book.status != BookStatus.FINISHED) {
                                DropdownMenuItem(text = { Text("Mark as finished") }, onClick = {
                                    menu = false
                                    if (timer != null) Repository.stopTimer()
                                    Repository.setStatus(bookId, BookStatus.FINISHED)
                                })
                            }
                            if (book.status != BookStatus.READING) {
                                DropdownMenuItem(text = { Text("Move to reading") }, onClick = {
                                    menu = false
                                    Repository.setStatus(bookId, BookStatus.READING)
                                })
                            }
                            if (book.status != BookStatus.WANT) {
                                DropdownMenuItem(text = { Text("Move to want to read") }, onClick = {
                                    menu = false
                                    if (timer != null) Repository.stopTimer()
                                    Repository.setStatus(bookId, BookStatus.WANT)
                                })
                            }
                            if (book.status == BookStatus.FINISHED) {
                                DropdownMenuItem(text = { Text("Share finished card") }, onClick = {
                                    menu = false
                                    scope.launch { ShareCard.shareFinishedBook(context, book, thoughts.size, readMillis) }
                                })
                            }
                            DropdownMenuItem(text = { Text("Shelves…") }, onClick = {
                                menu = false
                                shelving = true
                            })
                            DropdownMenuItem(text = { Text(if (book.setId == null) "Add to a multi-volume set…" else "Change its set…") }, onClick = {
                                menu = false
                                setting = true
                            })
                            DropdownMenuItem(text = { Text("Delete book") }, onClick = {
                                menu = false
                                confirmDelete = true
                            })
                        }
                    }
                }
            }

            item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Cover(book, 118.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(book.title, style = MaterialTheme.typography.headlineSmall, color = TextHi, textAlign = TextAlign.Center)
                    if (book.author.isNotBlank()) {
                        Text(book.author, style = MaterialTheme.typography.bodyMedium, color = TextMid, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(8.dp))
                    Eyebrow(
                        when (book.status) {
                            BookStatus.READING -> "Reading"
                            BookStatus.FINISHED -> "Finished"
                            BookStatus.WANT -> "Want to read"
                        }
                    )
                }
            }

            item {
                ShelfRow(
                    shelves = data.shelvesFor(bookId).map { it.id to it.name },
                    setLabel = book.setId?.let { sid -> data.set(sid)?.let { "Vol ${book.volume ?: "?"} of ${it.title}" } },
                    openShelf = openShelf,
                    openSet = { book.setId?.let(openSet) },
                    addShelf = { shelving = true },
                )
            }

            item { StatsCard(book, readMillis, thoughts.size) { editProgress = true } }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LimeButton(
                        if (timer != null) "Reading ${formatDuration(now - timer.startedAt)}" else "Read",
                        onClick = read,
                        icon = Icons.Filled.PlayArrow,
                        modifier = Modifier.weight(1f),
                    )
                    GhostButton("Keep a thought", onClick = keep, icon = Icons.Filled.Add, modifier = Modifier.weight(1f))
                }
            }

            if (thoughts.isEmpty()) {
                item {
                    Text(
                        "When something strikes you, keep it in one sentence and give it a name. It comes back tomorrow so you can see if it stuck.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMid,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }

            byChapter.forEach { (chapter, list) ->
                item(key = "ch-$chapter") {
                    Eyebrow(chapter, modifier = Modifier.padding(top = 16.dp))
                }
                items(list.sortedBy { it.createdAt }, key = { it.id }) { t ->
                    ThoughtCard(
                        t, data.isDue(t, now), now,
                        more = { openThought = t },
                        revisit = revisit,
                        openTag = openTag,
                        links = Tags.linked(t, data.thoughts),
                        openLinked = { other -> if (other.bookId != bookId) openBook(other.bookId) else openThought = other },
                    )
                }
            }
        }
    }

    if (editProgress) ProgressDialog(book, dismiss = { editProgress = false })
    if (shelving) ShelvesForBookDialog(data, bookId) { shelving = false }
    if (setting) SetForBookDialog(data, book) { setting = false }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this book?") },
            text = { Text("Its ${thoughts.size} kept thoughts and reading time will be deleted too.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Repository.deleteBook(bookId)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    openThought?.let { t ->
        ThoughtDialog(
            thought = t,
            share = {
                openThought = null
                scope.launch { ShareCard.shareThought(context, t, book) }
            },
            dismiss = { openThought = null },
        )
    }
}

@Composable
private fun StatsCard(book: Book, readMillis: Long, thoughtCount: Int, edit: () -> Unit) {
    GlassCard(onClick = edit, modifier = Modifier.fillMaxWidth()) {
        Row {
            Stat(formatReading(readMillis), "reading", Modifier.weight(1f))
            Stat("$thoughtCount", if (thoughtCount == 1) "thought" else "thoughts", Modifier.weight(1f))
            val total = book.totalPages
            Stat(
                if (total != null && total > 0) "${book.currentPage}/$total" else "${book.currentPage}",
                "pages",
                Modifier.weight(1f),
            )
        }
        val total = book.totalPages
        if (total != null && total > 0) {
            Spacer(Modifier.height(14.dp))
            ThinProgress((book.currentPage.toFloat() / total).coerceIn(0f, 1f))
        }
        Spacer(Modifier.height(10.dp))
        Text("Tap to update your page", fontSize = 11.sp, color = TextLo)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = TextHi)
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextMid)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ThoughtCard(
    t: Thought,
    due: Boolean,
    now: Long,
    more: () -> Unit,
    revisit: () -> Unit,
    openTag: (String) -> Unit,
    links: List<Thought>,
    openLinked: (Thought) -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth(), onClick = more) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (t.anchor.isNotBlank()) {
                    AnchorTitle(t.anchor)
                    Spacer(Modifier.height(8.dp))
                }
                ThoughtText(t.text, style = ThoughtStyle.copy(fontSize = 14.sp, lineHeight = 21.sp))
                val tags = Tags.of(t)
                if (tags.isNotEmpty() || links.isNotEmpty()) {
                    androidx.compose.foundation.layout.FlowRow(
                        Modifier.padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tags.forEach { tag -> TagChip(tag) { openTag(tag) } }
                        links.forEach { other ->
                            Pill("↗ " + other.anchor.ifBlank { other.text.take(24) }, androidx.compose.ui.graphics.Color(0x1CFFFFFF), TextHi, onClick = { openLinked(other) })
                        }
                    }
                }
            }
            IconButton(onClick = more, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.MoreHoriz, "More", tint = TextMid)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (due) {
                DotLabel("Wants to come back", modifier = Modifier.weight(1f))
                GhostButton("Revisit", onClick = revisit, height = 32.dp)
            } else {
                Eyebrow(Srs.dueLabel(t, now))
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ShelfRow(
    shelves: List<Pair<String, String>>,
    setLabel: String?,
    openShelf: (String) -> Unit,
    openSet: () -> Unit,
    addShelf: () -> Unit,
) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (setLabel != null) {
            Pill(setLabel, app.margin.ui.theme.Lime.copy(alpha = 0.14f), app.margin.ui.theme.Lime, onClick = openSet)
        }
        shelves.forEach { (id, name) -> Pill(name, Wood, androidx.compose.ui.graphics.Color(0xFFF4EBDD), onClick = { openShelf(id) }) }
        Pill("+ Add to shelf", androidx.compose.ui.graphics.Color(0x14FFFFFF), TextMid, onClick = addShelf)
    }
}

@Composable
private fun ProgressDialog(book: Book, dismiss: () -> Unit) {
    var page by remember { mutableStateOf(book.currentPage.toString()) }
    var total by remember { mutableStateOf(book.totalPages?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Where are you up to?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    page, { page = it.filter(Char::isDigit) },
                    label = { Text("Current page") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    total, { total = it.filter(Char::isDigit) },
                    label = { Text("Total pages") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Repository.setProgress(book.id, page.toIntOrNull() ?: 0, total.toIntOrNull())
                dismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ThoughtDialog(thought: Thought, share: () -> Unit, dismiss: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(thought.text) }
    var anchor by remember { mutableStateOf(thought.anchor) }
    var chapter by remember { mutableStateOf(thought.chapter) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this thought?") },
            confirmButton = {
                TextButton(onClick = {
                    Repository.deleteThought(thought.id)
                    dismiss()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = {
            Text(if (editing) "Edit thought" else thought.anchor.ifBlank { thought.chapter.ifBlank { "Thought" } })
        },
        text = {
            if (editing) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(anchor, { anchor = it }, label = { Text("Name (anchor)") }, singleLine = true)
                    OutlinedTextField(text, { text = it }, label = { Text("Thought") }, minLines = 3)
                    OutlinedTextField(chapter, { chapter = it }, label = { Text("Chapter") }, singleLine = true)
                }
            } else {
                Column {
                    ThoughtText(thought.text, style = ThoughtStyle.copy(color = TextHi))
                    Spacer(Modifier.height(12.dp))
                    if (thought.chapter.isNotBlank()) Eyebrow(thought.chapter)
                    Text(
                        "${Srs.stageLabel(thought)} · ${Srs.dueLabel(thought)} · reviewed ${thought.reviews}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMid,
                    )
                }
            }
        },
        confirmButton = {
            if (editing) {
                TextButton(onClick = {
                    Repository.editThought(thought.id, normaliseChapter(chapter), text, anchor)
                    dismiss()
                }, enabled = text.isNotBlank()) { Text("Save") }
            } else {
                TextButton(onClick = share) { Text("Share") }
            }
        },
        dismissButton = {
            if (!editing) {
                Row {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
                    TextButton(onClick = { editing = true }) { Text("Edit") }
                }
            } else {
                TextButton(onClick = { editing = false }) { Text("Cancel") }
            }
        },
    )
}
