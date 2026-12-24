package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject

/** Private schema migration; this deliberately does not trust an external story import. */
object LibraryCodec {
    fun decode(bytes: ByteArray): FamilyLibrary {
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        val version = root.getInt("schema")
        require(version in 1..6) { "This library needs a newer version of BookBunny." }
        fun rows(array: JSONArray) = (0 until array.length()).map(array::getJSONObject)
        return FamilyLibrary(
            profiles = rows(root.getJSONArray("profiles")).map {
                ChildProfile(it.getString("id"), it.getString("name"), it.getInt("avatar"),
                    if (version < 4 || it.isNull("ageFrom")) null else it.getInt("ageFrom"),
                    if (version < 4 || it.isNull("ageTo")) null else it.getInt("ageTo"))
            }, stories = rows(root.getJSONArray("stories")).map {
                SavedStory(it.getString("id"), it.getString("profile"), it.getString("title"), it.getString("text"),
                    it.getBoolean("approved"), it.getBoolean("complete"), it.getInt("position"), it.getInt("revision"),
                    if (version < 3) StorySource.GENERATED else StorySource.valueOf(it.getString("source")),
                    if (version < 4) StoryLanguage.ENGLISH else StoryLanguage.fromTag(it.getString("language")),
                    if (version < 5) false else it.getBoolean("machineTranslated"),
                    if (version < 6 || it.isNull("catalogId")) null else it.getString("catalogId"))
            }, fontSize = root.getInt("fontSize"), appearance = root.getString("appearance"),
            groups = if (version == 1) emptyList() else rows(root.getJSONArray("groups")).map { g ->
                StoryGroup(g.getString("id"), g.getString("profile"), g.getString("title"), GroupKind.valueOf(g.getString("kind")),
                    rows(g.getJSONArray("entries")).map { StoryEntry(it.getString("id"), it.getString("story")) },
                    if (g.isNull("readingEntry")) null else g.getString("readingEntry"))
            }, readerFont = if (version < 4) "Book serif" else root.getString("readerFont"),
            readerSpacing = if (version < 4) "Comfortable" else root.getString("readerSpacing"),
            catalogLanguage = if (version < 6) StoryLanguage.ENGLISH else StoryLanguage.fromTag(root.optString("catalogLanguage", "en")),
            autoplay = if (version < 6) true else root.optBoolean("autoplay", true),
        ).checked()
    }
    fun encode(library: FamilyLibrary): ByteArray {
        library.checked()
        val profiles = JSONArray().apply { library.profiles.forEach { p -> put(JSONObject()
            .put("id", p.id).put("name", p.name).put("avatar", p.avatar)
            .put("ageFrom", p.ageFrom ?: JSONObject.NULL).put("ageTo", p.ageTo ?: JSONObject.NULL)) } }
        val stories = JSONArray().apply { library.stories.forEach { s -> put(JSONObject()
            .put("id", s.id).put("profile", s.profileId).put("title", s.title).put("text", s.text)
            .put("approved", s.approved).put("complete", s.complete).put("position", s.position).put("revision", s.revision)
            .put("source", s.source.name).put("language", s.language.tag).put("machineTranslated", s.machineTranslated)
            .put("catalogId", s.catalogId ?: JSONObject.NULL)) } }
        val groups = JSONArray().apply { library.groups.forEach { g -> put(JSONObject()
            .put("id", g.id).put("profile", g.profileId).put("title", g.title).put("kind", g.kind.name)
            .put("readingEntry", g.readingEntry ?: JSONObject.NULL).put("entries", JSONArray().apply {
                g.entries.forEach { e -> put(JSONObject().put("id", e.id).put("story", e.storyId)) }
            })) } }
        return JSONObject().put("schema", 6).put("profiles", profiles).put("stories", stories).put("groups", groups)
            .put("readerFont", library.readerFont).put("readerSpacing", library.readerSpacing)
            .put("catalogLanguage", library.catalogLanguage.tag).put("autoplay", library.autoplay)
            .put("fontSize", library.fontSize).put("appearance", library.appearance).toString().toByteArray(Charsets.UTF_8)
    }
}
