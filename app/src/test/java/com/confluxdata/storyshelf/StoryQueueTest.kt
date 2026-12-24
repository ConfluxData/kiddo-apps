package com.confluxdata.storyshelf

import org.junit.Assert.*
import org.junit.Test

class StoryQueueTest {
    private val parts = listOf(QueuePart("a", "one", "One", 1000), QueuePart("a", "one", "One", 2000),
        QueuePart("b", "two", "Two", 3000), QueuePart("c", "one", "One again", 1000))
    @Test fun nextStorySkipsSpeechChunksButPreservesRepeatedPlaylistEntries() {
        val stories = StoryQueue.stories(parts)
        assertEquals(listOf(0, 2, 3), stories.map { it.firstPart })
        assertEquals(listOf("one", "two", "one"), stories.map { it.storyId })
        assertEquals(listOf(3000L, 3000L, 1000L), stories.map { it.duration })
        assertEquals(0, StoryQueue.current(parts, 1)); assertEquals(1, StoryQueue.current(parts, 2))
    }
    @Test fun seekingAndFifteenSecondJumpsAreBoundedToCurrentStory() {
        assertEquals(1500L, StoryQueue.position(parts, 1, 500))
        assertEquals(1 to 500L, StoryQueue.seek(parts, 0, 1500))
        assertEquals(0 to 0L, StoryQueue.seek(parts, 1, -15_000))
        assertEquals(1 to 2000L, StoryQueue.seek(parts, 0, 15_000))
        assertEquals(2 to 0L, StoryQueue.seek(parts, 2, 0))
        assertNull(StoryQueue.seek(emptyList(), 0, 1))
    }
    @Test fun autoplayOffPausesOnlyAfterFinalChunkOfEachStory() {
        assertFalse(StoryQueue.pauseAtEnd(false, parts, 0))
        assertTrue(StoryQueue.pauseAtEnd(false, parts, 1))
        assertTrue(StoryQueue.pauseAtEnd(false, parts, 2))
        parts.indices.forEach { assertFalse(StoryQueue.pauseAtEnd(true, parts, it)) }
    }
    @Test fun invalidQueuePartsCannotMasqueradeAsAnotherStory() {
        assertThrows(IllegalArgumentException::class.java) { StoryQueue.stories(parts + parts.first()) }
        assertThrows(IllegalArgumentException::class.java) { StoryQueue.stories(listOf(parts[0], parts[1].copy(storyId = "different"))) }
        assertThrows(IllegalArgumentException::class.java) { StoryQueue.stories(listOf(parts[0].copy(duration = 0))) }
    }
}
