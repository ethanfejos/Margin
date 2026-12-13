package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.AppData
import app.margin.data.Book
import app.margin.data.BookStatus
import app.margin.data.Repository
import app.margin.ui.theme.Dot
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import coil.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun MainScreen(
    openBook: (String) -> Unit,
    openSession: (String) -> Unit,
    addBook: () -> Unit,
    revisit: () -> Unit,
    settings: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val data by Repository.data.collectAsStateWithLifecycle()
    val now = rememberTicker(data.activeTimer != null)

    GreenBackground {
        when (tab) {
            Tab.HOME -> HomeTab(data, now, openBook, openSession, revisit)
            Tab.LIBRARY -> LibraryTab(data, openBook)
            Tab.YOU -> YouTab(data, now, openBook, settings)
        }
        FloatingNav(
            selected = tab,
            onSelect = { tab = it },
            onAdd = addBook,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

// ---------------- Home ----------------

@Composable
private fun HomeTab(
    data: AppData,
    now: Long,
    openBook: (String) -> Unit,
    openSession: (String) -> Unit,
    revisit: () -> Unit,
) {
    val due = data.dueThoughts(now).size
    val reading = data.books.filter { it.status == BookStatus.READING }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Eyebrow("Margin") }
        item {
            if (due > 0) {
                Headline(
                    bold = if (due == 1) "1 thought" else "$due thoughts",
                    light = if (due == 1) "wants to come back." else "want to come back.",
                    accent = "come back",
                )
            } else {
                Headline(bold = "Nothing due.", light = "Keep reading.", accent = "reading")
            }
        }
        if (due > 0) {
            item {
                LimeButton("Revisit now", onClick = revisit, modifier = Modifier.padding(top = 4.dp))
            }
        }

        data.activeTimer?.let { timer ->
            val book = data.book(timer.bookId)
            if (book != null) {
                item {
                    GlassCard(onClick = { openSession(book.id) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Cover(book, 40.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                DotLabel("Reading now")
                                Spacer(Modifier.height(4.dp))
                                Text(book.title, style = MaterialTheme.typography.titleMedium, color = TextHi, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                formatDuration(now - timer.startedAt),
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextHi,
                            )
                        }
                    }
                }
            }
        }

        item { Eyebrow("Reading", modifier = Modifier.padding(top = 18.dp)) }
        if (reading.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Nothing on the go.", style = MaterialTheme.typography.titleMedium, color = TextHi)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap + to add a book, then start a session and keep a thought whenever something strikes you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMid,
                    )
                }
            }
        }
        items(reading, key = { it.id }) { book ->
            ReadingCard(book, data, now, open = { openBook(book.id) }, read = { openSession(book.id) })
        }
    }
}

@Composable
private fun ReadingCard(book: Book, data: AppData, now: Long, open: () -> Unit, read: () -> Unit) {
    val active = data.activeTimer?.takeIf { it.bookId == book.id }
    val millis = data.readingMillis(book.id) + (active?.let { now - it.startedAt } ?: 0L)
    val thoughts = data.thoughtsFor(book.id).size
    GlassCard(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(book, 54.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium, color = TextHi, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (book.author.isNotBlank()) {
                    Text(book.author, style = MaterialTheme.typography.bodySmall, color = TextMid, maxLines = 1)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "${formatReading(millis)} · $thoughts ${if (thoughts == 1) "thought" else "thoughts"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextLo,
                )
                val total = book.totalPages
                if (total != null && total > 0) {
                    Spacer(Modifier.height(8.dp))
                    ThinProgress((book.currentPage.toFloat() / total).coerceIn(0f, 1f))
                }
            }
            Spacer(Modifier.width(12.dp))
            RoundButton(Icons.Filled.PlayArrow, "Read", onClick = read, filled = true, size = 42.dp)
        }
    }
}

@Composable
fun ThinProgress(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(Color(0x22FFFFFF)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(3.dp)
                .clip(CircleShape)
                .background(Lime),
        )
    }
}

// ---------------- Library ----------------

@Composable
private fun LibraryTab(data: AppData, openBook: (String) -> Unit) {
    val shelf = data.books.filter { it.status != BookStatus.WANT }
        .sortedWith(compareBy<Book> { it.status != BookStatus.READING }.thenByDescending { it.finishedAt ?: it.addedAt })
    val want = data.books.filter { it.status == BookStatus.WANT }
    val bookCount = shelf.size

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 130.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Eyebrow("Library")
                Spacer(Modifier.height(10.dp))
                val t = data.thoughts.size
                Headline(
                    bold = if (t == 1) "1 thought" else "$t thoughts",
                    light = if (bookCount == 1) "in 1 book." else "in $bookCount books.",
                    accent = if (bookCount == 1) "1 book" else "$bookCount books",
                )
            }
        }
        if (data.books.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Your books will line up here. Tap + to add one.", color = TextMid, style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(shelf, key = { it.id }) { book ->
            BookTile(book, data.thoughtsFor(book.id).size) { openBook(book.id) }
        }
        if (want.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Eyebrow("Want to read", modifier = Modifier.padding(top = 10.dp))
            }
            items(want, key = { it.id }) { book ->
                BookTile(book, null) { openBook(book.id) }
            }
        }
    }
}

@Composable
private fun BookTile(book: Book, thoughts: Int?, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            CoverFill(book, Modifier.fillMaxSize())
            if (book.status == BookStatus.FINISHED) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Dot),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, null, tint = OnLime, modifier = Modifier.size(12.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            book.title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = TextHi,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (thoughts != null) {
            Text(if (thoughts == 1) "1 thought" else "$thoughts thoughts", fontSize = 11.sp, color = TextLo)
        } else if (book.author.isNotBlank()) {
            Text(book.author, fontSize = 11.sp, color = TextLo, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Cover that fills whatever box it is given. */
@Composable
fun CoverFill(book: Book, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1E3F2F)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            book.title,
            modifier = Modifier.padding(8.dp),
            fontSize = 12.sp,
            color = TextMid,
            textAlign = TextAlign.Center,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
        )
        if (book.coverUrl != null) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

// ---------------- You ----------------

@Composable
private fun YouTab(data: AppData, now: Long, openBook: (String) -> Unit, settings: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val year = LocalDate.now().year
    val finished = data.books.filter { it.status == BookStatus.FINISHED }
    val thisYear = finished.filter { b ->
        b.finishedAt?.let { Instant.ofEpochMilli(it).atZone(zone).year == year } ?: false
    }.sortedByDescending { it.finishedAt }
    val running = data.activeTimer?.let { now - it.startedAt } ?: 0L
    val totalMins = (data.totalReadingMillis() + running) / 60_000

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Eyebrow("You")
        Column {
            StatLine("${finished.size} ${if (finished.size == 1) "book" else "books"}", " read.")
            StatLine("${data.thoughts.size} ${if (data.thoughts.size == 1) "thought" else "thoughts"}", " kept.")
            StatLine(if (totalMins >= 60) "${totalMins / 60} h ${totalMins % 60} m" else "$totalMins m", " of reading.")
        }

        GlassCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Text("Your $year in books", style = MaterialTheme.typography.labelMedium, color = TextMid)
            Spacer(Modifier.height(6.dp))
            Text(
                if (thisYear.size == 1) "1 book" else "${thisYear.size} books",
                style = MaterialTheme.typography.headlineSmall,
                color = TextHi,
            )
            if (thisYear.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(thisYear, key = { it.id }) { b ->
                        Cover(b, 52.dp, Modifier.clickable { openBook(b.id) })
                    }
                }
            } else {
                Text("Finish a book to start the shelf.", style = MaterialTheme.typography.bodySmall, color = TextLo)
            }
        }

        val settled = data.thoughts.count { it.dueAt == null }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Stuck for good", style = MaterialTheme.typography.labelMedium, color = TextMid)
            Spacer(Modifier.height(6.dp))
            Text(
                if (settled == 1) "1 thought" else "$settled thoughts",
                style = MaterialTheme.typography.headlineSmall,
                color = TextHi,
            )
            Text(
                "Recalled at every step, out to two months.",
                style = MaterialTheme.typography.bodySmall,
                color = TextLo,
            )
        }

        GlassCard(onClick = settings, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Settings", style = MaterialTheme.typography.titleMedium, color = TextHi)
                    Text("Reminders, AI help, export and backup", style = MaterialTheme.typography.bodySmall, color = TextMid)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextMid)
            }
        }
    }
}

@Composable
private fun StatLine(bold: String, light: String) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
            withStyle(SpanStyle(fontWeight = FontWeight.Light)) { append(light) }
        },
        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
        color = TextHi,
    )
}
