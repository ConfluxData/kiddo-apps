package com.confluxdata.storyshelf

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object ModelSpec {
    const val BYTES = 491400032L
    const val SHA256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
    const val NAME = "Qwen2.5-0.5B-Instruct Q4_K_M"
    const val FILE_NAME = "qwen2.5-0.5b-instruct-q4_k_m.gguf"
    fun matches(size: Long, hash: String) = size == BYTES && hash == SHA256
}

class ModelStore(private val context: Context) {
    private val preferences = context.getSharedPreferences("model-library", Context.MODE_PRIVATE)
    var kind = ModelKind.fromSaved(preferences.getString("model-kind", null))
        private set
    val file get() = File(context.noBackupFilesDir, kind.cacheName)
    @Volatile private var verifiedReady = false
    @Volatile private var activeConnection: HttpsURLConnection? = null
    fun isReady() = verifiedReady && file.isFile && file.length() == kind.bytes
    fun selectKind(value: ModelKind) {
        verifiedReady = false
        kind = value
        preferences.edit().putString("model-kind", value.name).apply()
    }
    fun folderLabel(): String? = preferences.getString("folder-label", null)
    fun hasFolder() = preferences.getString("folder-uri", null) != null
    fun tokenSize() = TokenSize.fromSaved(preferences.getString("token-size", null))
    fun saveTokenSize(size: TokenSize) { preferences.edit().putString("token-size", size.name).apply() }
    private fun archive(): SharedModelFolder? = preferences.getString("folder-uri", null)?.let {
        SharedModelFolder(context.contentResolver, Uri.parse(it), kind)
    }

    suspend fun selectFolder(uri: Uri) = withContext(Dispatchers.IO) {
        check(uri.authority == "com.android.externalstorage.documents") { "Choose a folder on this phone, such as Documents/StoryShelfModels, rather than a cloud folder." }
        context.contentResolver.takePersistableUriPermission(uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val selected = SharedModelFolder(context.contentResolver, uri, kind)
        val label = selected.label()
        check(preferences.edit().putString("folder-uri", uri.toString()).putString("folder-label", label).commit()) {
            "Could not remember the model folder. Please select it again."
        }
        reuseSavedModel()
    }

    suspend fun reuseSavedModel(): Boolean = withContext(Dispatchers.IO) {
        try {
            verifiedReady = ModelRecovery(file, archive(), kind.bytes, kind.sha256).recover()
            verifiedReady
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) {
                verifiedReady = file.isFile && file.inputStream().use { verifiesModel(it, kind.bytes, kind.sha256) }
            }
            throw e
        }
    }

    fun cancelDownload() { activeConnection?.disconnect() }

    suspend fun downloadModel(onProgress: suspend (Int) -> Unit) = withContext(Dispatchers.IO) {
        check(hasFolder()) { "Choose a reusable model folder in Settings first." }
        if (reuseSavedModel()) return@withContext
        check(context.noBackupFilesDir.usableSpace > kind.bytes * 2 + 64L * 1024 * 1024) {
            "Leave about 1.2 GB free for the reusable model and its working copy."
        }
        val connection = openDownload()
        try {
            connection.inputStream.use { source ->
                VerifiedModelWriter(file, kind.bytes, kind.sha256).install(source, onProgress)
            }
            verifiedReady = true
            archive()?.saveModel(file)
        } finally {
            connection.disconnect()
            activeConnection = null
        }
    }

    private suspend fun openDownload(): HttpsURLConnection {
        var url = URL(kind.url)
        repeat(5) {
            currentCoroutineContext().ensureActive()
            check(ModelDownloadPolicy.allows(url.toURI())) { "The model source redirected to an unsupported address. Use file import instead." }
            val connection = url.openConnection() as HttpsURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.useCaches = false
            connection.setRequestProperty("Accept-Encoding", "identity")
            activeConnection = connection
            try {
                currentCoroutineContext().ensureActive()
                when (connection.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        val location = checkNotNull(connection.getHeaderField("Location")) { "The model source returned an invalid redirect. Retry setup." }
                        url = URL(url, location)
                        connection.disconnect()
                        activeConnection = null
                    }
                    200 -> {
                        check(connection.contentLengthLong == -1L || connection.contentLengthLong == kind.bytes) {
                            "The model source returned an unexpected file size. Retry setup."
                        }
                        return connection
                    }
                    else -> error("Model download unavailable (HTTP ${connection.responseCode}). Check your connection and retry.")
                }
            } catch (e: Exception) {
                connection.disconnect()
                activeConnection = null
                throw e
            }
        }
        error("Too many redirects from the model source. Use file import instead.")
    }

    suspend fun importModel(uri: Uri) = withContext(Dispatchers.IO) {
        // Remove a partial file left by the earlier import-only APK, if present.
        File(context.noBackupFilesDir, "story-model.importing").delete()
        val input = checkNotNull(context.contentResolver.openInputStream(uri)) { "Could not open that model file." }
        input.use { source ->
            VerifiedModelWriter(file, kind.bytes, kind.sha256).install(source)
        }
        verifiedReady = true
        archive()?.saveModel(file)
    }
}
