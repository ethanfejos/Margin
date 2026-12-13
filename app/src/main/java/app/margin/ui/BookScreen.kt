package app.margin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.Book
import app.margin.data.BookStatus
import app.margin.data.Exporter
import app.margin.data.Repository
import app.margin.data.Srs
import app.margin.data.Thought
import app.margin.share.ShareCard
import app.margin.ui.theme.ThoughtStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookScreen(bookId: String, back: () -> Unit, keep: () -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val book = data.book(bookId)
    LaunchedEffect(book == null) { if (book == null) back() }
    if (book == null) return

    val context = LocalContext.current
    val timer = data.activeTimer?.takeIf { it.bookId == bookId }
    val now = rememberTicker(timer != null)
    val readMillis = data.readingMillis(bookId) + (timer?.let { now - it.startedAt } ?: 0L)
    val thoughts = data.thoughtsFor(bookId)
    val byChapter = thoughts.groupBy { it.chapter.ifBlank { "No chapter" } }.toSortedMap(Exporter.chapterOrder)

    var menu by remember { mutableStateOf(false) }
    var editProgress by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var openThought by remember { mutableStateOf<Thought?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (book.status == BookStatus.READING) {
                            DropdownMenuItem(text = { Text("Mark as finished") }, onClick = {
                                menu = false
                                if (timer != null) Repository.stopTimer()
                                Repository.setFinished(bookId, true)
                            })
                        } else {
                            DropdownMenuItem(text = { Text("Share finished card") }, onClick = {
                                menu = false
                                ShareCard.shareFinishedBook(context, book, thoughts.size, readMillis)
                            })
                            DropdownMenuItem(text = { Text("Move back to reading") }, onClick = {
                                menu = false
                                Repository.setFinished(bookId, false)
                            })
                        }
                        DropdownMenuItem(text = { Text("Delete book") }, onClick = {
                            menu = false
                            confirmDelete = true
                        })
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.Top) {
                    Cover(book, 92.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(book.title, style = MaterialTheme.typography.headlineSmall)
                        if (book.author.isNotBlank()) {
                            Text(book.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (book.status == BookStatus.FINISHED) "Finished" else "Reading",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item { ProgressBlock(book, readMillis, thoughts.size) { editProgress = true } }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (timer != null) {
                        FilledTonalButton(onClick = { Repository.stopTimer() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Stop, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop  ${formatDuration(now - timer.startedAt)}")
                        }
                    } else {
                        OutlinedButton(onClick = { Repository.startTimer(bookId) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Start reading")
                        }
                    }
                    Button(onClick = keep, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Edit, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Keep a thought")
                    }
                }
            }

            if (thoughts.isEmpty()) {
                item {
                    Text(
                        "When something strikes you, keep it in one sentence. It'll come back tomorrow so you can see if it stuck.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }

            byChapter.forEach { (chapter, list) ->
                item(key = "ch-$chapter") {
                    Text(
                        chapter,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
                items(list.sortedBy { it.createdAt }, key = { it.id }) { t ->
                    ThoughtCard(t, now) { openThought = t }
                }
            }
        }
    }

    if (editProgress) {
        ProgressDialog(book, dismiss = { editProgress = false })
    }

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
                ShareCard.shareThought(context, t, book)
            },
            dismiss = { openThought = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgressBlock(book: Book, readMillis: Long, thoughtCount: Int, edit: () -> Unit) {
    Card(
        onClick = edit,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row {
                Stat(formatReading(readMillis), "reading time", Modifier.weight(1f))
                Stat("$thoughtCount", if (thoughtCount == 1) "thought kept" else "thoughts kept", Modifier.weight(1f))
                val total = book.totalPages
                Stat(
                    if (total != null && total > 0) "${book.currentPage}/$total" else "${book.currentPage}",
                    "pages",
                    Modifier.weight(1f),
                )
            }
            val total = book.totalPages
            if (total != null && total > 0) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { (book.currentPage.toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text("Tap to update your page", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThoughtCard(t: Thought, now: Long, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(t.text, style = ThoughtStyle)
            Spacer(Modifier.height(10.dp))
            Row {
                if (t.anchor.isNotBlank()) {
                    Text(
                        t.anchor,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    Srs.dueLabel(t, now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
        title = { Text(if (editing) "Edit thought" else thought.chapter.ifBlank { "Thought" }) },
        text = {
            if (editing) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(chapter, { chapter = it }, label = { Text("Chapter") }, singleLine = true)
                    OutlinedTextField(text, { text = it }, label = { Text("Thought") }, minLines = 3)
                    OutlinedTextField(anchor, { anchor = it }, label = { Text("Anchor") }, singleLine = true)
                }
            } else {
                Column {
                    Text(thought.text, style = ThoughtStyle)
                    Spacer(Modifier.height(12.dp))
                    if (thought.anchor.isNotBlank()) {
                        Text("Anchor: ${thought.anchor}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        "${Srs.stageLabel(thought)} · ${Srs.dueLabel(thought)} · reviewed ${thought.reviews}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            if (editing) {
                TextButton(onClick = {
                    Repository.editThought(thought.id, chapter, text, anchor)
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
