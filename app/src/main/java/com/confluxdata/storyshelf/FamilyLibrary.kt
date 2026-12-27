package com.confluxdata.storyshelf

import java.util.UUID

data class ChildProfile(val id: String = UUID.randomUUID().toString(), val name: String, val avatar: Int = 0,
    val ageFrom: Int? = null, val ageTo: Int? = null) {
    val ageLabel get() = if (ageFrom == null) "Add age range" else "Ages $ageFrom–$ageTo"
}
enum class StorySource { GENERATED, PASTED, BUNDLED }
data class SavedStory(
    val id: String = UUID.randomUUID().toString(), val profileId: String,
    val title: String, val text: String, val approved: Boolean = false,
    val complete: Boolean = true, val position: Int = 0, val revision: Int = 1,
    val source: StorySource = StorySource.GENERATED,
    val language: StoryLanguage = StoryLanguage.ENGLISH,
    val machineTranslated: Boolean = false,
    val catalogId: String? = null,
)
enum class GroupKind { COLLECTION, PLAYLIST }
data class StoryEntry(val id: String = UUID.randomUUID().toString(), val storyId: String)
data class StoryGroup(
    val id: String = UUID.randomUUID().toString(), val profileId: String, val title: String,
    val kind: GroupKind, val entries: List<StoryEntry> = emptyList(), val readingEntry: String? = null,
)
data class FamilyLibrary(
    val profiles: List<ChildProfile> = emptyList(), val stories: List<SavedStory> = emptyList(),
    val fontSize: Int = 22, val appearance: String = "Sepia",
    val groups: List<StoryGroup> = emptyList(),
    val readerFont: String = "Book serif", val readerSpacing: String = "Comfortable",
    val catalogLanguage: StoryLanguage = StoryLanguage.ENGLISH, val autoplay: Boolean = true,
) {
    fun checked(): FamilyLibrary {
        require(profiles.size <= 3) { "A family can have up to three profiles." }
        require(profiles.map { it.id }.distinct().size == profiles.size)
        require(stories.map { it.id }.distinct().size == stories.size)
        require(profiles.all { it.name.isNotBlank() && it.name.length <= 24 && it.avatar in 0..2 })
        require(profiles.all { (it.ageFrom == null && it.ageTo == null) ||
            (it.ageFrom != null && it.ageTo != null && it.ageFrom in 1..17 && it.ageTo in it.ageFrom..17) })
        require(fontSize in 16..32 && appearance in listOf("Light", "Sepia", "Dark"))
        require(readerFont in listOf("Book serif", "Simple sans serif") && readerSpacing in listOf("Compact", "Comfortable", "Roomy"))
        require(catalogLanguage in BundledCatalog.languages)
        require(stories.all { s -> profiles.any { it.id == s.profileId } && s.title.length in 1..100 &&
            s.text.length in 1..1_000_000 && s.position in 0..s.text.length && s.revision > 0 && (!s.approved || s.complete) &&
            ((s.source == StorySource.BUNDLED && !s.catalogId.isNullOrBlank()) || (s.source != StorySource.BUNDLED && s.catalogId == null)) })
        require(groups.size <= 100 && groups.map { it.id }.distinct().size == groups.size)
        require(groups.all { g ->
            profiles.any { it.id == g.profileId } && g.title.isNotBlank() && g.title.length <= 60 &&
                g.entries.size <= (if (BundledCatalog.isCollection(g)) 64 else 30) && g.entries.map { it.id }.distinct().size == g.entries.size &&
                g.entries.all { e -> stories.any { it.id == e.storyId && it.profileId == g.profileId } } &&
                (g.readingEntry == null || g.entries.any { it.id == g.readingEntry }) &&
                (g.kind == GroupKind.PLAYLIST || g.entries.map { it.storyId }.distinct().size == g.entries.size)
        }) { "A collection contains invalid or cross-profile entries." }
        return this
    }
    fun addProfile(name: String, avatar: Int): FamilyLibrary {
        require(profiles.size < 3) { "You already have three profiles." }
        return copy(profiles = profiles + ChildProfile(name = name.trim(), avatar = avatar)).checked()
    }
    fun saveProfile(id: String?, name: String, avatar: Int, from: Int, to: Int): FamilyLibrary {
        require(from in 1..17 && to in from..17) { "Use an age range from 1 to 17, with the end age at least the start age." }
        if (id == null) {
            require(profiles.size < 3) { "You already have three profiles." }
            return copy(profiles = profiles + ChildProfile(name = name.trim(), avatar = avatar, ageFrom = from, ageTo = to)).checked()
        }
        val old = profiles.first { it.id == id }
        val next = old.copy(name = name.trim(), avatar = avatar, ageFrom = from, ageTo = to)
        val ageChanged = old.ageFrom != from || old.ageTo != to
        return copy(profiles = profiles.map { if (it.id == id) next else it }, stories = stories.map { s ->
            if (s.profileId != id || !ageChanged) s else s.copy(revision = s.revision + 1,
                approved = s.approved && BundledCatalog.eligible(s, next) && PublicationPolicy.issue(s.title, s.text, s.source, s.complete, next, s.language) == null)
        }).checked()
    }
    fun deleteProfile(id: String) = copy(profiles = profiles.filterNot { it.id == id },
        stories = stories.filterNot { it.profileId == id }, groups = groups.filterNot { it.profileId == id }).checked()
    /** Since schema 4, approved is a legacy field name for exact-revision content eligibility. */
    fun publish(profile: String, title: String, rawText: String, language: StoryLanguage,
        source: StorySource, complete: Boolean = true, id: String? = null, machineTranslated: Boolean = false): FamilyLibrary {
        val child = profiles.firstOrNull { it.id == profile } ?: error("Choose a profile first.")
        val text = rawText.replace("\r\n", "\n").replace('\r', '\n')
        if (source == StorySource.PASTED) require(rawText.length <= StoryPolicy.MAX_PASTED_STORY) { "Keep imported stories to 100,000 characters." }
        val issue = PublicationPolicy.issue(title.trim(), text, source, complete, child, language)
        require(issue == null) { issue ?: "The content check couldn't finish." }
        val existing = id?.let { wanted -> stories.firstOrNull { it.id == wanted } }
        require(source != StorySource.BUNDLED && existing?.source != StorySource.BUNDLED) { "Bundled stories are read-only. Bring a separate story to make your own edition." }
        require(existing == null || existing.profileId == profile) { "This story belongs to another profile." }
        val saved = if (existing == null) SavedStory(id = id ?: UUID.randomUUID().toString(), profileId = profile,
            title = title.trim(), text = text, approved = true, source = source, language = language, machineTranslated = machineTranslated)
        else existing.copy(title = title.trim(), text = text, approved = true, complete = true, position = 0,
            revision = existing.revision + 1, source = source, language = language,
            machineTranslated = existing.machineTranslated || machineTranslated)
        return copy(stories = if (existing == null) stories + saved else stories.map { if (it.id == id) saved else it }).checked()
    }
    fun shelf(profile: String) = stories.filter { story -> story.profileId == profile && story.approved && story.complete &&
        (story.source != StorySource.BUNDLED || profiles.firstOrNull { it.id == profile }?.let { BundledCatalog.eligible(story, it) } == true) }
    fun saveDraft(profile: String, title: String, text: String, complete: Boolean): FamilyLibrary =
        copy(stories = stories + SavedStory(profileId = profile, title = title.trim(), text = text, complete = complete)).checked()
    fun importStory(profile: String, title: String, rawText: String, englishConfirmed: Boolean): FamilyLibrary {
        require(englishConfirmed) { "Confirm the story is in English. Other import languages aren't supported yet." }
        require(rawText.length <= StoryPolicy.MAX_PASTED_STORY) { "Keep pasted stories to 100,000 characters." }
        val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n')
        val issue = StoryPolicy.validatePasted(title.trim(), normalized)
        require(issue == null) { issue ?: "Invalid story text." }
        return copy(stories = stories + SavedStory(profileId = profile, title = title.trim(), text = normalized,
            source = StorySource.PASTED)).checked()
    }
    fun edit(id: String, title: String, text: String): FamilyLibrary = copy(stories = stories.map {
        if (it.id == id) it.copy(title = title.trim(), text = text, approved = false, position = 0, revision = it.revision + 1) else it
    }).checked()
    fun approve(id: String): FamilyLibrary {
        val story = stories.first { it.id == id }
        if (story.source == StorySource.BUNDLED) require(BundledCatalog.eligible(story, profiles.first { it.id == story.profileId })) { "The bundled edition or age range doesn't match." }
        require(story.complete) { "An unfinished draft cannot be approved." }
        val issue = if (story.source == StorySource.PASTED) StoryPolicy.validatePasted(story.title, story.text)
            else StoryPolicy.validateDraft(story.text) ?: StoryPolicy.validateIdea(story.title)
        require(issue == null) { "The content screen held this draft back. $issue" }
        return copy(stories = stories.map { if (it.id == id) it.copy(approved = true) else it }).checked()
    }
    fun delete(id: String) = copy(stories = stories.filterNot { it.id == id }, groups = groups.map { g ->
        val kept = g.entries.filterNot { it.storyId == id }
        g.copy(entries = kept, readingEntry = g.readingEntry?.takeIf { item -> kept.any { it.id == item } })
    }).checked()
    fun progress(id: String, position: Int) = copy(stories = stories.map {
        if (it.id == id && it.approved) it.copy(position = position.coerceIn(0, it.text.length)) else it
    }).checked()
    fun createGroup(profile: String, title: String, kind: GroupKind) = copy(groups = groups +
        StoryGroup(profileId = profile, title = title.trim(), kind = kind)).checked()
    fun deleteGroup(id: String) = copy(groups = groups.filterNot { it.id == id }).checked()
    fun addToGroup(groupId: String, storyId: String): FamilyLibrary {
        val group = groups.first { it.id == groupId }
        require(!BundledCatalog.isCollection(group)) { "Included collections keep their published order. Make a playlist for your own order." }
        require(shelf(group.profileId).any { it.id == storyId }) { "Only an approved story from this profile can be added." }
        return copy(groups = groups.map { if (it.id == groupId) it.copy(entries = it.entries + StoryEntry(storyId = storyId)) else it }).checked()
    }
    fun removeEntry(groupId: String, entryId: String): FamilyLibrary {
        require(groups.none { it.id == groupId && BundledCatalog.isCollection(it) }) { "Included collections keep their published order. Make a playlist for your own order." }
        return copy(groups = groups.map {
        if (it.id == groupId) it.copy(entries = it.entries.filterNot { e -> e.id == entryId },
            readingEntry = it.readingEntry?.takeUnless { id -> id == entryId }) else it
        }).checked()
    }
    fun moveEntry(groupId: String, entryId: String, direction: Int): FamilyLibrary {
        require(direction == -1 || direction == 1)
        require(groups.none { it.id == groupId && BundledCatalog.isCollection(it) }) { "Included collections keep their published order. Make a playlist for your own order." }
        return copy(groups = groups.map { g ->
            if (g.id != groupId) g else {
                val index = g.entries.indexOfFirst { it.id == entryId }
                val target = index + direction
                if (index < 0 || target !in g.entries.indices) g else {
                    val reordered = g.entries.toMutableList()
                    java.util.Collections.swap(reordered, index, target)
                    g.copy(entries = reordered)
                }
            }
        }).checked()
    }
    fun resolve(groupId: String): List<Pair<StoryEntry, SavedStory>> {
        val group = groups.firstOrNull { it.id == groupId } ?: return emptyList()
        val approved = shelf(group.profileId).associateBy { it.id }
        return group.entries.mapNotNull { e -> approved[e.storyId]?.let { e to it } }
    }
    fun readingGroup(groupId: String, entryId: String): FamilyLibrary {
        require(resolve(groupId).any { it.first.id == entryId })
        return copy(groups = groups.map { if (it.id == groupId) it.copy(readingEntry = entryId) else it }).checked()
    }
}
