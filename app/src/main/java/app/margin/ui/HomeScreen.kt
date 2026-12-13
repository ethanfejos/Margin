package app.margin.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.AppData
import app.margin.data.Book
import app.margin.data.BookStatus
import app.margin.data.Repository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    openBook: (String) -> Unit,
    addBook: () -> Unit,
    revisit: () -> Unit,
    settings: () -> Unit,
) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val now = rememberTicker(data.activeTimer != null)
    val due = data.dueThoughts(now).size
    val reading = data.books.filter { it.status == BookStatus.READING }
    val finished = data.books.filter { it.status == BookStatus.FINISHED }.sortedByDescending { it.finishedAt }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Margin", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = settings) { Icon(Icons.Filled.Settings, "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = addBook,
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add book") },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Remember what you read.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
            }

            data.activeTimer?.let { timer ->
                val book = data.book(timer.bookId)
                if (book != null) {
                    item {
                        Card(
                            onClick = { openBook(book.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Reading now", style = MaterialTheme.typography.labelMedium)
                                    Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        formatDuration(now - timer.startedAt),
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                }
                                FilledTonalButton(onClick = { Repository.stopTimer() }) {
                                    Icon(Icons.Filled.Stop, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stop")
                                }
                            }
                        }
                    }
                }
            }

            item { RevisitCard(due, data, revisit) }

            if (data.books.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No books yet", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Add what you're reading, start the timer, and keep one sentence whenever something strikes you.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (reading.isNotEmpty()) {
                item { SectionLabel("Reading") }
                items(reading, key = { it.id }) { BookRow(it, data, now) { openBook(it.id) } }
            }
            if (finished.isNotEmpty()) {
                item { SectionLabel("Finished") }
                items(finished, key = { it.id }) { BookRow(it, data, now) { openBook(it.id) } }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RevisitCard(due: Int, data: AppData, revisit: () -> Unit) {
    val total = data.thoughts.size
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (due > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            if (due > 0) {
                Text(
                    if (due == 1) "1 thought is coming back" else "$due thoughts are coming back",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Answer from memory before you look.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = revisit) { Text("Revisit now") }
            } else {
                Text("Nothing to revisit today", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (total == 0) "Kept thoughts come back after 1 day, 3 days, 1 week, 3 weeks and 2 months."
                    else "$total kept so far. They'll come back when it's time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp),
    )
}

@Composable
private fun BookRow(book: Book, data: AppData, now: Long, onClick: () -> Unit) {
    val active = data.activeTimer?.takeIf { it.bookId == book.id }
    val millis = data.readingMillis(book.id) + (active?.let { now - it.startedAt } ?: 0L)
    val thoughts = data.thoughtsFor(book.id).size
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(book, 56.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (book.author.isNotBlank()) {
                Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            val total = book.totalPages
            if (book.status == BookStatus.READING && total != null && total > 0) {
                LinearProgressIndicator(
                    progress = { (book.currentPage.toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                "${formatReading(millis)} · $thoughts ${if (thoughts == 1) "thought" else "thoughts"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
