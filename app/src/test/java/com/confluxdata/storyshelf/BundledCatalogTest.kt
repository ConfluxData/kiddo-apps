package com.confluxdata.storyshelf

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BundledCatalogTest {
    private fun library() = FamilyLibrary().saveProfile(null, "Fictional reader", 0, 6, 8)
        .saveProfile(null, "Little reader", 1, 1, 3)

    @Test fun everyEditionPassesPublicationAndHasProvenance() {
        assertEquals(13 + (PublisherRamayanaSeries.stories.size + PublisherCatalog.stories.size), BundledCatalog.stories.size)
        assertEquals(13 + (PublisherRamayanaSeries.stories.size + PublisherCatalog.stories.size), BundledCatalog.stories.map { it.id }.distinct().size)
        assertEquals(23 + (PublisherRamayanaSeries.stories.size + PublisherCatalog.stories.size), BundledCatalog.stories.sumOf { item -> BundledCatalog.languages.count(item::supports) })
        val profile = library().profiles.first()
        BundledCatalog.stories.forEach { item ->
            assertTrue(item.credit.isNotBlank())
            BundledCatalog.languages.filter(item::supports).forEach { language ->
                val edition = item.edition(language)
                assertNull("${item.id}/${language.tag}", PublicationPolicy.issue(edition.title, edition.text, StorySource.BUNDLED, true, profile, language))
                if (!item.id.startsWith("publisher-")) assertTrue("${item.id}: readable paragraph breaks", edition.text.lineSequence().count { it.isNotBlank() } > 1)
            }
        }
        assertTrue(BundledCatalog.collections.all { it.storyIds.all { id -> BundledCatalog.stories.any { story -> story.id == id } } })
        // A Hindi/private player route must never pass an unsupported edition into the shelf.
        assertEquals(if (StoryLanguage.HINDI in BundledCatalog.languages) StoryLanguage.HINDI else StoryLanguage.MARATHI, BundledCatalog.shelfLanguage("hi", StoryLanguage.MARATHI))
        assertEquals(if (StoryLanguage.HINDI in BundledCatalog.languages) StoryLanguage.HINDI else StoryLanguage.ENGLISH, BundledCatalog.shelfLanguage("unknown", StoryLanguage.HINDI))
        assertEquals(StoryLanguage.MARATHI, BundledCatalog.shelfLanguage("mr", StoryLanguage.ENGLISH))
    }
    @Test fun savingAndReopeningPreservesRevisionProgressAndOtherProfile() {
        val base = library(); val first = base.profiles[0].id; val second = base.profiles[1].id
        var saved = BundledCatalog.save(base, first, listOf("fable-crow"), StoryLanguage.MARATHI)
        val id = saved.stories.single().id
        saved = saved.progress(id, 21)
        assertEquals(saved, BundledCatalog.save(saved, first, listOf("fable-crow"), StoryLanguage.MARATHI))
        assertTrue(saved.shelf(second).isEmpty())
        assertEquals(saved, LibraryCodec.decode(LibraryCodec.encode(saved)))
        assertTrue(BundledCatalog.matches(saved.stories.single()))
        assertFalse(saved.stories.single().machineTranslated)
    }
    @Test fun youngestAgeGuidesAvailabilityAndAgeEditRescreensCopies() {
        val base = library(); val first = base.profiles[0].id; val second = base.profiles[1].id
        assertEquals(listOf("little-rabbit", "little-duck"), BundledCatalog.stories.filter { it.available(base.profiles[1]) }.map { it.id })
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.save(base, second, listOf("maha-aim"), StoryLanguage.ENGLISH) }
        val saved = BundledCatalog.save(base, first, listOf("maha-aim", "little-duck"), StoryLanguage.ENGLISH)
        val edited = saved.saveProfile(first, "Fictional reader", 0, 1, 8)
        assertEquals(listOf("little-duck"), edited.shelf(first).map { it.catalogId })
        assertFalse(edited.stories.first { it.catalogId == "maha-aim" }.approved)
    }
    @Test fun radioDeduplicatesSharedEpisodesAndCreatesStableRestorableQueue() {
        val base = library(); val profile = base.profiles[0].id
        val saved = BundledCatalog.saveCollection(base, profile, "radio", StoryLanguage.ENGLISH)
        val group = saved.groups.single()
        assertEquals(13, saved.resolve(group.id).size)
        assertEquals(13, group.entries.map { it.storyId }.distinct().size)
        val resume = ListeningResume(group.id, group.entries[3].id, 1, 2000)
        val snapshot = DriveSnapshot(saved.copy(catalogLanguage = StoryLanguage.MARATHI, autoplay = false), TokenSize.MEDIUM, listOf(resume))
        assertEquals(snapshot, DriveSnapshotCodec.decode(DriveSnapshotCodec.encode(snapshot)))
        assertEquals(saved, BundledCatalog.saveCollection(saved, profile, "radio", StoryLanguage.ENGLISH))
        assertTrue(saved.shelf(base.profiles[1].id).isEmpty())
    }
    @Test fun collectionsKeepOrderAndPersonalDataAcrossSaveReload() {
        val base = library(); val id = base.profiles[0].id
        val personal = base.publish(id, "Lantern", "A little fox found a warm lantern in the garden. She shared its soft light with her friends and they walked home together.", StoryLanguage.ENGLISH, StorySource.PASTED)
            .createGroup(id, "My playlist", GroupKind.PLAYLIST)
        val saved = BundledCatalog.saveCollection(personal, id, "ramayana", StoryLanguage.MARATHI)
        assertEquals(personal.stories.first(), saved.stories.first())
        assertEquals(personal.groups.first(), saved.groups.first())
        assertEquals(listOf("rama-bow", "hanuman-leap", "rama-home"), saved.resolve(saved.groups.last().id).map { it.second.catalogId })
        assertEquals(saved, LibraryCodec.decode(LibraryCodec.encode(saved)))
    }
    @Test fun restoreHoldsTamperedOrTooOldProfileEditionsAndKeepsText() {
        val base = library(); val id = base.profiles[0].id
        val saved = BundledCatalog.save(base, id, listOf("maha-aim"), StoryLanguage.ENGLISH)
        val altered = saved.copy(stories = saved.stories.map { it.copy(text = it.text + " Another ending.") })
        assertTrue(altered.shelf(id).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { altered.approve(altered.stories.single().id) }
        val restored = DriveSnapshotCodec.forRestore(DriveSnapshot(altered, TokenSize.MEDIUM), base).library
        assertFalse(restored.stories.single().approved)
        assertEquals(altered.stories.single().text, restored.stories.single().text)
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.save(restored, id, listOf("maha-aim"), StoryLanguage.ENGLISH) }
        assertThrows(IllegalArgumentException::class.java) { saved.publish(id, "Changed", saved.stories.single().text, StoryLanguage.ENGLISH, StorySource.PASTED, id = saved.stories.single().id) }
    }
    @Test fun schemaFiveMigrationKeepsUnfinishedPrivateDraftsUnpublished() {
        // Use a real old-schema fixture with no catalog metadata.
        val old = library().let { it.saveDraft(it.profiles.first().id, "Draft", "A little story", false) }
        val json = JSONObject(String(LibraryCodec.encode(old))).put("schema", 5)
        val restored = LibraryCodec.decode(json.toString().toByteArray())
        assertEquals(old, restored)
        assertFalse(restored.stories.single().approved)
        assertNull(restored.stories.single().catalogId)
    }
    @Test fun deletingCatalogCopyPrunesOnlyOwnReferencesAndCanResave() {
        val base = library(); val id = base.profiles[0].id
        val saved = BundledCatalog.saveCollection(base, id, "animals", StoryLanguage.ENGLISH)
        val story = saved.stories.first()
        val deleted = saved.delete(story.id)
        assertFalse(deleted.groups.single().entries.any { it.storyId == story.id })
        assertEquals(13 + (PublisherRamayanaSeries.stories.size + PublisherCatalog.stories.size), BundledCatalog.stories.size)
        assertTrue(BundledCatalog.save(deleted, id, listOf(story.catalogId!!), story.language).stories.any { it.id == story.id })
    }
    @Test fun includedOrderIsFixedAndPersonalPlaylistsRemainEditable() {
        val base = library(); val profile = base.profiles[0].id
        val saved = BundledCatalog.saveCollection(base, profile, "ramayana", StoryLanguage.ENGLISH)
        val group = saved.groups.single()
        assertThrows(IllegalArgumentException::class.java) { saved.moveEntry(group.id, group.entries[0].id, 1) }
        assertThrows(IllegalArgumentException::class.java) { saved.removeEntry(group.id, group.entries[0].id) }
        assertThrows(IllegalArgumentException::class.java) { saved.addToGroup(group.id, saved.stories.first().id) }
        val custom = saved.copy(groups = listOf(group.copy(entries = group.entries.reversed())))
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.saveCollection(custom, profile, "ramayana", StoryLanguage.ENGLISH) }
        var personal = saved.createGroup(profile, "My order", GroupKind.PLAYLIST)
        val playlist = personal.groups.last().id
        saved.stories.take(2).forEach { personal = personal.addToGroup(playlist, it.id) }
        val first = personal.groups.last().entries.first()
        assertEquals(first, personal.moveEntry(playlist, first.id, 1).groups.last().entries.last())
        val removed = saved.delete(saved.stories.first().id)
        assertEquals(saved.stories.size, BundledCatalog.saveCollection(removed, profile, "ramayana", StoryLanguage.ENGLISH).stories.size)
    }
    @Test fun longPilotsPreserveLegacyCopiesAndNeverMasqueradeAsMarathi() {
        val base = library(); val profile = base.profiles.first().id
        var legacy = BundledCatalog.saveCollection(base, profile, "ramayana", StoryLanguage.MARATHI)
        val oldStory = legacy.stories.first()
        legacy = legacy.progress(oldStory.id, 20)
        val before = legacy.stories.first()
        val expanded = BundledCatalog.saveCollection(legacy, profile, "ramayana-long-v1", StoryLanguage.ENGLISH)
        assertEquals(before, expanded.stories.first { it.id == before.id })
        assertEquals(legacy.groups.single(), expanded.groups.first())
        assertEquals(listOf("rama-long-bow-v1", "rama-long-jatayu-v1", "rama-long-ring-v1"), expanded.resolve(expanded.groups.last().id).map { it.second.catalogId })
        assertEquals(expanded, LibraryCodec.decode(LibraryCodec.encode(expanded)))
        assertTrue(BundledCatalog.available(BundledCatalog.collection("ramayana-long-v1"), base.profiles.first(), StoryLanguage.MARATHI).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.saveCollection(legacy, profile, "ramayana-long-v1", StoryLanguage.MARATHI) }
        val forged = expanded.stories.last().copy(language = StoryLanguage.MARATHI)
        assertFalse(BundledCatalog.matches(forged))
        assertFalse(BundledCatalog.eligible(forged, base.profiles.first()))
        assertEquals(minOf(64, 10 + PublisherRamayanaSeries.stories.size + PublisherCatalog.currentStories.count { it.supports(StoryLanguage.MARATHI) }), BundledCatalog.saveCollection(base, profile, "radio", StoryLanguage.MARATHI).groups.single().entries.size)
        assertThrows(IllegalArgumentException::class.java) { BundledCatalog.saveCollection(base, base.profiles.last().id, "ramayana-long-v1", StoryLanguage.ENGLISH) }
    }
}
