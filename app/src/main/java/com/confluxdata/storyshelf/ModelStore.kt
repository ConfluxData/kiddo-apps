package com.confluxdata.storyshelf

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

object ModelSpec {
    const val BYTES = 491400032L
    const val SHA256 = "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
    const val NAME = "Qwen2.5-0.5B-Instruct Q4_K_M"
    fun matches(size: Long, hash: String) = size == BYTES && hash == SHA256
}

class ModelStore(private val context: Context) {
    val file = File(context.noBackupFilesDir, "story-model.gguf")
    fun isReady() = file.isFile && file.length() == ModelSpec.BYTES

    suspend fun importModel(uri: Uri) = withContext(Dispatchers.IO) {
        val temp = File(context.noBackupFilesDir, "story-model.importing")
        // Reclaim an interrupted import before checking free space for a retry.
        temp.delete()
        check(context.noBackupFilesDir.usableSpace > ModelSpec.BYTES + 64L * 1024 * 1024) {
            "Not enough free space. Leave at least 600 MB available for model import."
        }
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            val input = checkNotNull(context.contentResolver.openInputStream(uri)) { "Could not open that model file." }
            input.use { source ->
                temp.outputStream().buffered().use { target ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = source.read(buffer)
                        if (n == -1) break
                        total += n
                        check(total <= ModelSpec.BYTES) { "Wrong model: this file is too large." }
                        digest.update(buffer, 0, n)
                        target.write(buffer, 0, n)
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            check(ModelSpec.matches(total, hash)) { "Wrong or damaged model. Download the exact Q4_K_M file linked in the setup guide." }
            currentCoroutineContext().ensureActive()
            check(temp.renameTo(file)) { "Could not finish model import. Free space and retry." }
        } finally {
            temp.delete()
        }
    }
}
