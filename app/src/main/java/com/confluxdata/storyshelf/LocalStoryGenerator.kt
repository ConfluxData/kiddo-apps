package com.confluxdata.storyshelf

import android.os.SystemClock
import android.os.Process
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors

internal object NativeStory {
    init { System.loadLibrary("storyshelf") }
    external fun resetCancellation()
    external fun cancel()
    external fun progress(): IntArray
    external fun generate(path: ByteArray, system: ByteArray, idea: ByteArray, maxTokens: Int): ByteArray
}

class LocalStoryGenerator(private val models: ModelStore, private val translations: MarathiTranslation) : StoryGenerator {
    @Volatile private var translationStage: GenerationStage? = null
    @Volatile private var translatedParts = 0 to 0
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
        val parts = if (translationStage == null) 0 to 0 else translatedParts
        return GenerationProgress(translationStage ?: GenerationStage.entries[(values[0] - 1).coerceIn(0, 3)], values[1], parts.first, parts.second)
    }

    override suspend fun generate(idea: String, maxTokens: Int, guidance: StoryGuidance): StoryDraft = withContext(dispatcher) {
        withTimeout(180_000) {
            try { create(idea, maxTokens, guidance) } finally { translationStage = null }
        }
    }

    private suspend fun create(idea: String, maxTokens: Int, guidance: StoryGuidance): StoryDraft {
        guidance.checked()
        require(TokenSize.isAllowed(maxTokens)) { "Choose a token size from Settings." }
        require(StoryPolicy.validateIdea(idea) == null) { "Invalid story idea." }
        check(models.isReady()) { "Import the verified story model first." }
        val marathi = guidance.language == StoryLanguage.MARATHI
        check(!marathi || (translations.enabled && translations.ready)) { "Enable and download the Marathi language pack in Settings first." }
        currentCoroutineContext().ensureActive()
        val started = SystemClock.elapsedRealtime()
        val englishGuidance = guidance.copy(language = StoryLanguage.ENGLISH)
        val englishIdea = if (marathi && idea.any { it in '\u0900'..'\u097F' }) {
            translationStage = GenerationStage.TRANSLATING_IDEA
            translations.translate(idea, toEnglish = true) { done, total -> translatedParts = done to total }
        } else idea
        require(StoryPolicy.validateIdea(englishIdea) == null) { "Use a shorter, gentle fictional idea. The translated idea must also pass the input check." }
        translationStage = null
        val result = NativeStory.generate(
            models.file.absolutePath.toByteArray(Charsets.UTF_8),
            StoryPolicy.promptFor(englishGuidance).toByteArray(Charsets.UTF_8),
            englishIdea.trim().toByteArray(Charsets.UTF_8), maxTokens,
        )
        currentCoroutineContext().ensureActive()
        val decoded = NativeStoryOutput.decode(result)
        val profile = ChildProfile(id = guidance.profileId, name = "Fictional profile", ageFrom = guidance.ageFrom, ageTo = guidance.ageTo)
        val englishProblem = PublicationPolicy.issue("Story", decoded.text, StorySource.GENERATED, decoded.complete, profile, StoryLanguage.ENGLISH)
        check(englishProblem == null) { englishProblem ?: "English draft rejected." }
        val text = if (marathi) {
            translationStage = GenerationStage.TRANSLATING_STORY
            translations.translate(decoded.text) { done, total -> translatedParts = done to total }
        } else decoded.text
        currentCoroutineContext().ensureActive()
        val problem = PublicationPolicy.issue("Story", text, StorySource.GENERATED, decoded.complete, profile, guidance.language)
        check(problem == null) { problem ?: "Draft rejected." }
        return StoryDraft(text, decoded.complete, SystemClock.elapsedRealtime() - started, guidance, machineTranslated = marathi)
    }
}
