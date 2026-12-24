package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

data class ListeningResume(val queue: String, val entry: String, val part: Int, val positionMs: Long)
data class DriveSnapshot(val library: FamilyLibrary, val tokens: TokenSize,
    val listening: List<ListeningResume> = emptyList())

/** Explicit allowlist: no credentials, folder grants, paths, model binaries or audio. */
object DriveSnapshotCodec {
    const val MAX_BYTES = 17 * 1024 * 1024
    fun encode(snapshot: DriveSnapshot): ByteArray {
        snapshot.library.checked()
        val rows = JSONArray()
        snapshot.listening.sortedBy { it.queue }.forEach { r ->
            require(validResume(snapshot.library, r)) { "Invalid listening progress." }
            rows.put(JSONObject().put("queue", r.queue).put("entry", r.entry).put("part", r.part).put("positionMs", r.positionMs))
        }
        val bytes = JSONObject().put("snapshotSchema", 1)
            .put("library", JSONObject(String(LibraryCodec.encode(snapshot.library), Charsets.UTF_8)))
            .put("tokenSize", snapshot.tokens.name).put("listening", rows).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "The library is too large for a Drive snapshot." }
        return bytes
    }
    fun decode(bytes: ByteArray): DriveSnapshot {
        require(bytes.size in 1..MAX_BYTES) { "Drive snapshot size is invalid." }
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        require(root.getInt("snapshotSchema") == 1) { "This backup needs a newer BookBunny version." }
        val library = LibraryCodec.decode(root.getJSONObject("library").toString().toByteArray(Charsets.UTF_8))
        val ids = library.profiles.map { it.id } + library.stories.map { it.id } + library.groups.flatMap { g -> listOf(g.id) + g.entries.map { it.id } }
        require(ids.all { runCatching { UUID.fromString(it).toString() == it }.getOrDefault(false) }) { "The backup has invalid identifiers." }
        val tokens = TokenSize.entries.firstOrNull { it.name == root.getString("tokenSize") }
            ?: error("The backup has an unknown token setting.")
        val rows = root.getJSONArray("listening")
        require(rows.length() <= library.stories.size + library.groups.size)
        val resumes = (0 until rows.length()).map { i -> rows.getJSONObject(i).let {
            ListeningResume(it.getString("queue"), it.getString("entry"), it.getInt("part"), it.getLong("positionMs"))
        } }
        require(resumes.map { it.queue }.distinct().size == resumes.size && resumes.all { validResume(library, it) }) { "The backup has invalid listening progress." }
        return DriveSnapshot(library, tokens, resumes)
    }
    fun fingerprint(snapshot: DriveSnapshot): String = MessageDigest.getInstance("SHA-256")
        .digest(encode(snapshot)).joinToString("") { "%02x".format(it) }
    fun validResume(library: FamilyLibrary, r: ListeningResume): Boolean = r.part in 0..1099 && r.positionMs in 0..86_400_000 &&
        (library.stories.any { it.id == r.queue && it.id == r.entry } ||
            library.groups.any { it.id == r.queue && it.entries.any { e -> e.id == r.entry } })
    fun forRestore(remote: DriveSnapshot, local: FamilyLibrary): DriveSnapshot {
        val previous = local.stories.associateBy { it.id }
        val checked = remote.library.copy(stories = remote.library.stories.map { story ->
            val profile = remote.library.profiles.first { it.id == story.profileId }
            val allowed = story.approved && BundledCatalog.eligible(story, profile) && PublicationPolicy.issue(story.title, story.text, story.source,
                story.complete, profile, story.language) == null
            val revision = maxOf(story.revision, previous[story.id]?.revision ?: 0)
            require(revision < Int.MAX_VALUE) { "The backup has an invalid revision." }
            story.copy(approved = allowed, position = if (allowed) story.position else 0, revision = revision + 1)
        }).checked()
        return remote.copy(library = checked)
    }
}
