package com.confluxdata.storyshelf

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One bounded, versioned atomic document for this local slice; never an interchange/import format. */
class LibraryStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "family-library-v1.json"))
    fun read(): FamilyLibrary {
        val bytes = try { file.openRead().use { input ->
            val data = input.readNBytes(MAX_BYTES + 1)
            require(data.size <= MAX_BYTES) { "Library is too large to open safely." }; data
        } } catch (_: java.io.FileNotFoundException) { return FamilyLibrary() }
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        require(root.getInt("schema") == 1) { "This library needs a newer version of StoryShelf." }
        val profiles = root.getJSONArray("profiles")
        val stories = root.getJSONArray("stories")
        return FamilyLibrary(
            profiles = (0 until profiles.length()).map { profiles.getJSONObject(it).run {
                ChildProfile(getString("id"), getString("name"), getInt("avatar"))
            } },
            stories = (0 until stories.length()).map { stories.getJSONObject(it).run {
                SavedStory(getString("id"), getString("profile"), getString("title"), getString("text"),
                    getBoolean("approved"), getBoolean("complete"), getInt("position"), getInt("revision"))
            } }, fontSize = root.getInt("fontSize"), appearance = root.getString("appearance"),
        ).checked()
    }
    fun write(library: FamilyLibrary) {
        library.checked()
        val profiles = JSONArray().apply { library.profiles.forEach { p -> put(JSONObject()
            .put("id", p.id).put("name", p.name).put("avatar", p.avatar)) } }
        val stories = JSONArray().apply { library.stories.forEach { s -> put(JSONObject()
            .put("id", s.id).put("profile", s.profileId).put("title", s.title).put("text", s.text)
            .put("approved", s.approved).put("complete", s.complete).put("position", s.position).put("revision", s.revision)) } }
        val bytes = JSONObject().put("schema", 1).put("profiles", profiles).put("stories", stories)
            .put("fontSize", library.fontSize).put("appearance", library.appearance).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "Library is full. Remove an old story before saving another." }
        val output = file.startWrite()
        try { output.write(bytes); file.finishWrite(output) }
        catch (e: Exception) { file.failWrite(output); throw e }
    }
    companion object { private const val MAX_BYTES = 16 * 1024 * 1024 }
}
