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

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class MainActivity : ComponentActivity() {
    private val lab by lazy { ViewModelProvider(this)[StoryLabViewModel::class.java] }
    private val family by lazy { ViewModelProvider(this)[FamilyViewModel::class.java] }
    private val narration by lazy { ViewModelProvider(this)[NarrationViewModel::class.java] }
    private val drive by lazy { ViewModelProvider(this)[DriveViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by lab.state.collectAsState()
            val audio by narration.state.collectAsState()
            DisposableEffect(state.busy, audio.preparing) {
                if (state.busy || audio.preparing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            FamilyApp(family, lab, narration, drive)
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) { lab.cancel(); narration.background() }
        super.onStop()
    }
}

@Composable internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable internal fun ModelSettings(
    busy: Boolean, modelReady: Boolean, folderLabel: String?, selectedSize: TokenSize,
    modelKind: ModelKind, modelChanged: (ModelKind) -> Unit,
    chooseFolder: () -> Unit, pick: () -> Unit, download: () -> Unit,
    check: () -> Unit, sizeChanged: (TokenSize) -> Unit,
) {
    Section("Model files") {
        ModelKind.entries.forEach { kind ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = modelKind == kind, onClick = { modelChanged(kind) }, enabled = !busy)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(kind.label, style = MaterialTheme.typography.bodyMedium)
                    Text("${kind.megabytes} MB", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text("Marathi needs the English & Marathi model. Switching keeps both files. Downloads start only when you tap Download. Marathi quality is experimental.", style = MaterialTheme.typography.bodySmall)
        Text("Folder: ${folderLabel ?: "not selected"}", style = MaterialTheme.typography.titleSmall)
        Text("Choose or create Documents/StoryShelfModels on this phone. The saved file stays there after uninstall; select the same folder again after reinstalling.",
            style = MaterialTheme.typography.bodyMedium)
        Button(onClick = chooseFolder, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Choose model folder") }
        if (!modelReady) Button(onClick = download, enabled = !busy && folderLabel != null,
            modifier = Modifier.fillMaxWidth()) { Text("Download model · ${modelKind.megabytes} MB") }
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

@Composable internal fun StatusContent(state: StoryLabState, cancel: () -> Unit) {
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


private fun count(value: Int) = NumberFormat.getIntegerInstance(Locale.US).format(value)
