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
    val translationEnabled: Boolean = false,
    val translationReady: Boolean = false,
    val translationBusy: Boolean = false,
    val translationStatus: String = "Marathi translation is optional and off until enabled here.",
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
    private val translations = MarathiTranslation(application)
    private val generator: StoryGenerator = LocalStoryGenerator(models, translations)
    private val mutableState = MutableStateFlow(StoryLabState(
        busy = true, translationEnabled = translations.enabled,
        folderLabel = models.folderLabel(), tokenSize = models.tokenSize(),
        status = "Checking saved model files…",
    ))
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private var nativePrepared = false
    private var translationJob: Job? = null

    fun selectedModelFile(uri: android.net.Uri, folder: Boolean) {
        if (folder) selectFolder(uri) else importModel(uri)
    }

    init { checkSavedModel(); checkTranslation() }

    fun checkTranslation() = translationSetup(download = false)
    fun downloadTranslation() = translationSetup(download = true)
    fun disableTranslation() {
        if (mutableState.value.busy || mutableState.value.translationBusy) return
        translations.disable()
        mutableState.value = mutableState.value.copy(translationEnabled = false, translationReady = false,
            translationStatus = "Marathi translation is off. Its downloaded pack is kept for reuse.")
    }
    private fun translationSetup(download: Boolean) {
        if (translationJob?.isActive == true || (download && mutableState.value.busy)) return
        mutableState.value = mutableState.value.copy(translationBusy = true,
            translationStatus = if (download) "Google is downloading the Marathi pack on Wi-Fi. Its SDK may continue this request in the background." else "Checking the Marathi language pack…")
        translationJob = viewModelScope.launch {
            try {
                if (download) translations.enableAndDownload() else translations.refresh()
                mutableState.value = mutableState.value.copy(translationStatus = if (translations.ready)
                    "Marathi pack ready. English drafting and translation work on this phone." else "Enable and download the Marathi pack to generate in Marathi.")
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                mutableState.value = mutableState.value.copy(translationStatus = "The download/check has not finished. Google may still be downloading. Connect to Wi-Fi and tap Check Marathi pack.")
            } catch (_: CancellationException) { throw CancellationException() }
            catch (e: Exception) {
                mutableState.value = mutableState.value.copy(translationStatus = "Marathi pack unavailable. Connect to Wi-Fi and retry setup. ${e.message.orEmpty().take(180)}")
            } finally {
                mutableState.value = mutableState.value.copy(translationBusy = false,
                    translationEnabled = translations.enabled, translationReady = translations.ready)
            }
        }
    }

    fun changeTokenSize(size: TokenSize) {
        if (mutableState.value.busy) return
        models.saveTokenSize(size)
        mutableState.value = mutableState.value.copy(tokenSize = size)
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
            status = "Downloading model (491 MB)… Keep the app open. Cancel anytime.",
        )
        job = viewModelScope.launch {
            try {
                models.downloadModel { percent ->
                    withContext(Dispatchers.Main.immediate) {
                        mutableState.value = mutableState.value.copy(
                            downloadPercent = percent,
                            status = if (percent == 100) "Verifying and saving reusable model copy…" else "Downloading model: $percent% of 491 MB",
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
        mutableState.value = mutableState.value.copy(busy = true, draft = null, status = "Importing and verifying model (491 MB)…")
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
        if (guidance.language == StoryLanguage.MARATHI && !translations.ready) {
            mutableState.value = current.copy(draft = null,
                status = "For Marathi, enable and download the language pack in Settings → Free story model.")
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
            status = if (guidance.language == StoryLanguage.MARATHI) "Writing an English draft, then translating on this phone… Cancel anytime."
                else "Generating locally… Keep this screen open. Cancel anytime.")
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
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                mutableState.value = mutableState.value.copy(status = "Generation/translation reached the three-minute limit. Choose a shorter story.")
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
