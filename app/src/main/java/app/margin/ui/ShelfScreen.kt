package app.margin.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.AppData
import app.margin.data.Book
import app.margin.data.Repository
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid

@Composable
fun ShelfScreen(shelfId: String, back: () -> Unit, openBook: (String) -> Unit, openSet: (String) -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val shelf = data.shelf(shelfId)
    LaunchedEffect(shelf == null) { if (shelf == null) back() }
    if (shelf == null) return

    val books = shelfBooks(shelf, data)
    var selected by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val sel = books.firstOrNull { it.id == selected }
    val thoughts = data.thoughts.count { it.bookId in shelf.bookIds }
    val millis = shelf.bookIds.sumOf { data.readingMillis(it) }

    GreenBackground(glowY = 0.05f) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back, size = 44.dp)
                Spacer(Modifier.weight(1f))
                Box {
                    RoundButton(Icons.Filled.MoreVert, "Shelf options", onClick = { menu = true }, size = 44.dp)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Rename shelf") }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text("Delete shelf") }, onClick = { menu = false; confirmDelete = true })
                    }
                }
            }

            Eyebrow("Shelf", modifier = Modifier.padding(top = 22.dp))
            Text(
                shelf.name,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 38.sp),
                color = TextHi,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                listOf(
                    if (books.size == 1) "1 book" else "${books.size} books",
                    if (thoughts == 1) "1 thought" else "$thoughts thoughts",
                    "${formatReading(millis)} of reading",
                ).joinToString(" · "),
                fontSize = 14.sp,
                color = TextMid,
                modifier = Modifier.padding(top = 6.dp),
            )

            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LimeButton("Add books", onClick = { picking = true }, icon = Icons.Filled.Add, modifier = Modifier.weight(1f), height = 46.dp)
                Box(Modifier.weight(1f)) {
                    GhostButton("Sort: ${sortLabel(shelf.sort)}", onClick = { sortMenu = true }, modifier = Modifier.fillMaxWidth(), height = 46.dp)
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf("added", "title", "author", "colour").forEach { key ->
                            DropdownMenuItem(text = { Text(sortLabel(key)) }, onClick = {
                                sortMenu = false
                                Repository.setShelfSort(shelf.id, key)
                            })
                        }
                    }
                }
            }

            Spacer(Modifier.height(30.dp))
            if (books.isEmpty()) {
                Bookcase(height = 150.dp, plaque = shelf.name) {
                    Text("Tap Add books to fill this shelf.", fontSize = 13.sp, color = TextLo, modifier = Modifier.padding(bottom = 60.dp, start = 8.dp))
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val tiers = splitIntoTiers(books, maxWidth - 24.dp, 1.3f)
                    Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
                        tiers.forEachIndexed { i, tier ->
                            Bookcase(height = 190.dp, plaque = if (i == tiers.lastIndex) shelf.name else null) {
                                tier.forEach { b ->
                                    Spine(
                                        b, 190.dp, scale = 1.3f,
                                        selected = b.id == selected,
                                        onClick = { selected = if (selected == b.id) null else b.id },
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    "Tap a spine to pull it out",
                    fontSize = 12.sp,
                    color = TextMid,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }

            if (sel != null) {
                Spacer(Modifier.height(14.dp))
                PulledBookCard(sel, data, open = { openBook(sel.id) }, openSet = openSet, remove = {
                    Repository.removeFromShelf(shelf.id, sel.id)
                    selected = null
                })
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (renaming) {
        NameDialog("Rename shelf", "Shelf name", shelf.name, "Save", { renaming = false }) {
            Repository.renameShelf(shelf.id, it)
            renaming = false
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this shelf?") },
            text = { Text("The books stay in your library. Only the shelf goes.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Repository.deleteShelf(shelf.id)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    if (picking) {
        BookPickerDialog(
            title = "Books on ${shelf.name}",
            data = data,
            initial = shelf.bookIds.toSet(),
            dismiss = { picking = false },
            save = { ids ->
                picking = false
                val keep = shelf.bookIds.filter { it in ids }
                Repository.setShelfBooks(shelf.id, keep + ids.filterNot { it in keep })
            },
        )
    }
}

private fun sortLabel(key: String) = when (key) {
    "title" -> "Title"
    "author" -> "Author"
    "colour" -> "Colour"
    else -> "Added"
}

/** Breaks the row of books into shelf tiers that fit the screen width. Sets are never split. */
private fun splitIntoTiers(books: List<Book>, width: Dp, scale: Float): List<List<Book>> {
    val tiers = ArrayList<List<Book>>()
    var current = ArrayList<Book>()
    var used = 0f
    val groups = ArrayList<List<Book>>()
    var i = 0
    while (i < books.size) {
        val sid = books[i].setId
        if (sid == null) {
            groups.add(listOf(books[i])); i++
        } else {
            val g = ArrayList<Book>()
            while (i < books.size && books[i].setId == sid) { g.add(books[i]); i++ }
            groups.add(g)
        }
    }
    for (g in groups) {
        val w = g.sumOf { (spineWidth(it).value * scale + 2f).toDouble() }.toFloat()
        if (used + w > width.value && current.isNotEmpty()) {
            tiers.add(current)
            current = ArrayList()
            used = 0f
        }
        current.addAll(g)
        used += w
    }
    if (current.isNotEmpty()) tiers.add(current)
    return tiers
}

@Composable
private fun PulledBookCard(book: Book, data: AppData, open: () -> Unit, openSet: (String) -> Unit, remove: () -> Unit) {
    val thoughts = data.thoughtsFor(book.id).size
    val set = book.setId?.let { data.set(it) }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Cover(book, 64.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = TextHi)
                if (book.author.isNotBlank()) Text(book.author, fontSize = 13.sp, color = TextMid)
                Text(
                    "${if (thoughts == 1) "1 thought" else "$thoughts thoughts"} · ${formatReading(data.readingMillis(book.id))}",
                    fontSize = 12.sp,
                    color = TextMid,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (set != null) {
                    Pill(
                        "Vol ${book.volume ?: "?"} of ${set.title}",
                        Lime.copy(alpha = 0.14f), Lime,
                        onClick = { openSet(set.id) },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LimeButton("Open book", onClick = open, height = 44.dp)
                    GhostButton("Remove", onClick = remove, height = 44.dp)
                }
            }
        }
    }
}

/** Tick the books to include. */
@Composable
fun BookPickerDialog(
    title: String,
    data: AppData,
    initial: Set<String>,
    dismiss: () -> Unit,
    save: (List<String>) -> Unit,
    exclude: Set<String> = emptySet(),
) {
    var chosen by remember { mutableStateOf(initial) }
    val books = data.books.filter { it.id !in exclude }.sortedBy { it.title.lowercase() }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(title) },
        text = {
            if (books.isEmpty()) {
                Text("No books yet.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(books, key = { it.id }) { b ->
                        val on = b.id in chosen
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { chosen = if (on) chosen - b.id else chosen + b.id }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = on,
                                onCheckedChange = { chosen = if (it) chosen + b.id else chosen - b.id },
                                colors = CheckboxDefaults.colors(checkedColor = Lime, checkmarkColor = OnLime),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(b.title, color = TextHi, fontSize = 14.sp, maxLines = 2)
                                if (b.author.isNotBlank()) Text(b.author, color = TextMid, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { save(books.map { it.id }.filter { it in chosen }) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}
