package com.confluxdata.storyshelf

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val lab by lazy { ViewModelProvider(this)[StoryLabViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = remember { lightColorScheme(
                primary = Color(0xFF286451), background = Color(0xFFF6F8F5),
                surface = Color(0xFFF6F8F5), surfaceContainerLow = Color.White,
            ) }
            val state by lab.state.collectAsState()
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            DisposableEffect(state.busy) {
                if (state.busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) lab.importModel(uri)
            }
            val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                if (uri != null) lab.selectFolder(uri)
            }
            MaterialTheme(colorScheme = colors) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 20.dp)) {
                        Spacer(Modifier.height(16.dp))
                        Text("StoryShelf", style = MaterialTheme.typography.headlineLarge)
                        Text("Your family’s story lab", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        if (state.parentConfirmed) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PageButton("Story", !settingsOpen, { settingsOpen = false }, Modifier.weight(1f))
                                PageButton("Settings", settingsOpen, { settingsOpen = true }, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        key(settingsOpen) {
                            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                if (!state.parentConfirmed) {
                                    Section("Parents only") {
                                        Text("Generate and review stories here before sharing with a child. Please use fictional characters and leave out personal information.")
                                        Button(onClick = lab::confirmParent, modifier = Modifier.fillMaxWidth()) { Text("Open parent lab") }
                                    }
                                } else {
                                    if (settingsOpen) {
                                        ModelSettings(state.busy, state.modelReady, state.folderLabel, state.tokenSize, { folderPicker.launch(null) },
                                            { picker.launch(arrayOf("*/*")) }, lab::downloadModel,
                                            lab::checkSavedModel, lab::changeTokenSize)
                                    } else {
                                        StoryContent(state.idea, state.modelReady, state.busy, state.tokenSize,
                                            lab::ideaChanged, lab::generate, { settingsOpen = true })
                                    }
                                    StatusContent(state, lab::cancel)
                                    if (!settingsOpen) state.draft?.let { StoryResult(it) }
                                }
                                Spacer(Modifier.height(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) lab.cancel()
        super.onStop()
    }
}

@Composable private fun PageButton(label: String, selected: Boolean, click: () -> Unit, modifier: Modifier) {
    if (selected) Button(onClick = click, modifier = modifier.heightIn(min = 48.dp)) { Text(label) }
    else OutlinedButton(onClick = click, modifier = modifier.heightIn(min = 48.dp)) { Text(label) }
}

@Composable private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable private fun StoryContent(idea: String, modelReady: Boolean, busy: Boolean, size: TokenSize,
    change: (String) -> Unit, generate: () -> Unit, settings: () -> Unit) {
    Section("Make a little story") {
        if (!modelReady) {
            Text("Set up your model in Settings first. After setup, stories work offline.")
            Button(onClick = settings, modifier = Modifier.fillMaxWidth()) { Text("Open settings") }
        } else {
            Text("${size.label} · up to ${count(size.maxTokens)} tokens",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedTextField(value = idea, onValueChange = change,
            label = { Text("Story idea") }, minLines = 3, maxLines = 6,
            supportingText = { Text("${idea.length}/${StoryPolicy.MAX_IDEA} · English") },
            enabled = !busy, modifier = Modifier.fillMaxWidth())
        Button(onClick = generate, enabled = modelReady && !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Generate story") }
    }
}

@Composable private fun ModelSettings(
    busy: Boolean, modelReady: Boolean, folderLabel: String?, selectedSize: TokenSize,
    chooseFolder: () -> Unit, pick: () -> Unit, download: () -> Unit,
    check: () -> Unit, sizeChanged: (TokenSize) -> Unit,
) {
    Section("Model files") {
        Text(ModelSpec.NAME, style = MaterialTheme.typography.bodyMedium)
        Text("Folder: ${folderLabel ?: "not selected"}", style = MaterialTheme.typography.titleSmall)
        Text("Choose or create Documents/StoryShelfModels on this phone. The saved file stays there after uninstall; select the same folder again after reinstalling.",
            style = MaterialTheme.typography.bodyMedium)
        Button(onClick = chooseFolder, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Choose model folder") }
        if (!modelReady) Button(onClick = download, enabled = !busy && folderLabel != null,
            modifier = Modifier.fillMaxWidth()) { Text("Download model · 491 MB") }
        OutlinedButton(onClick = pick, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Pick existing model") }
        TextButton(onClick = check, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Check saved model") }
        Text("Leave about 1.2 GB free for the reusable file and its working copy. Downloads start only when you tap. Qwen / Hugging Face · Apache 2.0.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Section("Token budget") {
        TokenSize.entries.forEach { size ->
            Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { sizeChanged(size) }
                .heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selectedSize == size, onClick = { sizeChanged(size) }, enabled = !busy)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(size.label, style = MaterialTheme.typography.titleMedium)
                    Text("${count(size.maxTokens)} tokens", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Medium is the default. This is a maximum, not a requested story length or paid credit. The model can finish earlier; the three-minute time limit still applies.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun StatusContent(state: StoryLabState, cancel: () -> Unit) {
    Section(if (state.busy) "In progress" else "Status") {
        Text(state.status, style = MaterialTheme.typography.bodyMedium)
        state.generationProgress?.let { progress ->
            Text("${progress.stage.label} · ${state.generationSeconds}s", style = MaterialTheme.typography.titleMedium)
            Text("${count(progress.tokens)} tokens generated")
        }
        if (state.busy) {
            state.downloadPercent?.let { percent ->
                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
            } ?: CircularProgressIndicator(modifier = Modifier.size(28.dp))
            Text("Screen stays awake. Leaving the app cancels this task.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = cancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
    }
}

@Composable private fun StoryResult(draft: StoryDraft) {
    val chunks = remember(draft.text) { draft.text.chunked(3000) }
    Section("Your draft") {
        Text("Parent review required", style = MaterialTheme.typography.labelLarge)
        Text(String.format(Locale.US, "Generated locally in %.1f seconds", draft.elapsedMs / 1000.0),
            style = MaterialTheme.typography.bodySmall)
        SelectionContainer {
            LazyColumn(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chunks) { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
        }
        Text("Review before sharing with a child.", style = MaterialTheme.typography.bodySmall)
    }
}

private fun count(value: Int) = NumberFormat.getIntegerInstance(Locale.US).format(value)
