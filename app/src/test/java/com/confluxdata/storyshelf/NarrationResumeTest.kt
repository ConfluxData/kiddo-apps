package com.confluxdata.storyshelf

import org.junit.Assert.assertEquals
import org.junit.Test

class NarrationResumeTest {
    private val items = listOf("new/0/first", "new/1/first", "other/0/second", "other/1/second")
    @Test fun changedVoiceResumesSameEntryAndSectionAfterIncrementalPreparation() {
        assertEquals(3 to 2400L, StoryQueue.resume(items, "old/1/second", "second", 1, 2400))
    }
    @Test fun shorterNewChunkLayoutRestartsTheSavedStoryRatherThanTheWholePlaylist() {
        assertEquals(2 to 0L, StoryQueue.resume(items, "old/8/second", "second", 8, 2400))
    }
    @Test fun deletedOrForeignResumeFallsBackWithoutAnUnrelatedOffset() {
        assertEquals(0 to 0L, StoryQueue.resume(items, "old/0/deleted", "deleted", 0, 2400))
        assertEquals(1 to 0L, StoryQueue.resume(items, "new/1/first", "first", 1, -50))
    }
}
