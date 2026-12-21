package com.confluxdata.storyshelf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StoryLabState(
    val parentConfirmed: Boolean = false,
    val idea: String = "A small dragon and a squirrel learn to share a moonlit garden",
    val modelReady: Boolean = false,
    val busy: Boolean = false,
    val status: String = "Import the story model to begin.",
    val draft: StoryDraft? = null,
)

class StoryLabViewModel(application: Application) : AndroidViewModel(application) {
    private val models = ModelStore(application)
    private val generator: StoryGenerator = LocalStoryGenerator(models)
    private val mutableState = MutableStateFlow(StoryLabState(modelReady = models.isReady()))
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private var nativePrepared = false

    fun confirmParent() { mutableState.value = mutableState.value.copy(parentConfirmed = true) }
    fun ideaChanged(idea: String) {
        if (!mutableState.value.busy) mutableState.value = mutableState.value.copy(idea = idea.take(StoryPolicy.MAX_IDEA), draft = null)
    }

    fun importModel(uri: android.net.Uri) {
        if (mutableState.value.busy || !mutableState.value.parentConfirmed) return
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

    fun generate() {
        val current = mutableState.value
        if (current.busy || !current.parentConfirmed || !current.modelReady) return
        val issue = StoryPolicy.validateIdea(current.idea)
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
        mutableState.value = current.copy(busy = true, draft = null, status = "Generating locally… Keep this screen open. Cancel anytime.")
        job = viewModelScope.launch {
            try {
                val draft = generator.generate(current.idea)
                mutableState.value = mutableState.value.copy(
                    draft = draft,
                    status = if (draft.complete) "Draft ready — parent review required." else "Token limit reached — unfinished draft. Try a shorter idea.",
                )
            } catch (_: CancellationException) {
                mutableState.value = mutableState.value.copy(status = "Cancelled. No story was saved.")
            } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(status = e.message ?: "Local generation failed. Try again.")
            } finally {
                mutableState.value = mutableState.value.copy(busy = false)
            }
        }
    }

    fun cancel() {
        if (!mutableState.value.busy) return
        if (nativePrepared) generator.cancel()
        job?.cancel()
    }

    override fun onCleared() {
        if (nativePrepared) generator.cancel()
        super.onCleared()
    }
}
