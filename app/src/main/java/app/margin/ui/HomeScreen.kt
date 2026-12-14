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
import app.margin.data.Stats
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
    openShelf: (String) -> Unit,
    openTag: (String) -> Unit,
    openGraph: () -> Unit,
    openLog: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val data by Repository.data.collectAsStateWithLifecycle()
    val now = rememberTicker(data.activeTimer != null)

    GreenBackground {
        when (tab) {
            Tab.HOME -> HomeTab(data, now, openBook, openSession, revisit)
            Tab.LIBRARY -> LibraryTab(data, openBook, openSession, openShelf, openTag, openGraph)
            Tab.YOU -> YouTab(data, now, openBook, settings, openLog)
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
        val next = data.upNextBooks().firstOrNull()
        if (next != null) {
            item { Eyebrow("Up next", modifier = Modifier.padding(top = 18.dp)) }
            item {
                GlassCard(onClick = { openBook(next.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Cover(next, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(next.title, style = MaterialTheme.typography.titleMedium, color = TextHi, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (next.author.isNotBlank()) Text(next.author, style = MaterialTheme.typography.bodySmall, color = TextMid, maxLines = 1)
                            val more = data.upNextBooks().size - 1
                            if (more > 0) Text("then $more more in your queue", fontSize = 12.sp, color = TextLo, modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        LimeButton("Start", onClick = {
                            Repository.setStatus(next.id, BookStatus.READING)
                            openSession(next.id)
                        }, height = 40.dp)
                    }
                }
            }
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
private fun YouTab(data: AppData, now: Long, openBook: (String) -> Unit, settings: () -> Unit, openLog: () -> Unit) {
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

        StreakCard(data, now, openLog)

        GlassCard(Modifier.fillMaxWidth()) {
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
private fun StreakCard(data: AppData, now: Long, openLog: () -> Unit) {
    val byDay = Stats.byDay(data.sessions, data.activeTimer, now)
    val today = LocalDate.now()
    val streak = Stats.streak(byDay, today)
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val values = days.map { byDay[it] ?: 0L }
    val maxV = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val week = values.sum()
    GlassCard(onClick = openLog, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reading log", style = MaterialTheme.typography.labelMedium, color = TextMid, modifier = Modifier.weight(1f))
            Text("See all", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Lime)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when (streak) {
                0 -> "No streak yet"
                1 -> "1-day streak"
                else -> "$streak-day streak"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = TextHi,
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, d ->
                val v = values[i]
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (v == 0L) 4.dp else (6 + (v * 48 / maxV)).toInt().dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    i == 6 && v > 0L -> Lime
                                    v > 0L -> Dot.copy(alpha = 0.55f)
                                    else -> Color(0x1FFFFFFF)
                                }
                            ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()), fontSize = 11.sp, color = TextMid)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "${Stats.formatMins(week)} in the last 7 days · ${Stats.formatMins(week / 7)} a day on average",
            style = MaterialTheme.typography.bodySmall,
            color = TextMid,
        )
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
