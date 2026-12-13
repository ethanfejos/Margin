package app.margin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.ClaudeClient
import app.margin.data.Repository
import app.margin.ui.theme.Danger
import app.margin.ui.theme.Lime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import app.margin.ui.theme.ThoughtStyle
import kotlinx.coroutines.launch

/** Text field with no chrome, a lime cursor and a placeholder. */
@Composable
fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = 1,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = style,
        cursorBrush = SolidColor(Lime),
        keyboardOptions = keyboardOptions,
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = style.copy(color = TextLo, textDecoration = TextDecoration.None),
                    )
                }
                inner()
            }
        },
    )
}

/** "8" becomes "Chapter 8"; anything else is kept as typed. */
fun normaliseChapter(raw: String): String {
    val t = raw.trim()
    return if (t.isNotEmpty() && t.all(Char::isDigit)) "Chapter $t" else t
}

@Composable
fun KeepScreen(bookId: String, back: () -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val book = data.book(bookId) ?: return
    val lastChapter = remember(bookId) {
        val last = Repository.current.thoughtsFor(bookId).maxByOrNull { it.createdAt }?.chapter.orEmpty()
        chapterNumber(last) ?: last
    }

    var chapter by remember { mutableStateOf(lastChapter) }
    var text by remember { mutableStateOf("") }
    var anchor by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val voice = rememberVoiceInput { spoken ->
        text = if (text.isBlank()) spoken else text.trimEnd() + " " + spoken
    }
    val earlier = data.thoughtsFor(bookId).sortedByDescending { it.createdAt }.take(5)

    GreenBackground(glowY = 0.0f) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Filled.Close, "Close", onClick = back, size = 40.dp)
                Spacer(Modifier.weight(1f))
                LimeButton(
                    "Keep",
                    onClick = {
                        Repository.keepThought(bookId, normaliseChapter(chapter), text, anchor)
                        back()
                    },
                    enabled = text.isNotBlank(),
                    height = 40.dp,
                )
            }

            Eyebrow("Capture", modifier = Modifier.padding(top = 8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(book, 34.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.titleSmall, color = TextHi, maxLines = 1)
                    val n = data.thoughtsFor(bookId).size
                    Text(if (n == 1) "1 thought" else "$n thoughts", fontSize = 12.sp, color = TextLo)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Eyebrow("Chapter")
                    PlainField(
                        value = chapter,
                        onValueChange = { chapter = it.take(24) },
                        placeholder = "–",
                        singleLine = true,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 40.sp,
                            lineHeight = 44.sp,
                            color = TextMid,
                            textAlign = TextAlign.End,
                        ),
                        modifier = Modifier.widthIn(min = 40.dp, max = 160.dp),
                    )
                }
            }

            GlassCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                PlainField(
                    value = anchor,
                    onValueChange = { anchor = it },
                    placeholder = "Name it in a few words",
                    singleLine = true,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextHi,
                        textDecoration = if (anchor.isNotEmpty()) TextDecoration.Underline else TextDecoration.None,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                PlainField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = "What struck you? One sentence, in your own words.",
                    minLines = 4,
                    style = ThoughtStyle.copy(color = TextHi, fontSize = 17.sp, lineHeight = 26.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    RoundButton(Icons.Filled.Mic, "Speak", onClick = voice, size = 40.dp)
                }
            }
            Text(
                "Only the name shows when it comes back. Back tomorrow, then in 3 days, a week, 3 weeks and 2 months.",
                style = MaterialTheme.typography.bodySmall,
                color = TextLo,
            )

            if (data.aiReady) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GhostButton(
                        if (busy) "Tidying…" else "Tidy it and name it",
                        icon = Icons.Filled.AutoAwesome,
                        enabled = text.isNotBlank() && !busy,
                        height = 42.dp,
                        onClick = {
                            busy = true
                            aiError = null
                            scope.launch {
                                try {
                                    val p = ClaudeClient.polish(data.settings.apiKey, text, book)
                                    text = p.thought
                                    if (p.anchor.isNotBlank()) anchor = p.anchor
                                } catch (e: Exception) {
                                    aiError = e.message ?: "Couldn't reach Claude"
                                }
                                busy = false
                            }
                        },
                    )
                    if (busy) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Lime)
                    }
                }
                aiError?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
            }

            if (earlier.isNotEmpty()) {
                Eyebrow("Earlier in this book", modifier = Modifier.padding(top = 10.dp))
                earlier.forEach { t ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                if (t.anchor.isNotBlank()) {
                                    AnchorTitle(t.anchor)
                                    Spacer(Modifier.height(6.dp))
                                }
                                Text(t.text, style = ThoughtStyle.copy(fontSize = 14.sp, lineHeight = 21.sp))
                            }
                            Spacer(Modifier.width(10.dp))
                            ChapterBadge(t.chapter, size = 22.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
