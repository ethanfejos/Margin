package app.margin.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.margin.data.Exporter
import app.margin.data.Repository
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(back: () -> Unit) {
    val data by Repository.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var key by remember { mutableStateOf(data.settings.apiKey) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun writeTo(uri: Uri?, text: String) {
        if (uri == null) return
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
        }.onSuccess { toast("Exported") }.onFailure { toast("Export failed") }
    }

    val exportMd = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        writeTo(uri, Exporter.markdown(Repository.current))
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        writeTo(uri, Exporter.json(Repository.current))
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingImport = uri
    }

    GreenBackground(glowY = 0f) { Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Reminders")
            ToggleRow(
                title = "Daily revisit reminder",
                body = "Around 9am, only on days when thoughts are coming back.",
                checked = data.settings.remindersOn,
                onChange = { on -> Repository.updateSettings { it.copy(remindersOn = on) } },
            )

            HorizontalDivider()
            Section("Background sound")
            Text(
                "Plays during a reading session and pauses with the timer. Choose it on the session screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Volume", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 16.dp))
                androidx.compose.material3.Slider(
                    value = data.settings.soundVolume,
                    onValueChange = { Repository.setSoundVolume(it) },
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider()
            Section("AI help (optional)")
            Text(
                "With your own Anthropic API key, Claude can tidy a kept thought and suggest an anchor, " +
                    "and judge your answer when a thought comes back. When it's on, the thought, your answer " +
                    "and the book's title and author are sent to Anthropic. Everything else stays on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = key,
                onValueChange = {
                    key = it.trim()
                    Repository.updateSettings { s -> s.copy(apiKey = key) }
                },
                label = { Text("Anthropic API key") },
                placeholder = { Text("sk-ant-…") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            ToggleRow(
                title = "Use Claude",
                body = if (key.isBlank()) "Add a key first." else "Tidy and check with Claude.",
                checked = data.settings.aiEnabled && key.isNotBlank(),
                enabled = key.isNotBlank(),
                onChange = { on -> Repository.updateSettings { it.copy(aiEnabled = on) } },
            )

            HorizontalDivider()
            Section("Your data")
            Text(
                "${data.books.size} books · ${data.thoughts.size} thoughts. Stored only on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { exportMd.launch("kept-thoughts-${LocalDate.now()}.md") }, modifier = Modifier.fillMaxWidth()) {
                Text("Export thoughts as Markdown")
            }
            OutlinedButton(onClick = { exportJson.launch("margin-backup-${LocalDate.now()}.json") }, modifier = Modifier.fillMaxWidth()) {
                Text("Export full backup")
            }
            OutlinedButton(onClick = { importJson.launch(arrayOf("application/json", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Restore from backup")
            }

            HorizontalDivider()
            Section("How revisits work")
            Text(
                "Each kept thought comes back after 1 day, 3 days, 1 week, 3 weeks and 2 months. " +
                    "Got it moves it up a step. Partly keeps it on the same step. Missed starts it again tomorrow. " +
                    "After the 2-month revisit it has stuck, and stops coming back.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
        }
    } }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Restore this backup?") },
            text = { Text("It replaces all books and thoughts on this phone. Export a backup first if you're unsure.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    val text = runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                    if (text == null) {
                        toast("Couldn't read that file")
                    } else {
                        Repository.importBackup(text)
                            .onSuccess { toast("Restored $it thoughts") }
                            .onFailure { toast("That isn't a Margin backup") }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    body: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
