package com.confluxdata.storyshelf

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class StoryLabState(
    val idea: String = "A small dragon and a squirrel learn to share a moonlit garden",
    val modelReady: Boolean = false,
    val modelKind: ModelKind = ModelKind.ENGLISH,
    val busy: Boolean = false,
    val status: String = "Download the story model once to begin.",
    val downloadPercent: Int? = null,
    val draft: StoryDraft? = null,
    val generationProgress: GenerationProgress? = null,
    val generationSeconds: Long = 0,
    val stopping: Boolean = false,
    val folderLabel: String? = null,
    val tokenSize: TokenSize = TokenSize.MEDIUM,
)

class StoryLabViewModel(application: Application) : AndroidViewModel(application) {
    private val models = ModelStore(application)
    private val generator: StoryGenerator = LocalStoryGenerator(models)
    private val mutableState = MutableStateFlow(StoryLabState(
        busy = true, modelKind = models.kind, folderLabel = models.folderLabel(), tokenSize = models.tokenSize(),
        status = "Checking saved model files…",
    ))
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private var nativePrepared = false

    fun selectedModelFile(uri: android.net.Uri, folder: Boolean) {
        if (folder) selectFolder(uri) else importModel(uri)
    }

    init { checkSavedModel() }

    fun changeTokenSize(size: TokenSize) {
        if (mutableState.value.busy) return
        models.saveTokenSize(size)
        mutableState.value = mutableState.value.copy(tokenSize = size)
    }

    fun changeModel(kind: ModelKind) {
        if (mutableState.value.busy || models.kind == kind) return
        models.selectKind(kind)
        mutableState.value = mutableState.value.copy(modelKind = kind, modelReady = false, draft = null)
        checkSavedModel()
    }

    fun checkSavedModel() {
        if (job?.isActive == true) return
        runModelSetup { models.reuseSavedModel() }
    }

    fun selectFolder(uri: android.net.Uri) {
        if (mutableState.value.busy) return
        runModelSetup { models.selectFolder(uri) }
    }

    private fun runModelSetup(operation: suspend () -> Any?) {
        mutableState.value = mutableState.value.copy(busy = true, status = "Checking model folder and verifying saved files…")
        job = viewModelScope.launch {
            try {
                operation()
                mutableState.value = mutableState.value.copy(status = when {
                    !models.isReady() -> "Choose a model folder in Settings, then download or pick a model."
                    !models.hasFolder() -> "Model ready on this phone. Choose a folder in Settings to keep a reusable copy."
                    else -> "Verified model ready. You can generate offline."
                })
            } catch (_: CancellationException) {
                mutableState.value = mutableState.value.copy(status = "Model check cancelled. Recheck the folder in Settings.")
            } catch (_: SecurityException) {
                mutableState.value = mutableState.value.copy(status = "Folder permission is unavailable. Choose the model folder again in Settings.")
            } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(status = e.message ?: "Could not check the saved model. Choose the folder again.")
            } finally {
                mutableState.value = mutableState.value.copy(busy = false, modelReady = models.isReady(), folderLabel = models.folderLabel())
            }
        }
    }

    fun clearDraft() { mutableState.value = mutableState.value.copy(draft = null) }
    fun refreshTokenSettings() { mutableState.value = mutableState.value.copy(tokenSize = models.tokenSize()) }
    fun ideaChanged(idea: String) {
        if (!mutableState.value.busy) mutableState.value = mutableState.value.copy(idea = idea.take(StoryPolicy.MAX_IDEA), draft = null)
    }

    fun downloadModel() {
        if (mutableState.value.busy || models.isReady()) return
        if (!models.hasFolder()) {
            mutableState.value = mutableState.value.copy(status = "Choose a reusable model folder in Settings first.")
            return
        }
        mutableState.value = mutableState.value.copy(
            busy = true, draft = null, downloadPercent = 0,
            status = "Downloading model (${models.kind.megabytes} MB)… Keep the app open. Cancel anytime.",
        )
        job = viewModelScope.launch {
            try {
                models.downloadModel { percent ->
                    withContext(Dispatchers.Main.immediate) {
                        mutableState.value = mutableState.value.copy(
                            downloadPercent = percent,
                            status = if (percent == 100) "Verifying and saving reusable model copy…" else "Downloading model: $percent% of ${models.kind.megabytes} MB",
                        )
                    }
                }
                mutableState.value = mutableState.value.copy(modelReady = true, status = "Model ready. Enter a story idea — generation works offline.")
            } catch (_: CancellationException) {
                mutableState.value = mutableState.value.copy(status = "Download cancelled. Tap Download model to retry.")
            } catch (_: java.io.IOException) {
                mutableState.value = mutableState.value.copy(status = if (models.isReady())
                    "Working model is ready, but the reusable folder copy failed. Free space or choose another folder in Settings."
                    else "Download failed. Check your connection and tap Download model to retry.")
            } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(status =
                    "${if (models.isReady()) "Working model is ready; reusable copy needs attention. " else ""}${e.message ?: "Model setup failed. Retry download."}")
            } finally {
                mutableState.value = mutableState.value.copy(busy = false, downloadPercent = null, modelReady = models.isReady())
            }
        }
    }

    fun importModel(uri: android.net.Uri) {
        if (mutableState.value.busy) return
        mutableState.value = mutableState.value.copy(busy = true, draft = null, status = "Importing and verifying model (${models.kind.megabytes} MB)…")
        job = viewModelScope.launch {
            try {
                models.importModel(uri)
                mutableState.value = mutableState.value.copy(modelReady = true, status = "Model verified. Enter a fictional story idea.")
            } catch (_: CancellationException) {
                mutableState.value = mutableState.value.copy(status = "Import cancelled.")
            } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(status = e.message ?: "Model import failed.")
            } finally {
                mutableState.value = mutableState.value.copy(busy = false, modelReady = models.isReady())
            }
        }
    }

    fun generate(guidance: StoryGuidance) {
        val current = mutableState.value
        if (current.busy || !current.modelReady) return
        if (!models.kind.supports(guidance.language)) {
            mutableState.value = current.copy(draft = null,
                status = "For Marathi, choose English & Marathi in Settings → Free story model, then download its model. Your English model is kept.")
            return
        }
        val issue = runCatching { guidance.checked() }.exceptionOrNull()?.message ?: StoryPolicy.validateIdea(current.idea)
        if (issue != null) { mutableState.value = current.copy(status = issue, draft = null); return }
        try {
            generator.prepare()
            nativePrepared = true
        } catch (_: LinkageError) {
            mutableState.value = current.copy(status = "Local runtime unavailable. This build needs an arm64 Android 16+ phone.")
            return
        } catch (e: Exception) {
            mutableState.value = current.copy(status = e.message ?: "The runtime is still stopping. Retry shortly.")
            return
        }
        mutableState.value = current.copy(busy = true, draft = null, generationSeconds = 0, stopping = false,
            generationProgress = GenerationProgress(GenerationStage.LOADING_MODEL, 0),
            status = "Generating locally… Keep this screen open. Cancel anytime.")
        job = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            val monitor = launch {
                while (isActive) {
                    val seconds = (SystemClock.elapsedRealtime() - started) / 1000
                    if (seconds >= 180 && !mutableState.value.stopping) {
                        generator.cancel()
                        mutableState.value = mutableState.value.copy(stopping = true,
                            status = "Three-minute limit reached. Stopping local generation…")
                    }
                    mutableState.value = mutableState.value.copy(generationSeconds = seconds,
                        generationProgress = generator.progress())
                    delay(500)
                }
            }
            try {
                val draft = generator.generate(current.idea, current.tokenSize.maxTokens, guidance)
                mutableState.value = mutableState.value.copy(
                    draft = draft,
                    status = if (draft.complete) "Story ready. Checking before saving to your bookshelf." else "Token limit reached. This unfinished story has not been added to the bookshelf. Try a shorter idea.",
                )
            } catch (_: CancellationException) {
                mutableState.value = mutableState.value.copy(status = "Cancelled. No story was saved.")
            } catch (e: Exception) {
                val timedOut = SystemClock.elapsedRealtime() - started >= 180000
                mutableState.value = mutableState.value.copy(status =
                    if (timedOut) "Generation exceeded three minutes. ${e.message ?: "The runtime stopped."}"
                    else e.message ?: "Local generation failed. Try again.")
            } finally {
                monitor.cancel()
                mutableState.value = mutableState.value.copy(busy = false, generationProgress = null, stopping = false)
            }
        }
    }

    fun cancel() {
        if (!mutableState.value.busy) return
        if (mutableState.value.generationProgress != null) {
            mutableState.value = mutableState.value.copy(stopping = true, status = "Stopping local generation…")
        }
        models.cancelDownload()
        if (nativePrepared) generator.cancel()
        job?.cancel()
    }

    override fun onCleared() {
        models.cancelDownload()
        if (nativePrepared) generator.cancel()
        generator.close()
        super.onCleared()
    }
}
