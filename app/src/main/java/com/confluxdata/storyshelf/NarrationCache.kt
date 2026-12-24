package com.confluxdata.storyshelf

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.AtomicFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class CachedNarration(val key: String, val storyId: String, val revision: Int, val voice: String,
    val durations: List<Long>, val directory: File) {
    fun file(index: Int) = File(directory, "$index.wav")
    val durationMs get() = durations.sum()
}
class NarrationCache(private val context: Context) {
    companion object { private val renderLock = Mutex() }
    private val root = File(context.cacheDir, "narration-v1").apply { mkdirs() }
    fun read(key: String): CachedNarration? = runCatching {
        require(key.matches(Regex("[a-f0-9]{64}")))
        val dir = File(root, key)
        val manifest = File(dir, "manifest.json")
        require(manifest.length() in 1..64_000)
        val json = JSONObject(manifest.readText())
        require(json.getInt("schema") == 1 && json.getString("key") == key)
        val durations = json.getJSONArray("durations")
        require(durations.length() in 1..1100)
        CachedNarration(key, json.getString("story"), json.getInt("revision"), json.getString("voice"),
            (0 until durations.length()).map { durations.getLong(it).also { n -> require(n > 0) } }, dir).also { cache ->
            cache.durations.indices.forEach { require(cache.file(it).length() in 44..32_000_000) }
        }
    }.getOrNull()
    fun clear() { root.listFiles()?.forEach { check(it.deleteRecursively()) { "Some cached audio couldn't be removed." } } }
    fun prune(library: FamilyLibrary) {
        val approved = library.stories.filter { it.approved && it.complete }.associateBy { it.id }
        root.listFiles()?.filter { it.name.matches(Regex("[a-f0-9]{64}")) }?.forEach { dir ->
            val audio = read(dir.name)
            if (audio == null || approved[audio.storyId]?.revision != audio.revision)
                check(dir.deleteRecursively()) { "Some obsolete audio couldn't be removed." }
        }
        val queues = (approved.keys + library.groups.map { it.id }).toSet()
        val prefs = context.getSharedPreferences("listening-progress", Context.MODE_PRIVATE)
        val edit = prefs.edit()
        prefs.all.keys.forEach { key ->
            if (key.substringBefore('/') !in queues) edit.remove(key)
        }
        check(edit.commit()) { "Old listening progress couldn't be removed." }
    }

    suspend fun render(stories: List<SavedStory>, progress: suspend (String) -> Unit,
        storyReady: suspend (CachedNarration, Int) -> Unit = { _, _ -> }): List<CachedNarration> = withContext(Dispatchers.IO) {
        renderLock.withLock {
        require(stories.isNotEmpty() && stories.size <= 30 && stories.all { it.approved && it.complete })
        root.listFiles()?.filter { it.name.startsWith("building-") }?.forEach { it.deleteRecursively() }
        val ready = CompletableDeferred<Int>()
        val tts = withContext(Dispatchers.Main) { TextToSpeech(context) { ready.complete(it) } }
        val awaiting = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
        try {
            require(withTimeout(15_000) { ready.await() } == TextToSpeech.SUCCESS) { "No text-to-speech engine is ready. Check Android speech settings." }
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) { utteranceId?.let { awaiting.remove(it)?.complete(Unit) } }
                @Deprecated("Engine compatibility callback")
                override fun onError(utteranceId: String?) { utteranceId?.let { awaiting.remove(it)?.completeExceptionally(IllegalStateException("The offline voice could not create this section.")) } }
                override fun onError(utteranceId: String?, errorCode: Int) = onError(utteranceId)
                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    utteranceId?.let { awaiting.remove(it)?.completeExceptionally(IllegalStateException("The offline voice stopped. Tap Narrate to retry.")) }
                }
            })
            val voices = stories.map { it.language }.distinct().associateWith { language ->
                tts.voices.orEmpty().filter { v -> AudioPolicy.eligible(v.locale.language,
                    v.isNetworkConnectionRequired, v.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED), language.tag) }
                    .sortedWith(compareByDescending<android.speech.tts.Voice> { it.locale.country == "IN" }
                        .thenByDescending { it.quality }.thenBy { it.name }).firstOrNull()
                    ?: error("No installed offline ${language.label} voice was found. Add one in Android speech settings, then retry. You can still read the story.")
            }
            require(tts.setSpeechRate(1f) == TextToSpeech.SUCCESS && tts.setPitch(1f) == TextToSpeech.SUCCESS) { "The offline voice could not use the standard reading settings." }
            val engine = tts.defaultEngine ?: error("No speech engine selected.")
            val version = context.packageManager.getPackageInfo(engine, 0).longVersionCode
            val results = mutableListOf<CachedNarration>()
            withTimeout(300_000) {
                stories.forEachIndexed { storyIndex, story ->
                    currentCoroutineContext().ensureActive()
                    val voice = voices.getValue(story.language)
                    require(tts.setVoice(voice) == TextToSpeech.SUCCESS && tts.voice?.name == voice.name) { "The installed offline voice could not be selected." }
                    val key = AudioPolicy.key(story, engine, version, voice.name)
                    val cached = read(key)
                    if (cached != null) { results += cached; progress("Reusing audio · story ${storyIndex + 1} of ${stories.size}") }
                    else {
                        require(story.text.length <= 100_000) { "This story is too long for the current narration renderer. Reading is still available." }
                        val dir = File(root, "building-${UUID.randomUUID()}").apply { check(mkdirs()) }
                        try {
                            val parts = AudioPolicy.chunks(story.title + "\n" + story.text, minOf(1000, TextToSpeech.getMaxSpeechInputLength() - 1))
                            val durations = mutableListOf<Long>()
                            parts.forEachIndexed { index, part ->
                                currentCoroutineContext().ensureActive()
                                check(root.usableSpace > 20_000_000) { "Not enough free space for narration. Free space or clear cached audio." }
                                check(root.walkTopDown().filter { it.isFile }.sumOf { it.length() } < 256_000_000) { "Audio cache is full. Clear cached narration in Settings." }
                                progress("Creating offline audio · story ${storyIndex + 1}/${stories.size} · section ${index + 1}/${parts.size}")
                                check(tts.voice?.name == voice.name && tts.voice?.isNetworkConnectionRequired == false) { "Offline voice changed. Please retry." }
                                val file = File(dir, "$index.wav")
                                val id = UUID.randomUUID().toString()
                                val done = CompletableDeferred<Unit>()
                                awaiting[id] = done
                                @Suppress("DEPRECATION")
                                val params = Bundle().apply { putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true") }
                                check(tts.synthesizeToFile(part, params, file, id) == TextToSpeech.SUCCESS) { "Offline speech synthesis could not start." }
                                withTimeout(60_000) { done.await() }
                                require(file.length() in 44..32_000_000) { "The voice produced an invalid audio file." }
                                val retriever = MediaMetadataRetriever()
                                val duration = try { retriever.setDataSource(file.path)
                                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
                                } finally { retriever.release() }
                                require(duration > 0) { "The voice produced unreadable audio. Please retry." }
                                durations += duration
                            }
                            currentCoroutineContext().ensureActive()
                            val json = JSONObject().put("schema", 1).put("key", key).put("story", story.id)
                                .put("revision", story.revision).put("voice", voice.name).put("durations", JSONArray(durations))
                            val manifest = AtomicFile(File(dir, "manifest.json"))
                            val stream = manifest.startWrite()
                            try { stream.write(json.toString().toByteArray()); manifest.finishWrite(stream) }
                            catch (e: Exception) { manifest.failWrite(stream); throw e }
                            val target = File(root, key)
                            if (target.exists()) check(target.deleteRecursively())
                            check(dir.renameTo(target)) { "Could not save narration. Please retry." }
                            results += read(key) ?: error("Saved audio needs to be recreated.")
                        } finally { dir.deleteRecursively() }
                    }
                    currentCoroutineContext().ensureActive()
                    storyReady(results.last(), storyIndex)
                }
            }
            results
        } finally {
            awaiting.values.forEach { it.cancel() }; awaiting.clear()
            tts.stop(); tts.shutdown()
        }
        }
    }
}
