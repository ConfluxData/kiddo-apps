package com.confluxdata.storyshelf

import android.os.SystemClock
import android.os.Process
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

internal object NativeStory {
    init { System.loadLibrary("storyshelf") }
    external fun resetCancellation()
    external fun cancel()
    external fun progress(): IntArray
    external fun generate(path: ByteArray, system: ByteArray, idea: ByteArray, maxTokens: Int): ByteArray
}

class LocalStoryGenerator(private val models: ModelStore) : StoryGenerator {
    private val dispatcher = Executors.newSingleThreadExecutor { task ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }, "StoryShelf inference")
    }.asCoroutineDispatcher()
    override fun close() = dispatcher.close()
    override fun prepare() = NativeStory.resetCancellation()
    override fun cancel() = NativeStory.cancel()
    override fun progress(): GenerationProgress {
        val values = NativeStory.progress()
        return GenerationProgress(GenerationStage.entries[(values[0] - 1).coerceIn(0, 3)], values[1])
    }

    override suspend fun generate(idea: String, maxTokens: Int, guidance: StoryGuidance): StoryDraft = withContext(dispatcher) {
        guidance.checked()
        require(TokenSize.isAllowed(maxTokens)) { "Choose a token size from Settings." }
        require(StoryPolicy.validateIdea(idea) == null) { "Invalid story idea." }
        check(models.isReady()) { "Import the verified story model first." }
        check(models.kind.supports(guidance.language)) { "Choose the English & Marathi model in Settings for Marathi generation." }
        currentCoroutineContext().ensureActive()
        val started = SystemClock.elapsedRealtime()
        val result = NativeStory.generate(
            models.file.absolutePath.toByteArray(Charsets.UTF_8),
            StoryPolicy.promptFor(guidance).toByteArray(Charsets.UTF_8),
            StoryPolicy.ideaFor(idea, guidance).toByteArray(Charsets.UTF_8), maxTokens,
        )
        currentCoroutineContext().ensureActive()
        check(result.isNotEmpty()) { "The model returned no story." }
        val text = result.copyOfRange(1, result.size).toString(Charsets.UTF_8).trim()
        val problem = PublicationPolicy.issue("Story", text, StorySource.GENERATED, true,
            ChildProfile(id = guidance.profileId, name = "Fictional profile", ageFrom = guidance.ageFrom, ageTo = guidance.ageTo), guidance.language)
        check(problem == null) { problem ?: "Draft rejected." }
        StoryDraft(text, result[0] == 0.toByte(), SystemClock.elapsedRealtime() - started, guidance)
    }
}
