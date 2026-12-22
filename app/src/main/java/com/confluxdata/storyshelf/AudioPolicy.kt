package com.confluxdata.storyshelf

import java.security.MessageDigest

object AudioPolicy {
    fun chunks(text: String, limit: Int = 1000): List<String> {
        require(limit in 32..4000 && text.isNotBlank())
        val parts = mutableListOf<String>()
        var offset = 0
        while (offset < text.length) {
            var end = minOf(offset + limit, text.length)
            if (end < text.length) {
                val space = text.lastIndexOfAny(charArrayOf(' ', '\n', '.', '!', '?'), end - 1)
                if (space > offset + limit / 2) end = space + 1
                if (text[end - 1].isHighSurrogate()) end--
            }
            parts += text.substring(offset, end); offset = end
        }
        return parts
    }
    fun key(story: SavedStory, engine: String, version: Long, voice: String): String {
        require(story.approved && story.complete)
        val content = "v2\u0000${story.id}\u0000${story.revision}\u0000${story.language.tag}\u0000$engine\u0000$version\u0000$voice\u0000${story.title}\n${story.text}"
        return MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) }
    }
    fun eligible(language: String, network: Boolean, notInstalled: Boolean, requested: String = "en") =
        language == requested && requested in StoryLanguage.entries.map { it.tag } && !network && !notInstalled
}

/** Main-thread interlock: revoke queued/playing audio before committing an approval/content/queue change. */
object AudioGate {
    var epoch = 0L; private set
    var editing = false; private set
    var stopPlayback: (() -> Unit)? = null
    var cancelPreparation: (() -> Unit)? = null
    var awaitPreparation: (suspend () -> Unit)? = null
    fun begin(old: FamilyLibrary, next: FamilyLibrary): Boolean {
        val oldStories = old.stories.map { listOf(it.id, it.revision, it.approved, it.complete, it.language) }
        val newStories = next.stories.map { listOf(it.id, it.revision, it.approved, it.complete, it.language) }
        val changed = oldStories != newStories || old.groups.map { it.copy(readingEntry = null) } != next.groups.map { it.copy(readingEntry = null) }
        if (changed) {
            epoch++; editing = true
            try { cancelPreparation?.invoke(); stopPlayback?.invoke() } catch (e: Exception) { editing = false; throw e }
        }
        return changed
    }
    fun finish() { editing = false }
    fun invalidate() { epoch++; cancelPreparation?.invoke(); stopPlayback?.invoke() }
}
