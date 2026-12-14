package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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

/** Progress through one book: pages if known, else finished or not. */
private fun fraction(b: Book): Float {
    if (b.status == BookStatus.FINISHED) return 1f
    val total = b.totalPages ?: return 0f
    return if (total > 0) (b.currentPage.toFloat() / total).coerceIn(0f, 1f) else 0f
}

@Composable
fun SetScreen(setId: String, back: () -> Unit, openBook: (String) -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val set = data.set(setId)
    LaunchedEffect(set == null) { if (set == null) back() }
    if (set == null) return

    val vols = data.volumes(setId)
    val pagesKnown = vols.all { it.totalPages != null && it.totalPages > 0 }
    val totalPages = vols.sumOf { it.totalPages ?: 0 }
    val readPages = vols.sumOf { if (it.status == BookStatus.FINISHED) (it.totalPages ?: 0) else it.currentPage.coerceAtMost(it.totalPages ?: Int.MAX_VALUE) }
    val overall = if (pagesKnown && totalPages > 0) readPages.toFloat() / totalPages else vols.map { fraction(it) }.average().toFloat()
    val thoughts = data.thoughts.count { t -> vols.any { it.id == t.bookId } }
    val millis = vols.sumOf { data.readingMillis(it.id) }
    val shelvesWith = data.shelves.filter { s -> vols.any { it.id in s.bookIds } }

    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var shelving by remember { mutableStateOf(false) }
    var confirmUngroup by remember { mutableStateOf(false) }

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
                shelvesWith.firstOrNull()?.let { s ->
                    Pill("On ${s.name}", Wood, Color(0xFFF4EBDD))
                    Spacer(Modifier.width(8.dp))
                }
                Box {
                    RoundButton(Icons.Filled.MoreVert, "Set options", onClick = { menu = true }, size = 44.dp)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Rename set") }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text("Put the set on a shelf") }, onClick = { menu = false; shelving = true })
                        DropdownMenuItem(text = { Text("Ungroup volumes") }, onClick = { menu = false; confirmUngroup = true })
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Bookcase(height = 116.dp, plaque = null) {
                vols.forEach { Spine(it, 116.dp, onClick = { openBook(it.id) }) }
            }

            Eyebrow(if (vols.size == 1) "Set · 1 volume" else "Set · ${vols.size} volumes", color = Lime, modifier = Modifier.padding(top = 20.dp))
            Text(
                set.title,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp, lineHeight = 34.sp),
                color = TextHi,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (set.author.isNotBlank()) Text(set.author, fontSize = 14.sp, color = TextMid, modifier = Modifier.padding(top = 4.dp))

            GlassCard(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${(overall * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, color = TextHi, modifier = Modifier.weight(1f))
                    if (pagesKnown && totalPages > 0) {
                        Text("%,d of %,d pages".format(readPages, totalPages), fontSize = 13.sp, color = TextMid)
                    } else {
                        Text("${vols.count { it.status == BookStatus.FINISHED }} of ${vols.size} finished", fontSize = 13.sp, color = TextMid)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    vols.forEach { v ->
                        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color(0x22FFFFFF))) {
                            Box(Modifier.fillMaxWidth(fraction(v)).fillMaxHeight().background(Lime))
                        }
                    }
                }
                Text(
                    "${if (thoughts == 1) "1 thought" else "$thoughts thoughts"} · ${formatReading(millis)} across the set",
                    fontSize = 13.sp,
                    color = TextMid,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                vols.forEach { v ->
                    val f = fraction(v)
                    val done = f >= 1f
                    val started = v.status == BookStatus.READING || f > 0f
                    val n = data.thoughtsFor(v.id).size
                    GlassCard(onClick = { openBook(v.id) }, modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Cover(v, 32.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    (v.volume?.let { "Vol. $it · " } ?: "") + v.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextHi,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOf(
                                        when {
                                            done -> "Finished"
                                            v.totalPages != null && v.currentPage > 0 -> "Page ${v.currentPage} of ${v.totalPages}"
                                            started -> "Reading"
                                            else -> "Not started"
                                        },
                                        if (n == 1) "1 thought" else "$n thoughts",
                                    ).joinToString(" · "),
                                    fontSize = 12.sp,
                                    color = TextMid,
                                )
                            }
                            Text(
                                when {
                                    done -> "Done"
                                    started -> "${(f * 100).toInt()}%"
                                    else -> "Next"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (done) OnLime else if (started) Lime else TextMid,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (done) Dot else if (started) Lime.copy(alpha = 0.14f) else Color(0x1AFFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                GhostButton("Add a volume", onClick = { adding = true }, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth(), height = 46.dp)
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (renaming) {
        SetDetailsDialog(set.title, set.author, { renaming = false }) { t, a ->
            Repository.renameSet(set.id, t, a)
            renaming = false
        }
    }
    if (adding) {
        BookPickerDialog(
            title = "Add volumes",
            data = data,
            initial = emptySet(),
            exclude = vols.map { it.id }.toSet(),
            dismiss = { adding = false },
            save = { ids ->
                adding = false
                var next = (vols.mapNotNull { it.volume }.maxOrNull() ?: 0) + 1
                ids.forEach { Repository.setBookSet(it, set.id, next++) }
            },
        )
    }
    if (shelving) {
        ShelfChoiceDialog(data, { shelving = false }) { shelfId ->
            shelving = false
            Repository.addToShelf(shelfId, vols.map { it.id })
        }
    }
    if (confirmUngroup) {
        AlertDialog(
            onDismissRequest = { confirmUngroup = false },
            title = { Text("Ungroup this set?") },
            text = { Text("The volumes stay as separate books, with their thoughts.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmUngroup = false
                    Repository.deleteSet(set.id)
                }) { Text("Ungroup") }
            },
            dismissButton = { TextButton(onClick = { confirmUngroup = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun SetDetailsDialog(title: String, author: String, dismiss: () -> Unit, save: (String, String) -> Unit) {
    var t by remember { mutableStateOf(title) }
    var a by remember { mutableStateOf(author) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Set details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(t, { t = it }, label = { Text("Title of the whole work") }, singleLine = true)
                OutlinedTextField(a, { a = it }, label = { Text("Author") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { save(t, a) }, enabled = t.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

/** Pick one shelf. */
@Composable
fun ShelfChoiceDialog(data: AppData, dismiss: () -> Unit, choose: (String) -> Unit) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Which shelf?") },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(data.shelves, key = { it.id }) { s ->
                        Text(
                            s.name,
                            color = TextHi,
                            fontSize = 15.sp,
                            modifier = Modifier.fillMaxWidth().clickable { choose(s.id) }.padding(vertical = 12.dp),
                        )
                    }
                }
                OutlinedTextField(newName, { newName = it }, label = { Text("Or a new shelf") }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { choose(Repository.createShelf(newName)) }, enabled = newName.isNotBlank()) { Text("Make shelf") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

/** Put a book on any number of shelves, or make a new one. */
@Composable
fun ShelvesForBookDialog(data: AppData, bookId: String, dismiss: () -> Unit) {
    var chosen by remember { mutableStateOf(data.shelvesFor(bookId).map { it.id }.toSet()) }
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Shelves") },
        text = {
            Column {
                if (data.shelves.isEmpty()) Text("No shelves yet. Name one below.", color = TextMid)
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(data.shelves, key = { it.id }) { s ->
                        val on = s.id in chosen
                        Row(
                            Modifier.fillMaxWidth().clickable { chosen = if (on) chosen - s.id else chosen + s.id },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = on,
                                onCheckedChange = { chosen = if (it) chosen + s.id else chosen - s.id },
                                colors = CheckboxDefaults.colors(checkedColor = Lime, checkmarkColor = OnLime),
                            )
                            Text(s.name, color = TextHi, fontSize = 15.sp)
                        }
                    }
                }
                OutlinedTextField(newName, { newName = it }, label = { Text("New shelf") }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ids = if (newName.isNotBlank()) chosen + Repository.createShelf(newName) else chosen
                Repository.setBookShelves(bookId, ids)
                dismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

/** Put a book into a multi-volume set as a given volume. */
@Composable
fun SetForBookDialog(data: AppData, book: Book, dismiss: () -> Unit) {
    var choice by remember { mutableStateOf(book.setId ?: if (data.sets.isEmpty()) "new" else data.sets.first().id) }
    val guess = Regex("(?i)\\b(?:vol(?:ume)?\\.?\\s*)?(\\d+|[ivx]+)\\s*$").find(book.title.trim())
    var volume by remember {
        mutableStateOf(book.volume?.toString() ?: guess?.groupValues?.get(1)?.let { romanOrInt(it) }?.toString() ?: "1")
    }
    var newTitle by remember {
        mutableStateOf(book.title.replace(Regex("(?i)[,:\\-–]?\\s*(vol(ume)?\\.?\\s*)?(\\d+|[ivx]+)\\s*$"), "").trim())
    }
    var newAuthor by remember { mutableStateOf(book.author) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Multi-volume set") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                data.sets.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable { choice = s.id }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(choice == s.id, { choice = s.id }, colors = RadioButtonDefaults.colors(selectedColor = Lime))
                        Text(s.title, color = TextHi, fontSize = 15.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { choice = "new" }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(choice == "new", { choice = "new" }, colors = RadioButtonDefaults.colors(selectedColor = Lime))
                    Text("A new set", color = TextHi, fontSize = 15.sp)
                }
                if (choice == "new") {
                    OutlinedTextField(newTitle, { newTitle = it }, label = { Text("Title of the whole work") }, singleLine = true)
                    OutlinedTextField(newAuthor, { newAuthor = it }, label = { Text("Author") }, singleLine = true)
                }
                OutlinedTextField(
                    volume, { volume = it.filter(Char::isDigit) },
                    label = { Text("Volume number") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (book.setId != null) {
                    TextButton(onClick = {
                        Repository.setBookSet(book.id, null, null)
                        dismiss()
                    }) { Text("Take it out of its set") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val setId = if (choice == "new") Repository.createSet(newTitle, newAuthor) else choice
                    Repository.setBookSet(book.id, setId, volume.toIntOrNull())
                    dismiss()
                },
                enabled = choice != "new" || newTitle.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}

private fun romanOrInt(s: String): Int? {
    s.toIntOrNull()?.let { return it }
    val map = mapOf('i' to 1, 'v' to 5, 'x' to 10)
    var total = 0
    var prev = 0
    for (c in s.lowercase().reversed()) {
        val v = map[c] ?: return null
        if (v < prev) total -= v else { total += v; prev = v }
    }
    return total.takeIf { it > 0 }
}
