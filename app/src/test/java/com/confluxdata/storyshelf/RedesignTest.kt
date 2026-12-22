package com.confluxdata.storyshelf

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RedesignTest {
    private val text = "The little fox shared a warm lantern with her friend. Together they walked through the peaceful garden and found their way home before bedtime."
    private val hindi = "नन्ही चिड़िया ने अपने दोस्त को बुलाया। दोनों ने मिलकर बगीचे में एक पौधा लगाया। फिर सबने हँसते हुए पानी दिया।"
    private fun base() = FamilyLibrary().saveProfile(null, "Mira", 0, 6, 8).saveProfile(null, "Arun", 1, 8, 10)
    @Test fun newStoriesPublishDirectlyToOnlyTheirProfileAfterChecks() {
        val base = base()
        val saved = base.publish(base.profiles[0].id, "The lantern", text, StoryLanguage.ENGLISH, StorySource.GENERATED)
        assertEquals(1, saved.shelf(base.profiles[0].id).size)
        assertTrue(saved.shelf(base.profiles[1].id).isEmpty())
    }
    @Test fun incompleteFlaggedAndMalformedStoriesNeverPublish() {
        val base = base(); val id = base.profiles[0].id
        listOf(text + " weapon", text + "<think>", "Too short").forEach {
            assertThrows(IllegalArgumentException::class.java) { base.publish(id, "Lantern", it, StoryLanguage.ENGLISH, StorySource.GENERATED) }
        }
        assertThrows(IllegalArgumentException::class.java) { base.publish(id, "Lantern", text, StoryLanguage.ENGLISH, StorySource.GENERATED, complete = false) }
        assertTrue(base.stories.isEmpty())
    }
    @Test fun hindiAndMarathiImportsRetainTextAndLanguageAcrossRestart() {
        for (language in listOf(StoryLanguage.HINDI, StoryLanguage.MARATHI)) {
            val base = base()
            val saved = base.publish(base.profiles[0].id, "छोटे दोस्त", hindi, language, StorySource.PASTED)
            assertEquals(saved, LibraryCodec.decode(LibraryCodec.encode(saved)))
            assertEquals(hindi, saved.stories.single().text)
            assertEquals(language, saved.stories.single().language)
        }
    }
    @Test fun mismatchedScriptAndUnknownLanguageAreRejected() {
        val base = base()
        assertThrows(IllegalArgumentException::class.java) { base.publish(base.profiles[0].id, "Lantern", text, StoryLanguage.HINDI, StorySource.PASTED) }
        assertThrows(IllegalArgumentException::class.java) { base.publish(base.profiles[0].id, "Lantern", hindi, StoryLanguage.ENGLISH, StorySource.PASTED) }
        assertThrows(IllegalArgumentException::class.java) { StoryLanguage.fromTag("unknown") }
    }
    @Test fun legacyMigrationPreservesApprovedProgressPendingDraftsAndQueueIdentity() {
        var base = FamilyLibrary().addProfile("Mira", 0)
        base = base.saveDraft(base.profiles[0].id, "Lantern", text, true)
        base = base.approve(base.stories[0].id).progress(base.stories[0].id, 20)
            .saveDraft(base.profiles[0].id, "Unfinished", text, false)
            .createGroup(base.profiles[0].id, "Bedtime", GroupKind.PLAYLIST)
        base = base.addToGroup(base.groups[0].id, base.stories[0].id)
        val v3 = JSONObject(String(LibraryCodec.encode(base))).put("schema", 3)
        val migrated = LibraryCodec.decode(v3.toString().toByteArray())
        assertEquals(base, migrated)
        assertEquals(1, migrated.shelf(base.profiles[0].id).size)
        assertFalse(migrated.stories[1].approved)
        assertFalse(migrated.stories[1].complete)
        assertNull(migrated.profiles[0].ageFrom)
        assertEquals(base.groups[0].entries[0].id, migrated.resolve(base.groups[0].id)[0].first.id)
    }
    @Test fun ageRangeAndProfileCapAreValidatedOnEditCreateAndRestore() {
        val base = base()
        assertThrows(IllegalArgumentException::class.java) { base.saveProfile(null, "Tara", 2, 9, 4) }
        assertThrows(IllegalArgumentException::class.java) { base.saveProfile(null, "Tara", 2, 0, 4) }
        val full = base.saveProfile(null, "Tara", 2, 3, 5)
        assertThrows(IllegalArgumentException::class.java) { full.saveProfile(null, "Fourth", 0, 4, 6) }
        assertThrows(IllegalArgumentException::class.java) { full.copy(profiles = full.profiles.map { it.copy(ageFrom = 9, ageTo = 4) }).checked() }
    }
    @Test fun ageChangeRescreensPublishedStoriesButDoesNotPublishOldDrafts() {
        var base = base()
        val id = base.profiles[0].id
        base = base.publish(id, "Lantern", text + " A haunted garden.", StoryLanguage.ENGLISH, StorySource.PASTED)
            .saveDraft(id, "Draft", text, true)
        val updated = base.saveProfile(id, "Mira", 0, 3, 5)
        assertTrue(updated.shelf(id).isEmpty())
        assertTrue(updated.stories.all { !it.approved })
        assertEquals(2, updated.stories[0].revision)
    }
    @Test fun editPreservesIdentityAndQueueReferencesButChangesAudioIdentity() {
        var base = base(); val id = base.profiles[0].id
        base = base.publish(id, "Lantern", text, StoryLanguage.ENGLISH, StorySource.PASTED)
            .createGroup(id, "Bedtime", GroupKind.PLAYLIST)
        val storyId = base.stories[0].id
        base = base.addToGroup(base.groups[0].id, storyId).progress(storyId, 20)
        val updated = base.publish(id, "A new lantern", text + " Everyone smiled.", StoryLanguage.ENGLISH, StorySource.PASTED, id = storyId)
        assertEquals(2, updated.stories[0].revision)
        assertEquals(0, updated.stories[0].position)
        assertEquals(storyId, updated.resolve(base.groups[0].id)[0].second.id)
        assertNotEquals(AudioPolicy.key(base.stories[0], "engine", 1, "voice"), AudioPolicy.key(updated.stories[0], "engine", 1, "voice"))
        assertThrows(IllegalArgumentException::class.java) { base.publish(base.profiles[1].id, "No", text, StoryLanguage.ENGLISH, StorySource.PASTED, id = storyId) }
    }
    @Test fun deletingProfileCascadesOnlyItsStoriesAndGroups() {
        var base = base()
        val first = base.profiles[0].id; val second = base.profiles[1].id
        base = base.publish(first, "One", text, StoryLanguage.ENGLISH, StorySource.PASTED)
            .publish(second, "Two", text, StoryLanguage.ENGLISH, StorySource.PASTED)
            .createGroup(first, "Bedtime", GroupKind.PLAYLIST)
        val updated = base.deleteProfile(first)
        assertEquals(listOf(second), updated.profiles.map { it.id })
        assertEquals(1, updated.shelf(second).size)
        assertTrue(updated.groups.isEmpty())
    }
    @Test fun promptUsesAgeMoodAndLengthAndRejectsUnsupportedGeneration() {
        val guidance = StoryGuidance("profile", 3, 5, mood = "Funny", length = "Medium")
        val prompt = StoryPolicy.promptFor(guidance)
        assertTrue(prompt.contains("aged 3 to 5")); assertTrue(prompt.contains("240 words")); assertTrue(prompt.contains("Funny"))
        assertThrows(IllegalArgumentException::class.java) { StoryPolicy.promptFor(guidance.copy(language = StoryLanguage.HINDI)) }
        assertThrows(IllegalArgumentException::class.java) { guidance.copy(ageFrom = 0).checked() }
    }
    @Test fun offlineVoicesMustMatchStoryLanguageWithoutFallback() {
        assertTrue(AudioPolicy.eligible("hi", false, false, "hi"))
        assertTrue(AudioPolicy.eligible("mr", false, false, "mr"))
        assertFalse(AudioPolicy.eligible("en", false, false, "hi"))
        assertFalse(AudioPolicy.eligible("hi", true, false, "hi"))
        assertFalse(AudioPolicy.eligible("mr", false, true, "mr"))
    }
    @Test fun languageChangesAudioIdentityAndReaderStyleSurvivesRestart() {
        var base = base(); val profile = base.profiles[0].id
        base = base.publish(profile, "छोटे दोस्त", hindi, StoryLanguage.HINDI, StorySource.PASTED)
        val story = base.stories[0]
        assertNotEquals(AudioPolicy.key(story, "engine", 1, "voice"), AudioPolicy.key(story.copy(language = StoryLanguage.MARATHI), "engine", 1, "voice"))
        val styled = base.copy(readerFont = "Simple sans serif", readerSpacing = "Roomy", appearance = "Dark", fontSize = 28)
        assertEquals(styled, LibraryCodec.decode(LibraryCodec.encode(styled)))
    }
}
