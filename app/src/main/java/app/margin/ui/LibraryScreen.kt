package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.margin.data.AppData
import app.margin.data.Book
import app.margin.data.BookStatus
import app.margin.data.Repository
import app.margin.data.Tags
import app.margin.ui.theme.Dot
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid

@Composable
fun LibraryTab(
    data: AppData,
    openBook: (String) -> Unit,
    openSession: (String) -> Unit,
    openShelf: (String) -> Unit,
    openTag: (String) -> Unit,
    openGraph: () -> Unit,
) {
    var seg by rememberSaveable { mutableStateOf(0) }
    val segControl: @Composable () -> Unit = {
        Segmented(listOf("Books", "Shelves", "Tags"), seg, { seg = it }, Modifier.fillMaxWidth().padding(top = 18.dp))
    }
    when (seg) {
        0 -> BooksView(data, segControl, openBook, openSession)
        1 -> ShelvesView(data, segControl, openShelf)
        else -> TagsView(data, segControl, openTag, openGraph)
    }
}

// ---------------- Books ----------------

@Composable
private fun BooksView(
    data: AppData,
    segControl: @Composable () -> Unit,
    openBook: (String) -> Unit,
    openSession: (String) -> Unit,
) {
    val shelf = data.books.filter { it.status != BookStatus.WANT }
        .sortedWith(compareBy<Book> { it.status != BookStatus.READING }.thenByDescending { it.finishedAt ?: it.addedAt })
    val queue = data.upNextBooks() + data.books.filter { it.status == BookStatus.WANT && it.id !in data.upNext }
    val t = data.thoughts.size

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
                Headline(
                    bold = if (t == 1) "1 thought" else "$t thoughts",
                    light = if (shelf.size == 1) "in 1 book." else "in ${shelf.size} books.",
                    accent = if (shelf.size == 1) "1 book" else "${shelf.size} books",
                )
                segControl()
            }
        }
        if (queue.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Eyebrow("Up next", modifier = Modifier.padding(top = 6.dp))
                    Text("Hold and drag to reorder.", fontSize = 12.sp, color = TextLo, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                    UpNextList(queue, openBook) { id ->
                        Repository.setStatus(id, BookStatus.READING)
                        openSession(id)
                    }
                }
            }
        }
        if (data.books.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Your books will line up here. Tap + to add one.", color = TextMid, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (shelf.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Eyebrow("Reading and read", modifier = Modifier.padding(top = 6.dp)) }
        }
        items(shelf, key = { it.id }) { book ->
            BookTile(book, data.thoughtsFor(book.id).size) { openBook(book.id) }
        }
    }
}

/** The want-to-read queue. Long-press a row and drag it to change the order. */
@Composable
private fun UpNextList(books: List<Book>, open: (String) -> Unit, start: (String) -> Unit) {
    val ids = books.map { it.id }
    var order by remember(ids) { mutableStateOf(ids) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowHeight = 76.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val byId = books.associateBy { it.id }

    Column(Modifier.fillMaxWidth()) {
        order.forEachIndexed { index, id ->
            val book = byId[id] ?: return@forEachIndexed
            key(id) {
                val isDragged = dragging == id
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) dragOffset else 0f
                            shadowElevation = if (isDragged) 12f else 0f
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDragged) Color(0xFF173B2C) else Color.Transparent)
                        .pointerInput(id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragging = id
                                    dragOffset = 0f
                                },
                                onDragEnd = {
                                    dragging = null
                                    dragOffset = 0f
                                    Repository.reorderUpNext(order)
                                },
                                onDragCancel = {
                                    dragging = null
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    val i = order.indexOf(id)
                                    if (dragOffset > rowPx / 2 && i < order.size - 1) {
                                        order = order.toMutableList().apply { add(i + 1, removeAt(i)) }
                                        dragOffset -= rowPx
                                    } else if (dragOffset < -rowPx / 2 && i > 0) {
                                        order = order.toMutableList().apply { add(i - 1, removeAt(i)) }
                                        dragOffset += rowPx
                                    }
                                },
                            )
                        }
                        .clickable { open(id) }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.DragIndicator, "Hold to drag", tint = TextLo, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${index + 1}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (index == 0) Lime else TextMid, modifier = Modifier.width(22.dp))
                    Cover(book, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(book.title, style = MaterialTheme.typography.titleSmall, color = TextHi, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (book.author.isNotBlank()) Text(book.author, fontSize = 12.sp, color = TextMid, maxLines = 1)
                    }
                    if (index == 0) {
                        LimeButton("Start", onClick = { start(id) }, height = 36.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun BookTile(book: Book, thoughts: Int?, onClick: () -> Unit) {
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
            if (book.volume != null) {
                Text(
                    "Vol ${book.volume}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnLime,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Lime)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(book.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = TextHi, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (thoughts != null) {
            Text(if (thoughts == 1) "1 thought" else "$thoughts thoughts", fontSize = 11.sp, color = TextLo)
        }
    }
}

// ---------------- Shelves ----------------

@Composable
private fun ShelvesView(data: AppData, segControl: @Composable () -> Unit, openShelf: (String) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val booksOnShelves = data.shelves.flatMap { it.bookIds }.distinct().count { data.book(it) != null }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Library", modifier = Modifier.weight(1f))
                    GhostButton("New shelf", onClick = { creating = true }, icon = Icons.Filled.Add, height = 36.dp)
                }
                Spacer(Modifier.height(10.dp))
                val n = data.shelves.size
                Headline(
                    bold = if (n == 1) "1 shelf" else "$n shelves",
                    light = if (booksOnShelves == 1) "for 1 book." else "for $booksOnShelves books.",
                    accent = if (booksOnShelves == 1) "1 book." else "$booksOnShelves books.",
                )
                segControl()
            }
        }
        if (data.shelves.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("No shelves yet.", style = MaterialTheme.typography.titleMedium, color = TextHi)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Make a shelf like Systematic Theology or Covenant, then put books on it. A book can sit on more than one shelf.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMid,
                    )
                    Spacer(Modifier.height(12.dp))
                    LimeButton("Make a shelf", onClick = { creating = true }, height = 44.dp)
                }
            }
        }
        items(data.shelves.sortedBy { it.createdAt }, key = { it.id }) { shelf ->
            val books = shelfBooks(shelf, data)
            val thoughts = data.thoughts.count { it.bookId in shelf.bookIds }
            val sets = books.mapNotNull { it.setId }.distinct().size
            Column(Modifier.clickable { openShelf(shelf.id) }) {
                Bookcase(height = 112.dp, plaque = shelf.name) {
                    books.forEach { Spine(it, 112.dp) }
                    if (books.isEmpty()) {
                        Text("Empty shelf", fontSize = 12.sp, color = TextLo, modifier = Modifier.padding(bottom = 40.dp, start = 8.dp))
                    }
                }
                Text(
                    listOfNotNull(
                        if (books.size == 1) "1 book" else "${books.size} books",
                        if (thoughts == 1) "1 thought" else "$thoughts thoughts",
                        if (sets > 0) (if (sets == 1) "1 set" else "$sets sets") else null,
                    ).joinToString(" · "),
                    fontSize = 12.sp,
                    color = TextMid,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "New shelf",
            label = "Shelf name",
            initial = "",
            confirm = "Make shelf",
            dismiss = { creating = false },
            save = { name ->
                creating = false
                openShelf(Repository.createShelf(name))
            },
        )
    }
}

@Composable
fun NameDialog(title: String, label: String, initial: String, confirm: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { save(name) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

// ---------------- Tags ----------------

@Composable
private fun TagsView(data: AppData, segControl: @Composable () -> Unit, openTag: (String) -> Unit, openGraph: () -> Unit) {
    val counts = remember(data.thoughts) { Tags.counts(data.thoughts) }
    var filter by remember { mutableStateOf("") }
    var collapsed by rememberSaveable { mutableStateOf(setOf<String>()) }
    val tagged = data.thoughts.count { Tags.of(it).isNotEmpty() }
    val ordered = counts.keys.sortedBy { it.replace('/', '\u0001') }
    val hasChildren = ordered.filter { p -> ordered.any { it.startsWith("$p/") } }.toSet()
    val visible = if (filter.isNotBlank()) {
        ordered.filter { it.contains(filter.trim().trimStart('#').lowercase()) }
    } else {
        ordered.filter { path ->
            val parts = path.split('/')
            (1 until parts.size).none { collapsed.contains(parts.subList(0, it).joinToString("/")) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 130.dp),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Library", modifier = Modifier.weight(1f))
                    GhostButton("Graph", onClick = openGraph, icon = Icons.Filled.AccountTree, height = 36.dp)
                }
                Spacer(Modifier.height(10.dp))
                val n = counts.keys.count { !it.contains('/') }
                Headline(
                    bold = if (n == 1) "1 tag" else "$n tags",
                    light = if (tagged == 1) "across 1 thought." else "across $tagged thoughts.",
                    accent = if (tagged == 1) "1 thought." else "$tagged thoughts.",
                )
                segControl()
                Spacer(Modifier.height(14.dp))
                GlassCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, null, tint = TextLo, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        PlainField(
                            value = filter,
                            onValueChange = { filter = it },
                            placeholder = "Filter tags",
                            singleLine = true,
                            style = MaterialTheme.typography.bodyLarge.copy(color = TextHi),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (counts.isEmpty()) {
            item {
                Text(
                    "Type # in a thought to tag it, like #covenant. Use / for nested tags: #covenant/grace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMid,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        items(visible, key = { it }) { path ->
            val depth = if (filter.isNotBlank()) 0 else path.count { it == '/' }
            val name = if (filter.isNotBlank()) path else path.substringAfterLast('/')
            val parent = path in hasChildren && filter.isBlank()
            val isCollapsed = path in collapsed
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable { openTag(path) }
                    .padding(start = (depth * 22).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .then(
                            if (parent) Modifier.clickable {
                                collapsed = if (isCollapsed) collapsed - path else collapsed + path
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (parent) {
                        Icon(
                            if (isCollapsed) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown,
                            if (isCollapsed) "Expand" else "Collapse",
                            tint = TextLo,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text("#", color = Lime, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(name, color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${counts[path] ?: 0}", color = TextMid, fontSize = 13.sp)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x12FFFFFF)))
        }
    }
}
