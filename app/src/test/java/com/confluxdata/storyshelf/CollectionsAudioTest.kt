package com.confluxdata.storyshelf

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CollectionsAudioTest {
    private val text = "The little fox shared a warm lantern with her friend. Together they walked through the peaceful garden and found their way home before bedtime."
    private fun base(): FamilyLibrary {
        var result = FamilyLibrary().addProfile("Mira", 0).addProfile("Tara", 2)
        repeat(2) { result = result.saveDraft(result.profiles.first().id, "Lantern ${it + 1}", text, true) }
        result.stories.forEach { result = result.approve(it.id) }
        return result
    }
    private fun queued(kind: GroupKind = GroupKind.PLAYLIST): FamilyLibrary {
        var library = base()
        library = library.createGroup(library.profiles.first().id, "Bedtime", kind)
        library.stories.forEach { library = library.addToGroup(library.groups.single().id, it.id) }
        return library
    }
    @Test fun orderAndResumeFollowStableEntryIds() {
        val library = queued()
        val group = library.groups.single()
        val entry = group.entries.last()
        val updated = library.readingGroup(group.id, entry.id).moveEntry(group.id, entry.id, -1)
        assertEquals(entry, updated.groups.single().entries.first())
        assertEquals(entry.id, updated.groups.single().readingEntry)
        assertEquals(listOf(entry.storyId, group.entries.first().storyId), updated.resolve(group.id).map { it.second.id })
    }
    @Test fun playlistDuplicatesHaveDistinctIdentityButCollectionRejectsThem() {
        val playlist = queued()
        val repeated = playlist.addToGroup(playlist.groups.single().id, playlist.stories.first().id)
        assertEquals(3, repeated.resolve(repeated.groups.single().id).size)
        assertEquals(3, repeated.groups.single().entries.map { it.id }.distinct().size)
        val collection = queued(GroupKind.COLLECTION)
        assertThrows(IllegalArgumentException::class.java) { collection.addToGroup(collection.groups.single().id, collection.stories.first().id) }
    }
    @Test fun pendingAndOtherProfileStoriesCannotBeAdded() {
        var library = queued()
        val group = library.groups.single()
        library = library.edit(library.stories.first().id, "New title", text)
        val pending = library
        assertThrows(IllegalArgumentException::class.java) { pending.addToGroup(group.id, pending.stories.first().id) }
        // Use one coherent library for actual profile isolation validation.
        val coherent = base().let { it.createGroup(it.profiles.last().id, "Other", GroupKind.COLLECTION) }
        assertThrows(IllegalArgumentException::class.java) { coherent.addToGroup(coherent.groups.single().id, coherent.stories.first().id) }
    }
    @Test fun editingSkipsWithoutLeakingUntilReapprovalAndDeletePrunesReferences() {
        val library = queued()
        val group = library.groups.single()
        val first = library.stories.first()
        val edited = library.edit(first.id, "Edited lantern", text)
        assertEquals(1, edited.resolve(group.id).size)
        assertEquals(2, edited.approve(first.id).resolve(group.id).size)
        val deleted = library.readingGroup(group.id, group.entries.first().id).delete(first.id)
        assertEquals(1, deleted.groups.single().entries.size)
        assertNull(deleted.groups.single().readingEntry)
    }
    @Test fun deletingCollectionNeverDeletesStoryText() {
        val library = queued()
        assertEquals(library.stories, library.deleteGroup(library.groups.single().id).stories)
    }
    @Test fun currentSchemaRoundTripPreservesQueueRevisionProgressAndPreferences() {
        val library = queued().let { it.readingGroup(it.groups.single().id, it.groups.single().entries.last().id)
            .progress(it.stories.first().id, 30).copy(fontSize = 28, appearance = "Dark") }
        assertEquals(library, LibraryCodec.decode(LibraryCodec.encode(library)))
    }
    @Test fun schemaOneUpgradePreservesExistingStoriesAndAddsEmptyGroups() {
        val library = base().let { it.progress(it.stories.first().id, 25) }
        val v1 = JSONObject(String(LibraryCodec.encode(library))).put("schema", 1).apply { remove("groups") }
        assertEquals(library, LibraryCodec.decode(v1.toString().toByteArray()))
    }
    @Test fun unknownSchemaAndCrossProfileRestoresFailClosed() {
        val library = queued()
        val encoded = JSONObject(String(LibraryCodec.encode(library)))
        encoded.put("schema", 99)
        assertThrows(IllegalArgumentException::class.java) { LibraryCodec.decode(encoded.toString().toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { library.copy(groups = library.groups.map { it.copy(profileId = library.profiles.last().id) }).checked() }
    }
    @Test fun queueBoundPreventsUnboundedPlaybackRequests() {
        var library = queued()
        val group = library.groups.single().id
        repeat(28) { library = library.addToGroup(group, library.stories.first().id) }
        val full = library
        assertThrows(IllegalArgumentException::class.java) { full.addToGroup(group, full.stories.first().id) }
    }
    @Test fun voiceSelectionRejectsNetworkMissingAndWrongLanguage() {
        assertTrue(AudioPolicy.eligible("en", false, false))
        assertFalse(AudioPolicy.eligible("en", true, false))
        assertFalse(AudioPolicy.eligible("en", false, true))
        assertFalse(AudioPolicy.eligible("hi", false, false))
    }
    @Test fun chunkingPreservesEveryCharacterAndSurrogatePair() {
        val input = (text + " 🌙 ").repeat(150)
        val parts = AudioPolicy.chunks(input, 64)
        assertEquals(input, parts.joinToString(""))
        assertTrue(parts.all { it.length <= 64 && it.isNotEmpty() && !it.last().isHighSurrogate() })
    }
    @Test fun longUnbrokenStringsRemainBounded() {
        val input = "x".repeat(5001)
        assertEquals(input, AudioPolicy.chunks(input).joinToString(""))
        assertTrue(AudioPolicy.chunks(input).all { it.length <= 1000 })
    }
    @Test fun audioCacheIdentityChangesForRevisionEngineAndVoice() {
        val story = base().stories.first()
        val key = AudioPolicy.key(story, "engine", 1, "voice")
        assertEquals(64, key.length)
        assertNotEquals(key, AudioPolicy.key(story.copy(revision = 2), "engine", 1, "voice"))
        assertNotEquals(key, AudioPolicy.key(story, "engine", 2, "voice"))
        assertNotEquals(key, AudioPolicy.key(story, "engine", 1, "newVoice"))
        assertThrows(IllegalArgumentException::class.java) { AudioPolicy.key(story.copy(approved = false), "engine", 1, "voice") }
    }
    @Test fun approvalMutationStopsAudioBeforeStoreChangeButReadingDoesNot() {
        val library = queued()
        var stops = 0
        var cancelled = 0
        AudioGate.stopPlayback = { stops++ }
        AudioGate.cancelPreparation = { cancelled++ }
        try {
            assertFalse(AudioGate.begin(library, library.progress(library.stories.first().id, 40)))
            assertEquals(0, stops)
            assertEquals(0, cancelled)
            assertTrue(AudioGate.begin(library, library.edit(library.stories.first().id, "New title", text)))
            assertEquals(1, stops)
            assertEquals(1, cancelled)
            assertTrue(AudioGate.editing)
            AudioGate.finish()
            assertFalse(AudioGate.editing)
        } finally { AudioGate.finish(); AudioGate.stopPlayback = null; AudioGate.cancelPreparation = null }
    }
}
