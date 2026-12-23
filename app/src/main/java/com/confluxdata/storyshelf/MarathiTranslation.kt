package com.confluxdata.storyshelf

import android.content.Context
import com.google.mlkit.common.MlKit
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** Explicitly provisioned on-device translation, separate from Drive and model API credits. */
class MarathiTranslation(context: Context) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("marathi-translation", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    val enabled get() = preferences.getBoolean("enabled", false)
    @Volatile var ready = false
        private set
    private fun initialize() = synchronized(initLock) {
        if (!initialized) { MlKit.initialize(app); initialized = true }
    }
    private fun model() = TranslateRemoteModel.Builder(TranslateLanguage.MARATHI).build()
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        ready = if (!enabled) false else {
            initialize()
            withTimeout(30_000) { RemoteModelManager.getInstance().isModelDownloaded(model()).await() }
        }
        ready
    }
    suspend fun enableAndDownload() = withContext(Dispatchers.IO) {
        check(preferences.edit().putBoolean("enabled", true).commit()) { "Could not save the translation setting." }
        initialize()
        // This is the only download call. SDK-managed requests may continue in background.
        withTimeout(300_000) { RemoteModelManager.getInstance().download(model(),
            DownloadConditions.Builder().requireWifi().build()).await() }
        check(refresh()) { "The Marathi language pack is not ready. Check it again in Settings." }
    }
    fun disable() { preferences.edit().putBoolean("enabled", false).apply(); ready = false }

    suspend fun translate(text: String, toEnglish: Boolean = false, progress: (Int, Int) -> Unit = { _, _ -> }): String = withContext(Dispatchers.Default) {
        mutex.withLock {
            check(refresh()) { "Enable and download the Marathi language pack in Settings first." }
            val client = Translation.getClient(TranslatorOptions.Builder()
                .setSourceLanguage(if (toEnglish) TranslateLanguage.MARATHI else TranslateLanguage.ENGLISH)
                .setTargetLanguage(if (toEnglish) TranslateLanguage.ENGLISH else TranslateLanguage.MARATHI).build())
            try {
                val output = StringBuilder()
                val chunks = TranslationChunks.split(text)
                progress(0, chunks.size)
                for ((index, chunk) in chunks.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    val translated = withTimeoutOrNull(45_000) { client.translate(chunk).await() }
                        ?: error("On-device translation took more than 45 seconds for one section. No story was saved. Try a shorter story.")
                    check(translated.isNotBlank() && '\uFFFD' !in translated) { "The language pack returned unusable text. No story was saved." }
                    if (output.isNotEmpty()) output.append('\n')
                    output.append(translated)
                    check(output.length <= 100_000) { "The translated story is too long. Choose a shorter story." }
                    progress(index + 1, chunks.size)
                }
                output.toString()
            } finally { client.close() }
        }
    }
    companion object {
        private val initLock = Any()
        @Volatile private var initialized = false
    }
}
