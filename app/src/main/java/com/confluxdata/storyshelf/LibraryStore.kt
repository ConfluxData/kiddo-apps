package com.confluxdata.storyshelf

import android.content.Context
import android.util.AtomicFile
import java.io.File

/** One bounded, versioned atomic document for this local slice; never an interchange/import format. */
class LibraryStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "family-library-v1.json"))
    fun read(): FamilyLibrary = synchronized(access) {
        val bytes = try { file.openRead().use { input ->
            val data = input.readNBytes(MAX_BYTES + 1)
            require(data.size <= MAX_BYTES) { "Library is too large to open safely." }; data
        } } catch (e: java.io.FileNotFoundException) {
            if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) throw e
            return@synchronized FamilyLibrary()
        }
        LibraryCodec.decode(bytes)
    }
    fun write(library: FamilyLibrary) = synchronized(access) {
        val bytes = LibraryCodec.encode(library)
        require(bytes.size <= MAX_BYTES) { "Library is full. Remove an old story before saving another." }
        val output = file.startWrite()
        try { output.write(bytes); file.finishWrite(output) }
        catch (e: Exception) { file.failWrite(output); throw e }
    }
    companion object {
        private const val MAX_BYTES = 16 * 1024 * 1024
        // AtomicFile has no locking. All app components use the default process;
        // separate store instances must not read/recover while another commits.
        private val access = Any()
    }
}
