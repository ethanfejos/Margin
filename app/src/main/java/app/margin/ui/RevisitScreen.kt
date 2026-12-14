package app.margin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.margin.data.ClaudeClient
import app.margin.data.Repository
import app.margin.data.Srs
import app.margin.ui.theme.Danger
import app.margin.ui.theme.Lime
import app.margin.ui.theme.TextHi
import app.margin.ui.theme.TextLo
import app.margin.ui.theme.TextMid
import app.margin.ui.theme.ThoughtStyle
import kotlinx.coroutines.launch

@Composable
fun RevisitScreen(back: () -> Unit) {
    // Snapshot the queue so it doesn't reshuffle as thoughts are graded.
    val queue = remember { Repository.current.dueThoughts().map { it.id } }
    var index by remember { mutableIntStateOf(0) }
    val results = remember { mutableStateListOf<Srs.Grade>() }

    GreenBackground(glowY = 0.0f) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.Filled.Close, "Close", onClick = back, size = 36.dp)
                Spacer(Modifier.width(14.dp))
                if (queue.isNotEmpty()) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        queue.indices.forEach { i ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(if (i <= index) TextHi else Color(0x33FFFFFF)),
                            )
                        }
                    }
                }
            }

            if (index >= queue.size) {
                Summary(results, back)
            } else {
                key(queue[index]) {
                    RevisitItem(
                        thoughtId = queue[index],
                        onGraded = { g ->
                            results.add(g)
                            index++
                        },
                        onSkip = { index++ },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.RevisitItem(thoughtId: String, onGraded: (Srs.Grade) -> Unit, onSkip: () -> Unit) {
    val data = Repository.current
    val thought = data.thoughts.firstOrNull { it.id == thoughtId }
    val book = thought?.let { data.book(it.bookId) }
    if (thought == null || book == null) {
        Spacer(Modifier.height(40.dp))
        Text("This thought was deleted.", color = TextMid)
        GhostButton("Next", onClick = onSkip, modifier = Modifier.padding(top = 12.dp))
        return
    }

    var answer by remember { mutableStateOf("") }
    var revealed by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var verdict by remember { mutableStateOf<ClaudeClient.Verdict?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var preGraded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val voice = rememberVoiceInput { spoken ->
        answer = if (answer.isBlank()) spoken else answer.trimEnd() + " " + spoken
    }

    Column(
        Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(if (revealed) 24.dp else 90.dp))

        if (!revealed) {
            Eyebrow("Revisit")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, null, tint = Lime, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (thought.anchor.isNotBlank()) "Only your anchor shows here." else "Only the book and chapter show here.",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextHi,
                )
            }
            Text(
                if (data.aiReady) "Say or write what you still know, and Claude checks whether you got the core."
                else "Say or write what you still know, then check it against what you kept.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMid,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Top) {
                Cover(book, 26.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.titleSmall, color = TextHi, maxLines = 1)
                    if (book.author.isNotBlank()) Text(book.author, fontSize = 11.sp, color = TextLo, maxLines = 1)
                }
                ChapterBadge(thought.chapter, size = 26.sp)
            }
            Spacer(Modifier.height(12.dp))
            AnchorTitle(if (thought.anchor.isNotBlank()) thought.anchor else "What did you keep here?", size = 17.sp)
            val tags = app.margin.data.Tags.of(thought)
            if (tags.isNotEmpty()) {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.take(3).forEach { TagChip(it) }
                }
            }
            if (revealed) {
                Spacer(Modifier.height(10.dp))
                ThoughtText(thought.text, style = ThoughtStyle.copy(color = TextHi))
            }
        }

        if (revealed) {
            if (answer.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Eyebrow("You said")
                Text(answer, style = ThoughtStyle, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(18.dp))
            if (checking) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Lime)
                    Spacer(Modifier.width(10.dp))
                    Text("Checking…", color = TextMid)
                }
            }
            verdict?.let { v ->
                Text(
                    v.grade.label + ".",
                    style = MaterialTheme.typography.displaySmall,
                    color = if (v.grade == Srs.Grade.MISSED) TextHi else Lime,
                )
                if (v.note.isNotBlank()) {
                    Text(v.note, style = MaterialTheme.typography.bodyMedium, color = TextMid, modifier = Modifier.padding(top = 4.dp))
                }
            }
            aiError?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    thought.stage + 1 >= Srs.intervalsDays.size -> "Got it settles this one for good."
                    else -> "Got it brings it back in ${Srs.intervalsDays[thought.stage + 1]} days. Missed brings it back tomorrow."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextLo,
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    // Bottom controls
    if (!revealed) {
        GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
            Row(verticalAlignment = Alignment.Bottom) {
                PlainField(
                    value = answer,
                    onValueChange = { answer = it },
                    placeholder = "From memory…",
                    minLines = 2,
                    style = ThoughtStyle.copy(color = TextHi),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                RoundButton(Icons.Filled.Mic, "Speak", onClick = voice, size = 36.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
        val aiReady = data.aiReady && answer.isNotBlank()
        Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(
                "I don't remember",
                onClick = {
                    Repository.grade(thought.id, Srs.Grade.MISSED)
                    preGraded = true
                    revealed = true
                    verdict = ClaudeClient.Verdict(Srs.Grade.MISSED, "")
                },
                modifier = Modifier.weight(1f),
            )
            LimeButton(
                if (aiReady) "Check" else "Reveal",
                enabled = answer.isNotBlank(),
                onClick = {
                    revealed = true
                    if (aiReady) {
                        checking = true
                        scope.launch {
                            try {
                                verdict = ClaudeClient.check(data.settings.apiKey, thought, answer, book)
                            } catch (e: Exception) {
                                aiError = e.message ?: "Couldn't reach Claude"
                            }
                            checking = false
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    } else if (preGraded) {
        // "I don't remember" was already graded; just move on.
        LimeButton("Next", onClick = { onGraded(Srs.Grade.MISSED) }, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))
    } else {
        Text(
            if (verdict != null) "Agree? Confirm, or pick another." else "How did you do?",
            style = MaterialTheme.typography.labelMedium,
            color = TextMid,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Srs.Grade.entries.forEach { g ->
                val suggested = verdict?.grade == g
                val onClick = {
                    Repository.grade(thought.id, g)
                    onGraded(g)
                }
                if (suggested) {
                    LimeButton(g.label, onClick = onClick, enabled = !checking, modifier = Modifier.weight(1f), height = 48.dp)
                } else {
                    GhostButton(g.label, onClick = onClick, enabled = !checking, modifier = Modifier.weight(1f), height = 48.dp)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Summary(results: List<Srs.Grade>, back: () -> Unit) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
        if (results.isEmpty()) {
            Headline("Nothing due.", "Keep reading.", accent = "reading")
            Spacer(Modifier.height(10.dp))
            Text("Kept thoughts come back on their own schedule.", color = TextMid)
        } else {
            val got = results.count { it == Srs.Grade.GOT_IT }
            Headline("$got of ${results.size}", "came back clearly.", accent = "clearly")
            Spacer(Modifier.height(10.dp))
            Text("The shaky ones will return sooner.", color = TextMid)
        }
    }
    LimeButton("Done", onClick = back, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp))
}
