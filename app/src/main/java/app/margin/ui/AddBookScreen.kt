package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.margin.data.BookSearch
import app.margin.data.BookStatus
import app.margin.data.Repository
import app.margin.data.SearchResult
import app.margin.ui.theme.Danger
import app.margin.ui.theme.Lime
import app.margin.ui.theme.OnLime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun AddBookScreen(back: () -> Unit, added: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(BookStatus.READING) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun runSearch() {
        if (query.isBlank()) return
        keyboard?.hide()
        loading = true
        failed = null
        scope.launch {
            try {
                results = BookSearch.search(query)
            } catch (e: Exception) {
                failed = "Couldn't search right now. Check your connection, or add the book by hand."
                results = emptyList()
            }
            searched = true
            loading = false
        }
    }

    GreenBackground(glowY = 0.0f) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back, size = 40.dp)
                Spacer(Modifier.weight(1f))
                GhostButton("Add by hand", onClick = { manual = true }, height = 38.dp)
            }
            Spacer(Modifier.height(18.dp))
            Eyebrow("Add a book")
            Spacer(Modifier.height(8.dp))
            Headline("Find it", "by title or author.", accent = "title", size = 30.sp)
            Spacer(Modifier.height(16.dp))

            GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, null, tint = TextMid)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextHi),
                        cursorBrush = SolidColor(Lime),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) Text("Title, author or ISBN", color = TextLo, style = MaterialTheme.typography.bodyLarge)
                                inner()
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Add to", fontSize = 13.sp, color = TextMid)
                Chip("Reading", status == BookStatus.READING) { status = BookStatus.READING }
                Chip("Want to read", status == BookStatus.WANT) { status = BookStatus.WANT }
            }
            Spacer(Modifier.height(10.dp))

            when {
                loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Lime)
                }
                failed != null -> Text(failed!!, modifier = Modifier.padding(8.dp), color = Danger)
                searched && results.isEmpty() -> Column(Modifier.padding(vertical = 8.dp)) {
                    Text("No matches.", color = TextMid)
                    TextButton(onClick = { manual = true }) { Text("Add it by hand") }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(results) { r ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { added(Repository.addBook(r.title, r.author, r.coverUrl, r.pages, status)) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(46.dp, 69.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF1E3F2F)),
                        ) {
                            if (r.coverUrl != null) {
                                AsyncImage(
                                    model = r.coverUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium, color = TextHi, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val meta = listOfNotNull(
                                r.author.takeIf { it.isNotBlank() },
                                r.year?.toString(),
                                r.pages?.let { "$it pages" },
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = TextMid)
                        }
                    }
                }
            }
        }
    }

    if (manual) {
        ManualBookDialog(
            initialTitle = query,
            dismiss = { manual = false },
            save = { title, author, pages ->
                manual = false
                added(Repository.addBook(title, author, null, pages, status))
            },
        )
    }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 13.sp,
        color = if (on) OnLime else TextHi,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (on) Lime else Color(0x1CFFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

@Composable
private fun ManualBookDialog(
    initialTitle: String,
    dismiss: () -> Unit,
    save: (String, String, Int?) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var author by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Add by hand") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(author, { author = it }, label = { Text("Author") }, singleLine = true)
                OutlinedTextField(
                    pages, { pages = it.filter(Char::isDigit) },
                    label = { Text("Pages (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { save(title, author, pages.toIntOrNull()) }, enabled = title.isNotBlank()) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}
