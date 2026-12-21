package com.confluxdata.storyshelf

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

/** Installs only a complete, verified file; failures preserve the previous model. */
class VerifiedModelWriter(
    private val target: File,
    private val expectedBytes: Long = ModelSpec.BYTES,
    private val expectedHash: String = ModelSpec.SHA256,
) {
    suspend fun install(input: InputStream, onProgress: suspend (Int) -> Unit = {}) {
        val temp = File(target.parentFile, "${target.name}.partial")
        temp.delete() // Reclaim an interrupted attempt before checking space for retry.
        try {
            check(target.parentFile!!.usableSpace > expectedBytes + 64L * 1024 * 1024) {
                "Not enough free space. Leave at least 600 MB available for model setup."
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            var lastPercent = -1
            FileOutputStream(temp).use { fileOutput ->
                fileOutput.buffered().use { output ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n == -1) break
                        total += n
                        check(total <= expectedBytes) { "Wrong model: this file is too large. Retry setup." }
                        digest.update(buffer, 0, n)
                        output.write(buffer, 0, n)
                        val percent = (total * 100 / expectedBytes).toInt()
                        if (percent != lastPercent) {
                            onProgress(percent)
                            lastPercent = percent
                        }
                    }
                    output.flush()
                    fileOutput.fd.sync()
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            check(total == expectedBytes && hash == expectedHash) {
                "Model verification failed. The file is incomplete or damaged; retry setup."
            }
            currentCoroutineContext().ensureActive()
            check(temp.renameTo(target)) { "Could not finish model setup. Free space and retry." }
        } finally {
            temp.delete()
        }
    }
}
