package com.confluxdata.storyshelf

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class PublisherCatalogTest {
    private fun fixture(): JSONObject {
        val id = "00000000-0000-4000-8000-000000000001"
        val body = "A rabbit carried a lantern through the garden. His friend waited beside the quiet gate. Together they found a warm and comfortable place to read.\n\nThey went home smiling."
        fun edition(revision: Int) = JSONObject().put("schemaVersion", 1).put("editionId", id).put("revision", revision)
            .put("language", "en-IN").put("ageRange", JSONArray(listOf(3, 6))).put("title", "Lantern $revision")
            .put("body", body + " This is edition $revision.").put("credit", "BookBunny fictional test")
            .put("lanes", JSONArray(listOf("animal-tales"))).put("order", 1)
        return JSONObject().put("schemaVersion", 1).put("catalogVersion", "2027.01.1").put("sourceCommit", "a".repeat(40))
            .put("builderCommit", "b".repeat(40)).put("zipSha256", "c".repeat(64))
            .put("lanes", JSONArray().put(JSONObject().put("id", "animal-tales").put("title", "Animal tales")))
            .put("editions", JSONArray().put(edition(1)).put(edition(2))).put("current", JSONArray(listOf("$id:r2")))
    }
    @Test fun retainedRevisionsHaveStableIdsWhileLanesUseCurrentEdition() {
        val snapshot = PublisherCatalog.parse(fixture().toString())
        assertEquals(2, snapshot.stories.size)
        assertEquals("publisher-00000000-0000-4000-8000-000000000001-r1", snapshot.stories.first().id)
        assertEquals(snapshot.currentIds.toList(), snapshot.collections.single().storyIds)
        assertEquals("publisher-animal-tales", snapshot.collections.single().id)
        assertEquals(snapshot.stories.first().savedId("profile", StoryLanguage.ENGLISH),
            BundledCatalog.stableId("story/profile/publisher-00000000-0000-4000-8000-000000000001-r1/en/1"))
        assertNotEquals(snapshot.stories.first().savedId("profile", StoryLanguage.ENGLISH), snapshot.stories.last().savedId("profile", StoryLanguage.ENGLISH))
    }
    @Test fun invalidCatalogDataFailsClosed() {
        for (change in listOf<(JSONObject) -> Unit>(
            { it.put("catalogVersion", "latest") }, { it.put("current", JSONArray(listOf("unknown:r2"))) },
            { it.getJSONArray("editions").getJSONObject(0).put("language", "unknown") },
            { it.getJSONArray("editions").getJSONObject(0).put("lanes", JSONArray(listOf("unknown"))) },
            { it.getJSONArray("editions").getJSONObject(1).put("revision", 1) }
        )) assertThrows(IllegalArgumentException::class.java) { val d = fixture(); change(d); PublisherCatalog.parse(d.toString()) }
    }
    @Test fun radioFollowsPublishedLaneOrderRatherThanUuidOrArchiveOrder() {
        val root = fixture()
        root.getJSONArray("editions").getJSONObject(1).put("order", 2)
        val next = JSONObject(root.getJSONArray("editions").getJSONObject(1).toString())
            .put("editionId", "00000000-0000-4000-8000-000000000002").put("revision", 1).put("order", 1)
        root.getJSONArray("editions").put(next)
        root.getJSONArray("current").put("00000000-0000-4000-8000-000000000002:r1")
        val parsed = PublisherCatalog.parse(root.toString())
        assertEquals("publisher-00000000-0000-4000-8000-000000000002-r1", parsed.currentStories.first().id)
        assertEquals(parsed.collections.single().storyIds, parsed.currentStories.map { it.id })
        assertEquals(3, parsed.stories.size)
    }
    @Test fun realPrivateAssetKeepsSavedIdsProgressAndOfflineEligibility() {
        if (System.getenv("BOOKBUNNY_CATALOG_REQUIRED") == "true") assertTrue(PublisherCatalog.stories.isNotEmpty())
        assumeTrue(PublisherCatalog.stories.isNotEmpty())
        assertTrue(Regex("20\\d{2}\\.\\d{2}\\.[1-9]\\d*").matches(PublisherCatalog.snapshot.version))
        val story = PublisherCatalog.currentStories.first()
        val language = StoryLanguage.entries.first(story::supports)
        val base = FamilyLibrary().saveProfile(null, "Fictional reader", 0, 6, 10)
        val id = base.profiles.single().id
        val saved = BundledCatalog.save(base, id, listOf(story.id), language).let { it.progress(it.stories.single().id, 30) }
        assertEquals(saved, LibraryCodec.decode(LibraryCodec.encode(saved)))
        assertEquals(saved, BundledCatalog.save(saved, id, listOf(story.id), language))
        assertEquals(30, saved.stories.single().position)
        assertTrue(BundledCatalog.matches(saved.stories.single()))
        assertFalse(BundledCatalog.matches(saved.stories.single().copy(text = "Altered text")))
        assertEquals(BundledCatalog.stableId("story/$id/${story.id}/${language.tag}/1"), saved.stories.single().id)
        val radio = BundledCatalog.saveCollection(saved, id, "radio", language)
        assertEquals(radio, BundledCatalog.saveCollection(radio, id, "radio", language))
    }
}
