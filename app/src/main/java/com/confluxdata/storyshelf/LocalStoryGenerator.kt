package com.confluxdata.storyshelf

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal object NativeStory {
    init { System.loadLibrary("storyshelf") }
    external fun resetCancellation()
    external fun cancel()
    external fun progress(): IntArray
    external fun generate(path: ByteArray, system: ByteArray, idea: ByteArray): ByteArray
}

class LocalStoryGenerator(private val models: ModelStore) : StoryGenerator {
    override fun prepare() = NativeStory.resetCancellation()
    override fun cancel() = NativeStory.cancel()
    override fun progress(): GenerationProgress {
        val values = NativeStory.progress()
        return GenerationProgress(GenerationStage.entries[(values[0] - 1).coerceIn(0, 3)], values[1])
    }

    override suspend fun generate(idea: String): StoryDraft = withContext(Dispatchers.Default) {
        require(StoryPolicy.validateIdea(idea) == null) { "Invalid story idea." }
        check(models.isReady()) { "Import the verified story model first." }
        currentCoroutineContext().ensureActive()
        val started = SystemClock.elapsedRealtime()
        val result = NativeStory.generate(
            models.file.absolutePath.toByteArray(Charsets.UTF_8),
            StoryPolicy.SYSTEM.trimMargin().toByteArray(Charsets.UTF_8),
            idea.trim().toByteArray(Charsets.UTF_8),
        )
        currentCoroutineContext().ensureActive()
        check(result.isNotEmpty()) { "The model returned no story." }
        val text = result.copyOfRange(1, result.size).toString(Charsets.UTF_8).trim()
        val problem = StoryPolicy.validateDraft(text)
        check(problem == null) { problem ?: "Draft rejected." }
        StoryDraft(text, result[0] == 0.toByte(), SystemClock.elapsedRealtime() - started)
    }
}
