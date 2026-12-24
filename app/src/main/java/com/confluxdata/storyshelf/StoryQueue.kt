package com.confluxdata.storyshelf

data class QueuePart(val entryId: String, val storyId: String, val title: String, val duration: Long)
data class QueueStory(val entryId: String, val storyId: String, val title: String, val firstPart: Int, val endPart: Int, val duration: Long)

/** A speech engine can split one story into many files. UI navigation always follows story entries. */
object StoryQueue {
    fun stories(parts: List<QueuePart>): List<QueueStory> {
        val result = mutableListOf<QueueStory>()
        parts.forEachIndexed { index, part ->
            require(part.duration > 0)
            val previous = result.lastOrNull()
            if (previous?.entryId == part.entryId) {
                require(previous.storyId == part.storyId)
                result[result.lastIndex] = previous.copy(endPart = index + 1, duration = previous.duration + part.duration)
            } else result += QueueStory(part.entryId, part.storyId, part.title, index, index + 1, part.duration)
        }
        require(result.map { it.entryId }.distinct().size == result.size)
        return result
    }
    fun current(parts: List<QueuePart>, index: Int) = stories(parts).indexOfFirst { index in it.firstPart until it.endPart }
    fun position(parts: List<QueuePart>, index: Int, partPosition: Long): Long {
        val story = stories(parts).firstOrNull { index in it.firstPart until it.endPart } ?: return 0
        return parts.subList(story.firstPart, index).sumOf { it.duration } + partPosition.coerceIn(0, parts[index].duration)
    }
    fun seek(parts: List<QueuePart>, index: Int, position: Long): Pair<Int, Long>? {
        val story = stories(parts).firstOrNull { index in it.firstPart until it.endPart } ?: return null
        var remaining = position.coerceIn(0, story.duration)
        for (part in story.firstPart until story.endPart) {
            if (remaining < parts[part].duration || part == story.endPart - 1) return part to remaining
            remaining -= parts[part].duration
        }
        return null
    }
    fun pauseAtEnd(autoplay: Boolean, parts: List<QueuePart>, index: Int): Boolean = !autoplay &&
        stories(parts).any { it.endPart - 1 == index }
}
