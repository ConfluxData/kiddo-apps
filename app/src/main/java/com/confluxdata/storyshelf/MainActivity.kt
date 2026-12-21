package com.confluxdata.storyshelf

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val lab by lazy { ViewModelProvider(this)[StoryLabViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by lab.state.collectAsState()
            DisposableEffect(state.busy) {
                if (state.busy) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) lab.importModel(uri)
            }
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().safeDrawingPadding()
                            .verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Text("StoryShelf · Story Lab", style = MaterialTheme.typography.headlineMedium)
                        if (!state.parentConfirmed) {
                            Text("Parent testing only. This lab generates unreviewed drafts. Use fictional characters and no personal information.")
                            Button(onClick = lab::confirmParent) { Text("I’m the parent · open lab") }
                        } else {
                            Text("Offline English stories · Android 16+ · target 8 GB RAM")
                            Text(if (state.modelReady) "Model ready: ${ModelSpec.NAME}" else "One-time setup: download 491 MB over the internet. Leave about 600 MB free; Wi-Fi recommended. Your story ideas stay on this phone.")
                            if (!state.modelReady) {
                                Button(onClick = lab::downloadModel, enabled = !state.busy) {
                                    Text("Download model · 491 MB")
                                }
                                Text("Downloads from Hugging Face (Qwen, Apache 2.0). Once ready, stories are generated offline. Keep this screen open during setup.")
                            }
                            OutlinedButton(
                                onClick = { picker.launch(arrayOf("*/*")) },
                                enabled = !state.busy,
                            ) { Text(if (state.modelReady) "Replace model file" else "Or import an existing model file") }
                            OutlinedTextField(
                                value = state.idea,
                                onValueChange = lab::ideaChanged,
                                label = { Text("Your fictional story idea") },
                                supportingText = { Text("${state.idea.length}/${StoryPolicy.MAX_IDEA} characters · English first") },
                                enabled = !state.busy,
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                            )
                            Button(onClick = lab::generate, enabled = state.modelReady && !state.busy) {
                                Text("Generate story on this phone")
                            }
                            Text(state.status)
                            state.generationProgress?.let { progress ->
                                Text("${progress.stage.label} · ${state.generationSeconds}s elapsed")
                                if (progress.tokens > 0) Text("${progress.tokens} tokens generated")
                            }
                            if (state.busy) {
                                Text("The screen stays awake while this runs. Leaving the app cancels the task.")
                                state.downloadPercent?.let { percent ->
                                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                                } ?: CircularProgressIndicator()
                                OutlinedButton(onClick = lab::cancel) { Text("Cancel") }
                            }
                            state.draft?.let { draft ->
                                Text("UNREVIEWED DRAFT · parent only", style = MaterialTheme.typography.titleMedium)
                                Text(String.format(Locale.US, "Local generation including model load: %.1f seconds", draft.elapsedMs / 1000.0))
                                SelectionContainer { Text(draft.text, style = MaterialTheme.typography.bodyLarge) }
                                Text("Review before sharing with a child. This lab has no child shelf, automatic approval, saving or audio playback.")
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
