package com.confluxdata.storyshelf

import android.content.Context
import android.util.AtomicFile
import java.io.File

/** Durable restore journal and one undo snapshot. Credentials and model grants never enter these files. */
class LocalSnapshotStore(private val context: Context) {
    private val previous = AtomicFile(File(context.filesDir, "before-drive-restore.json"))
    private val pending = AtomicFile(File(context.filesDir, "pending-drive-restore.json"))
    fun capture(library: FamilyLibrary): DriveSnapshot {
        val prefs = context.getSharedPreferences("listening-progress", Context.MODE_PRIVATE)
        val resumes = (library.stories.map { it.id } + library.groups.map { it.id }).mapNotNull { queue ->
            val legacy = prefs.getString("$queue/item", null)?.split('/')
            val entry = prefs.getString("$queue/entry", null) ?: legacy?.getOrNull(2) ?: return@mapNotNull null
            val part = if (prefs.contains("$queue/part")) prefs.getInt("$queue/part", 0) else legacy?.getOrNull(1)?.toIntOrNull() ?: 0
            ListeningResume(queue, entry, part, prefs.getLong("$queue/position", 0)).takeIf { DriveSnapshotCodec.validResume(library, it) }
        }
        return DriveSnapshot(library, ModelStore(context).tokenSize(), resumes)
    }
    fun prepare(old: DriveSnapshot, next: DriveSnapshot) {
        write(previous, DriveSnapshotCodec.encode(old))
        write(pending, DriveSnapshotCodec.encode(next))
    }
    fun hasUndo() = previous.baseFile.exists()
    fun undo(): DriveSnapshot = previous.openRead().use { DriveSnapshotCodec.decode(it.readNBytes(DriveSnapshotCodec.MAX_BYTES + 1)) }
    fun hasPending() = pending.baseFile.exists() || File(pending.baseFile.path + ".bak").exists()
    fun recover(library: LibraryStore) {
        if (!hasPending()) return
        val next = pending.openRead().use { DriveSnapshotCodec.decode(it.readNBytes(DriveSnapshotCodec.MAX_BYTES + 1)) }
        library.write(next.library)
        applySettings(next)
        pending.delete()
        check(!hasPending()) { "Free storage to finish restoring your library." }
    }
    private fun applySettings(snapshot: DriveSnapshot) {
        check(context.getSharedPreferences("model-library", Context.MODE_PRIVATE).edit()
            .putString("token-size", snapshot.tokens.name).commit()) { "Could not restore token settings." }
        val edit = context.getSharedPreferences("listening-progress", Context.MODE_PRIVATE).edit().clear()
        snapshot.listening.forEach { r -> edit.putString("${r.queue}/entry", r.entry)
            .putInt("${r.queue}/part", r.part).putLong("${r.queue}/position", r.positionMs) }
        check(edit.commit()) { "Could not restore listening progress." }
    }
    private fun write(file: AtomicFile, bytes: ByteArray) {
        val stream = file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch (e: Exception) { file.failWrite(stream); throw e }
    }
}
