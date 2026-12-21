package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject

/** Private schema migration; this deliberately does not trust an external story import. */
object LibraryCodec {
    fun decode(bytes: ByteArray): FamilyLibrary {
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        val version = root.getInt("schema")
        require(version in 1..3) { "This library needs a newer version of StoryShelf." }
        fun rows(array: JSONArray) = (0 until array.length()).map(array::getJSONObject)
        return FamilyLibrary(
            profiles = rows(root.getJSONArray("profiles")).map {
                ChildProfile(it.getString("id"), it.getString("name"), it.getInt("avatar"))
            }, stories = rows(root.getJSONArray("stories")).map {
                SavedStory(it.getString("id"), it.getString("profile"), it.getString("title"), it.getString("text"),
                    it.getBoolean("approved"), it.getBoolean("complete"), it.getInt("position"), it.getInt("revision"),
                    if (version < 3) StorySource.GENERATED else StorySource.valueOf(it.getString("source")))
            }, fontSize = root.getInt("fontSize"), appearance = root.getString("appearance"),
            groups = if (version == 1) emptyList() else rows(root.getJSONArray("groups")).map { g ->
                StoryGroup(g.getString("id"), g.getString("profile"), g.getString("title"), GroupKind.valueOf(g.getString("kind")),
                    rows(g.getJSONArray("entries")).map { StoryEntry(it.getString("id"), it.getString("story")) },
                    if (g.isNull("readingEntry")) null else g.getString("readingEntry"))
            },
        ).checked()
    }
    fun encode(library: FamilyLibrary): ByteArray {
        library.checked()
        val profiles = JSONArray().apply { library.profiles.forEach { p -> put(JSONObject()
            .put("id", p.id).put("name", p.name).put("avatar", p.avatar)) } }
        val stories = JSONArray().apply { library.stories.forEach { s -> put(JSONObject()
            .put("id", s.id).put("profile", s.profileId).put("title", s.title).put("text", s.text)
            .put("approved", s.approved).put("complete", s.complete).put("position", s.position).put("revision", s.revision)
            .put("source", s.source.name)) } }
        val groups = JSONArray().apply { library.groups.forEach { g -> put(JSONObject()
            .put("id", g.id).put("profile", g.profileId).put("title", g.title).put("kind", g.kind.name)
            .put("readingEntry", g.readingEntry ?: JSONObject.NULL).put("entries", JSONArray().apply {
                g.entries.forEach { e -> put(JSONObject().put("id", e.id).put("story", e.storyId)) }
            })) } }
        return JSONObject().put("schema", 3).put("profiles", profiles).put("stories", stories).put("groups", groups)
            .put("fontSize", library.fontSize).put("appearance", library.appearance).toString().toByteArray(Charsets.UTF_8)
    }
}
