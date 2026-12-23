package com.confluxdata.storyshelf

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TranslationPolicyTest {
    private val profile = ChildProfile(name = "Fictional reader", ageFrom = 6, ageTo = 8)
    private val text = "एकदा ससा बागेत गेला. त्याने आपल्या मित्राला बोलावले आणि दोघांनी मिळून झाडाला पाणी दिले. सगळे आनंदी झाले आणि रोज बागेची काळजी घेण्याचे त्यांनी ठरवले."
    private fun saved() = FamilyLibrary(profiles = listOf(profile)).publish(profile.id, "मैत्रीची बाग", text,
        StoryLanguage.MARATHI, StorySource.GENERATED, machineTranslated = true)
    @Test fun translatedAttributionSurvivesSaveReloadAndEditing() {
        val library = LibraryCodec.decode(LibraryCodec.encode(saved()))
        val story = library.stories.single()
        assertTrue(story.machineTranslated)
        assertTrue(library.publish(profile.id, story.title, story.text, StoryLanguage.MARATHI,
            StorySource.PASTED, id = story.id).stories.single().machineTranslated)
        assertFalse(FamilyLibrary(profiles = listOf(profile)).publish(profile.id, "गोष्ट", text,
            StoryLanguage.MARATHI, StorySource.PASTED).stories.single().machineTranslated)
    }
    @Test fun oldSchemaDoesNotInventGoogleTranslationAttribution() {
        val json = JSONObject(String(LibraryCodec.encode(saved()))).put("schema", 4)
        json.getJSONArray("stories").getJSONObject(0).remove("machineTranslated")
        val restored = LibraryCodec.decode(json.toString().toByteArray())
        assertFalse(restored.stories.single().machineTranslated)
        assertEquals(text, restored.stories.single().text)
    }
    @Test fun translationStillRequiresPublicationAndCorrectScript() {
        assertThrows(IllegalArgumentException::class.java) {
            FamilyLibrary(profiles = listOf(profile)).publish(profile.id, "A garden", "A rabbit and squirrel shared a sunny garden. They planted a new tree and went home feeling happy.",
                StoryLanguage.MARATHI, StorySource.GENERATED, machineTranslated = true)
        }
    }
    @Test fun boundedChunksPreserveTextAndWholeSurrogates() {
        val text = ("A friendly fox shared a garden. 🌻 ").repeat(90)
        val chunks = TranslationChunks.split(text)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.all { it.length <= TranslationChunks.CHUNK && !it.last().isHighSurrogate() && !it.first().isLowSurrogate() })
        assertThrows(IllegalArgumentException::class.java) { TranslationChunks.split("a".repeat(TranslationChunks.MAX_TEXT + 1)) }
    }
}
