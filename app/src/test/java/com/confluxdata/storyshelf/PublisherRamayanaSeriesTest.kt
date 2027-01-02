package com.confluxdata.storyshelf

import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class PublisherRamayanaSeriesTest {
    @Test fun privateBuildRequiresExactlyThePinnedMarathiSeries() {
        if (System.getenv("BOOKBUNNY_BUNDLED_SERIES_REQUIRED") == "true") {
            assertEquals(21, PublisherRamayanaSeries.stories.size)
            assertEquals("881d0c7a43e3a0278b8c6bb5c847611208c42288", PublisherRamayanaSeries.sourceCommit)
        }
        assumeTrue(PublisherRamayanaSeries.stories.isNotEmpty())
        assertEquals(StoryLanguage.MARATHI, PublisherRamayanaSeries.language)
        assertEquals(21, PublisherRamayanaSeries.bodyHashes.size)
        PublisherRamayanaSeries.stories.forEach { story ->
            assertFalse(story.supports(StoryLanguage.ENGLISH))
            assertTrue(story.supports(StoryLanguage.MARATHI))
            assertEquals(5, story.minimumAge)
            val bytes = story.edition(StoryLanguage.MARATHI).text.toByteArray(Charsets.UTF_8)
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            assertEquals(story.id, PublisherRamayanaSeries.bodyHashes[story.id], digest)
        }
    }
    @Test fun seriesKeepsExactOrderLanguageLegacyProgressAndProfileIsolation() {
        assumeTrue(PublisherRamayanaSeries.stories.isNotEmpty())
        val base = FamilyLibrary().saveProfile(null, "Fictional reader", 0, 5, 10).saveProfile(null, "Fictional little reader", 1, 1, 3)
        val id = base.profiles.first().id
        val old = BundledCatalog.saveCollection(base, id, "ramayana", StoryLanguage.MARATHI).let { it.progress(it.stories.first().id, 10) }
        val saved = BundledCatalog.saveCollection(old, id, "ramayana-series-v1", StoryLanguage.MARATHI)
        assertEquals(21, saved.resolve(saved.groups.last().id).size)
        assertEquals(PublisherRamayanaSeries.stories.map { it.id }, saved.resolve(saved.groups.last().id).map { it.second.catalogId })
        old.stories.forEach { story -> assertEquals(story, saved.stories.first { it.id == story.id }) }
        assertTrue(saved.shelf(base.profiles.last().id).isEmpty())
        assertEquals(saved, LibraryCodec.decode(LibraryCodec.encode(saved)))
        assertEquals(saved, BundledCatalog.saveCollection(saved, id, "ramayana-series-v1", StoryLanguage.MARATHI))
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.saveCollection(base, id, "ramayana-series-v1", StoryLanguage.ENGLISH) }
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.saveCollection(base, base.profiles.last().id, "ramayana-series-v1", StoryLanguage.MARATHI) }
        val forged = saved.stories.last().copy(language = StoryLanguage.ENGLISH)
        assertFalse(BundledCatalog.matches(forged))
    }
    @Test fun largerBuiltInRadioDoesNotExpandPersonalPlaylistLimit() {
        assumeTrue(PublisherRamayanaSeries.stories.isNotEmpty())
        val base = FamilyLibrary().saveProfile(null, "Fictional reader", 0, 6, 10)
        val id = base.profiles.single().id
        val saved = BundledCatalog.saveCollection(base, id, "radio", StoryLanguage.MARATHI)
        assertEquals(31, saved.groups.single().entries.size)
        assertEquals(saved, LibraryCodec.decode(LibraryCodec.encode(saved)))
        var playlist = saved.createGroup(id, "My order", GroupKind.PLAYLIST)
        val group = playlist.groups.last().id
        repeat(30) { playlist = playlist.addToGroup(group, playlist.stories.first().id) }
        val full = playlist
        assertThrows(IllegalArgumentException::class.java) { full.addToGroup(group, full.stories.first().id) }
    }
}
