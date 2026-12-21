package com.confluxdata.storyshelf

import android.content.Context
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
    fun matches(size: Long, hash: String) = size == BYTES && hash == SHA256
}

class ModelStore(private val context: Context) {
    val file = File(context.noBackupFilesDir, "story-model.gguf")
    @Volatile private var activeConnection: HttpsURLConnection? = null
    fun isReady() = file.isFile && file.length() == ModelSpec.BYTES

    fun cancelDownload() { activeConnection?.disconnect() }

    suspend fun downloadModel(onProgress: suspend (Int) -> Unit) = withContext(Dispatchers.IO) {
        val connection = openDownload()
        try {
            connection.inputStream.use { source ->
                VerifiedModelWriter(file).install(source, onProgress)
            }
        } finally {
            connection.disconnect()
            activeConnection = null
        }
    }

    private suspend fun openDownload(): HttpsURLConnection {
        var url = URL(ModelDownloadPolicy.URL)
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
                        check(connection.contentLengthLong == -1L || connection.contentLengthLong == ModelSpec.BYTES) {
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
            VerifiedModelWriter(file).install(source)
        }
    }
}
