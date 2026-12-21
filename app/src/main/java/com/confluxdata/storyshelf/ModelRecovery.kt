package com.confluxdata.storyshelf

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

interface ModelArchive {
    fun openModel(): InputStream?
    suspend fun saveModel(file: File)
}

suspend fun verifiesModel(
    input: InputStream, expectedBytes: Long = ModelSpec.BYTES, expectedHash: String = ModelSpec.SHA256,
): Boolean {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(128 * 1024)
    var bytes = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        bytes += count
        if (bytes > expectedBytes) return false
        digest.update(buffer, 0, count)
    }
    return bytes == expectedBytes && digest.digest().joinToString("") { "%02x".format(it) } == expectedHash
}

/** Startup recovery performs local file operations only; it never starts a download. */
class ModelRecovery(
    private val cache: File, private val archive: ModelArchive?,
    private val expectedBytes: Long = ModelSpec.BYTES, private val expectedHash: String = ModelSpec.SHA256,
) {
    suspend fun recover(): Boolean {
        val cacheReady = cache.isFile && cache.length() == expectedBytes &&
            cache.inputStream().use { verifiesModel(it, expectedBytes, expectedHash) }
        val saved = archive?.openModel()
        if (saved != null) {
            saved.use { source ->
                if (cacheReady) {
                    check(verifiesModel(source, expectedBytes, expectedHash)) {
                        "The model in the selected folder is damaged or unsupported. Pick another folder; your verified working copy is still available."
                    }
                } else {
                    VerifiedModelWriter(cache, expectedBytes, expectedHash).install(source)
                }
            }
            return true
        }
        if (cacheReady) {
            archive?.saveModel(cache)
            return true
        }
        return false
    }
}
