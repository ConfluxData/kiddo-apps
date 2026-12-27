package com.confluxdata.storyshelf

import org.junit.Assert.*
import org.junit.Test

class RegionalWordScreenTest {
    private val profile = ChildProfile(name = "Fictional reader", ageFrom = 5, ageTo = 10)
    private val gentle = "एकदा सगळे मित्र बागेत आले. तिने फुलांना पाणी दिले आणि त्याने फळे वाटली. सगळे आनंदाने घरी परतले. "
    @Test fun innocentMarathiVerbsDoNotMatchRestrictedSubstrings() {
        for (word in listOf("निरखून", "राखून", "नव्हत्या")) {
            assertNull(word, PublicationPolicy.issue("गोष्ट", gentle + word, StorySource.BUNDLED, true, profile, StoryLanguage.MARATHI))
        }
    }
    @Test fun actualRestrictedRootsStillHoldContentIncludingInflections() {
        for (word in listOf("हत्या", "खून", "शस्त्रांनी", "आत्महत्या", "अश्लील", "पासवर्ड")) {
            assertNotNull(word, PublicationPolicy.issue("गोष्ट", gentle + word, StorySource.BUNDLED, true, profile, StoryLanguage.MARATHI))
        }
    }
}
