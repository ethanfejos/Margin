package app.margin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.margin.data.ClaudeClient
import app.margin.data.Repository
import app.margin.data.Srs
import app.margin.ui.theme.ThoughtStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisitScreen(back: () -> Unit) {
    // Take a snapshot so the queue doesn't reshuffle as thoughts are graded.
    val queue = remember { Repository.current.dueThoughts().map { it.id } }
    var index by remember { mutableIntStateOf(0) }
    val results = remember { mutableStateListOf<Srs.Grade>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (index < queue.size) "Revisit ${index + 1} of ${queue.size}" else "Revisit") },
                navigationIcon = {
                    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            if (queue.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { index.toFloat() / queue.size },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
                Spacer(Modifier.height(20.dp))
            }

            if (index >= queue.size) {
                Summary(results, back)
            } else {
                // Key by id so each thought gets fresh answer/reveal state.
                androidx.compose.runtime.key(queue[index]) {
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
private fun RevisitItem(thoughtId: String, onGraded: (Srs.Grade) -> Unit, onSkip: () -> Unit) {
    val data = Repository.current
    val thought = data.thoughts.firstOrNull { it.id == thoughtId }
    val book = thought?.let { data.book(it.bookId) }
    if (thought == null || book == null) {
        Text("This thought was deleted.")
        TextButton(onClick = onSkip) { Text("Next") }
        return
    }

    var answer by remember { mutableStateOf("") }
    var revealed by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var verdict by remember { mutableStateOf<ClaudeClient.Verdict?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val voice = rememberVoiceInput { spoken ->
        answer = if (answer.isBlank()) spoken else answer.trimEnd() + " " + spoken
    }

    Text(book.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (thought.chapter.isNotBlank()) {
        Text(thought.chapter, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(18.dp))

    Text(
        if (thought.anchor.isNotBlank()) thought.anchor else "What did you keep here?",
        style = MaterialTheme.typography.headlineMedium,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        if (thought.anchor.isNotBlank()) "What was the thought behind this?" else "Say it in your own words before you look.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(18.dp))

    OutlinedTextField(
        value = answer,
        onValueChange = { answer = it },
        enabled = !revealed,
        label = { Text("From memory") },
        minLines = 3,
        textStyle = ThoughtStyle,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        trailingIcon = {
            if (!revealed) IconButton(onClick = voice) { Icon(Icons.Filled.Mic, "Speak") }
        },
    )
    Spacer(Modifier.height(14.dp))

    if (!revealed) {
        val aiReady = data.aiReady && answer.isNotBlank()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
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
            ) { Text(if (answer.isBlank()) "I can't remember" else if (aiReady) "Check" else "Reveal") }
            OutlinedButton(onClick = onSkip) { Text("Skip") }
        }
        return
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("You kept", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(thought.text, style = ThoughtStyle)
        }
    }
    Spacer(Modifier.height(14.dp))

    if (checking) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("Checking your answer…", style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(14.dp))
    }
    verdict?.let { v ->
        Text(v.grade.label, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        if (v.note.isNotBlank()) Text(v.note, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(14.dp))
    }
    aiError?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
    }

    Text(
        if (verdict != null) "Agree? Tap to confirm, or pick another." else "How did you do?",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Srs.Grade.entries.forEach { g ->
            val suggested = verdict?.grade == g
            val onClick = {
                Repository.grade(thought.id, g)
                onGraded(g)
            }
            if (suggested) {
                Button(onClick = onClick, modifier = Modifier.weight(1f), enabled = !checking) { Text(g.label) }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.weight(1f),
                    enabled = !checking,
                    colors = ButtonDefaults.outlinedButtonColors(),
                ) { Text(g.label) }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        when {
            thought.stage + 1 >= Srs.intervalsDays.size -> "Got it settles this one; it won't come back again."
            else -> "Got it: back in ${Srs.intervalsDays[thought.stage + 1]} days. Missed: back tomorrow."
        },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun Summary(results: List<Srs.Grade>, back: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    if (results.isEmpty()) {
        Text("Nothing to revisit right now", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Kept thoughts come back on their own schedule. Keep reading.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        val got = results.count { it == Srs.Grade.GOT_IT }
        Text("Done for today", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "$got of ${results.size} came back clearly. The shaky ones will return sooner.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    Spacer(Modifier.height(24.dp))
    Button(onClick = back) { Text("Back to books") }
}
