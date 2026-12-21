package com.confluxdata.storyshelf

import java.util.UUID

data class ChildProfile(val id: String = UUID.randomUUID().toString(), val name: String, val avatar: Int = 0)
data class SavedStory(
    val id: String = UUID.randomUUID().toString(), val profileId: String,
    val title: String, val text: String, val approved: Boolean = false,
    val complete: Boolean = true, val position: Int = 0, val revision: Int = 1,
)
data class FamilyLibrary(
    val profiles: List<ChildProfile> = emptyList(), val stories: List<SavedStory> = emptyList(),
    val fontSize: Int = 22, val appearance: String = "Sepia",
) {
    fun checked(): FamilyLibrary {
        require(profiles.size <= 3) { "A family can have up to three profiles." }
        require(profiles.map { it.id }.distinct().size == profiles.size)
        require(stories.map { it.id }.distinct().size == stories.size)
        require(profiles.all { it.name.isNotBlank() && it.name.length <= 24 && it.avatar in 0..2 })
        require(fontSize in 16..32 && appearance in listOf("Light", "Sepia", "Dark"))
        require(stories.all { s -> profiles.any { it.id == s.profileId } && s.title.length in 1..100 &&
            s.text.length in 1..1_000_000 && s.position in 0..s.text.length && s.revision > 0 && (!s.approved || s.complete) })
        return this
    }
    fun addProfile(name: String, avatar: Int): FamilyLibrary {
        require(profiles.size < 3) { "You already have three profiles." }
        return copy(profiles = profiles + ChildProfile(name = name.trim(), avatar = avatar)).checked()
    }
    fun shelf(profile: String) = stories.filter { it.profileId == profile && it.approved && it.complete }
    fun saveDraft(profile: String, title: String, text: String, complete: Boolean): FamilyLibrary =
        copy(stories = stories + SavedStory(profileId = profile, title = title.trim(), text = text, complete = complete)).checked()
    fun edit(id: String, title: String, text: String): FamilyLibrary = copy(stories = stories.map {
        if (it.id == id) it.copy(title = title.trim(), text = text, approved = false, position = 0, revision = it.revision + 1) else it
    }).checked()
    fun approve(id: String): FamilyLibrary {
        val story = stories.first { it.id == id }
        require(story.complete) { "An unfinished draft cannot be approved." }
        require(StoryPolicy.validateDraft(story.text) == null && StoryPolicy.validateIdea(story.title) == null) { "The content screen held this draft back." }
        return copy(stories = stories.map { if (it.id == id) it.copy(approved = true) else it }).checked()
    }
    fun delete(id: String) = copy(stories = stories.filterNot { it.id == id }).checked()
    fun progress(id: String, position: Int) = copy(stories = stories.map {
        if (it.id == id && it.approved) it.copy(position = position.coerceIn(0, it.text.length)) else it
    }).checked()
}
