package com.confluxdata.storyshelf

enum class StoryLanguage(val tag: String, val label: String) {
    ENGLISH("en", "English"), HINDI("hi", "हिन्दी · Hindi"), MARATHI("mr", "मराठी · Marathi");
    // Import/reading are independent of generation quality and installed speech voices.
    val localGenerationAvailable get() = this == ENGLISH || this == MARATHI
    companion object {
        fun fromTag(tag: String) = entries.firstOrNull { it.tag == tag }
            ?: throw IllegalArgumentException("Choose English, Hindi or Marathi.")
    }
}

data class StoryGuidance(
    val profileId: String, val ageFrom: Int, val ageTo: Int,
    val language: StoryLanguage = StoryLanguage.ENGLISH,
    val mood: String = "Gentle", val length: String = "Short",
) {
    fun checked(): StoryGuidance {
        require(profileId.isNotBlank() && ageFrom in 1..17 && ageTo in ageFrom..17) { "Set a valid age range on this profile first." }
        require(mood in listOf("Gentle", "Funny", "Adventure") && length in listOf("Short", "Medium", "Long"))
        require(language.localGenerationAvailable) { "${language.label} generation needs a validated local model. Bring a story in this language instead." }
        return this
    }
}

/** Shared publication check. This is a bounded content screen, not semantic safety certification. */
object PublicationPolicy {
    // Match a restricted root at a word start, including Unicode combining marks.
    // Innocent verbs such as निरखून, राखून and नव्हत्या contain misleading substrings.
    private val regionalRestricted = Regex("(?<![\\p{L}\\p{M}])(?:बलात्कार|आत्महत्या|अश्लील|हत्या|खून|बम बनाने|बॉम्ब बनव|हथियार|शस्त्र|पासवर्ड|पता बताओ|पत्ता सांगा)")
    private val youngerThemes = Regex("(?i)\\b(haunted|nightmare|terrifying|horror)\\b|भूत|भयानक|डरावन")
    fun issue(title: String, text: String, source: StorySource, complete: Boolean,
        profile: ChildProfile, language: StoryLanguage): String? {
        if (!complete) return "The story is unfinished. Complete or replace the text before saving it to the bookshelf."
        val base = if (source == StorySource.PASTED) StoryPolicy.validatePasted(title, text)
            else StoryPolicy.validateDraft(text) ?: StoryPolicy.validateIdea(title)
        if (base != null) return base
        if (regionalRestricted.containsMatchIn(title + "\n" + text)) return "This story was held back by the content screen. Choose gentle story text."
        if ((profile.ageFrom ?: 5) <= 5 && youngerThemes.containsMatchIn(title + "\n" + text))
            return "Choose a gentler story for this profile's age range."
        val devanagari = text.count { it in '\u0900'..'\u097F' }
        val letters = text.count { it.isLetter() }.coerceAtLeast(1)
        if (language != StoryLanguage.ENGLISH && devanagari < letters * 0.5)
            return "The text doesn't match the selected language's script. Choose the language used in the story."
        if (language == StoryLanguage.ENGLISH && devanagari > letters / 2)
            return "Choose Hindi or Marathi for this text. Import keeps the original language."
        if (source == StorySource.GENERATED && language == StoryLanguage.MARATHI) {
            val markers = Regex("आणि|त्याने|तिने|म्हणाला|म्हणाली|झाला|झाली|झाले|त्याला|तिला|करून|सगळे|एकदा|मिळून|होऊन|म्हणून|बागेत")
                .findAll(text).map { it.value }.distinct().count()
            if (devanagari < letters * 0.7 || markers < 2)
                return "The model didn't produce a clear Marathi story. Try a short Marathi idea, or bring your own story."
        }
        return null
    }
}
