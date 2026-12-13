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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.ClaudeClient
import app.margin.data.Repository
import app.margin.ui.theme.ThoughtStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepScreen(bookId: String, back: () -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val book = data.book(bookId) ?: return
    val lastChapter = remember(bookId) {
        Repository.current.thoughtsFor(bookId).maxByOrNull { it.createdAt }?.chapter.orEmpty()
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Keep a thought") },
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                book.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = chapter,
                onValueChange = { chapter = it },
                label = { Text("Chapter") },
                placeholder = { Text("e.g. Chapter 3") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("What struck you?") },
                placeholder = { Text("One sentence, in your own words") },
                textStyle = ThoughtStyle,
                minLines = 4,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                trailingIcon = {
                    IconButton(onClick = voice) { Icon(Icons.Filled.Mic, "Speak") }
                },
            )

            if (data.aiReady) {
                FilledTonalButton(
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
                    enabled = text.isNotBlank() && !busy,
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Tidy it and suggest an anchor")
                }
                aiError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }

            OutlinedTextField(
                value = anchor,
                onValueChange = { anchor = it },
                label = { Text("Anchor (optional)") },
                placeholder = { Text("2–5 words naming the idea") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    Text("Shown on its own as the cue when this thought comes back.")
                },
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Back tomorrow, then in 3 days, 1 week, 3 weeks, 2 months.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }

            Button(
                onClick = {
                    Repository.keepThought(bookId, chapter, text, anchor)
                    back()
                },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Keep it") }

            Spacer(Modifier.height(24.dp))
        }
    }
}
