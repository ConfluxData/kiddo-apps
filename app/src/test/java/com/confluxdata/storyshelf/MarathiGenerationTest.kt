package com.confluxdata.storyshelf

import org.junit.Assert.*
import org.junit.Test

class MarathiGenerationTest {
    private val profile = ChildProfile(name = "Mira", ageFrom = 6, ageTo = 8)
    private val tale = "एकदा छोटा ससा बागेत गेला. त्याने आपल्या मित्राला बोलावले आणि दोघांनी मिळून झाडाला पाणी दिले. सगळे आनंदी झाले आणि त्यांनी रोज बागेची काळजी घ्यायचे ठरवले."
    @Test fun marathiPromptUsesSelectedLanguageAgeAndSharedEndingMarker() {
        val guidance = StoryGuidance(profile.id, 6, 8, StoryLanguage.MARATHI)
        val prompt = StoryPolicy.promptFor(guidance)
        assertTrue(prompt.contains("साधी, नैसर्गिक मराठी"))
        assertFalse(prompt.contains("gentle English stories"))
        assertTrue(prompt.contains("6 ते 8")); assertTrue(prompt.contains("THE END"))
        assertTrue(StoryPolicy.ideaFor("A friendly fox", guidance).endsWith("फक्त मराठीत गोष्ट लिही."))
        assertTrue(StoryLanguage.MARATHI.localGenerationAvailable)
        assertFalse(StoryLanguage.HINDI.localGenerationAvailable)
    }
    @Test fun marathiDraftPublishesWithCorrectLanguageAndProfile() {
        val library = FamilyLibrary(profiles = listOf(profile)).checked()
            .publish(profile.id, "सशाची बाग", tale, StoryLanguage.MARATHI, StorySource.GENERATED)
        assertEquals(StoryLanguage.MARATHI, library.shelf(profile.id).single().language)
    }
    @Test fun englishAndUnclearHindiOutputIsNotSilentlySavedAsMarathi() {
        val english = "The little fox shared a warm lantern with her friend. They walked through the peaceful garden and went home happy."
        val hindi = "एक दिन एक छोटा खरगोश अपने मित्र के साथ बगीचे में गया। उसने पेड़ को पानी दिया। सभी मित्र बहुत खुश थे और घर वापस चले गए।"
        for (text in listOf(english, hindi)) assertNotNull(PublicationPolicy.issue("Story", text, StorySource.GENERATED, true, profile, StoryLanguage.MARATHI))
    }
    @Test fun regionalFlaggedAndIncompleteOutputNeverPublishes() {
        assertNotNull(PublicationPolicy.issue("गोष्ट", tale + " हत्या", StorySource.GENERATED, true, profile, StoryLanguage.MARATHI))
        assertNotNull(PublicationPolicy.issue("गोष्ट", tale, StorySource.GENERATED, false, profile, StoryLanguage.MARATHI))
    }
    @Test fun languageSelectionDoesNotTranslateImportedText() {
        val imported = FamilyLibrary(profiles = listOf(profile)).checked()
            .publish(profile.id, "गोष्ट", tale, StoryLanguage.MARATHI, StorySource.PASTED)
        assertEquals(tale, imported.stories.single().text)
    }
}
