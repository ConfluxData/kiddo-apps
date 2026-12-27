package com.confluxdata.storyshelf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FamilyState(
    val loading: Boolean = true, val saving: Boolean = false, val ready: Boolean = false,
    val error: String? = null, val library: FamilyLibrary = FamilyLibrary(), val selectedProfile: String? = null,
)
class FamilyViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LibraryStore(application)
    private val snapshots = LocalSnapshotStore(application)
    private val mutable = MutableStateFlow(FamilyState())
    val state = mutable.asStateFlow()
    private val writes = Mutex()
    init { reload() }
    fun reload() {
        if (mutable.value.saving) return
        mutable.value = mutable.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val library = withContext(Dispatchers.IO) { snapshots.recover(store); store.read() }
                mutable.value = mutable.value.copy(library = library, ready = true,
                    selectedProfile = library.profiles.firstOrNull()?.id)
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(ready = false, error = "Your library couldn't be opened. Existing files have been preserved. Free some space or retry.")
            } finally { mutable.value = mutable.value.copy(loading = false) }
        }
    }
    fun clearError() { mutable.value = mutable.value.copy(error = null) }
    fun selectProfile(id: String) {
        if (!mutable.value.saving && mutable.value.library.profiles.any { it.id == id })
            mutable.value = mutable.value.copy(selectedProfile = id, error = null)
    }
    private fun update(done: () -> Unit = {}, allowQueued: Boolean = false, transform: (FamilyLibrary) -> FamilyLibrary) {
        if (!mutable.value.ready || mutable.value.loading || (!allowQueued && mutable.value.saving)) return
        viewModelScope.launch {
            writes.withLock {
                val current = mutable.value
                mutable.value = current.copy(saving = true, error = null)
                var audioChange = false
                try {
                    val updated = transform(current.library)
                    audioChange = AudioGate.begin(current.library, updated)
                    if (audioChange) AudioGate.awaitPreparation?.invoke()
                    val cleanupFailed = withContext(Dispatchers.IO) {
                        if (updated != current.library) store.write(updated)
                        audioChange && runCatching { NarrationCache(getApplication()).prune(updated) }.isFailure
                    }
                    mutable.value = mutable.value.copy(library = updated,
                        selectedProfile = mutable.value.selectedProfile?.takeIf { id -> updated.profiles.any { it.id == id } }
                            ?: updated.profiles.firstOrNull()?.id,
                        error = if (cleanupFailed) "Library saved. Clear old cached narration in Settings when convenient." else null)
                    // Callers may start playback of a newly persisted catalog queue.
                    if (audioChange) { AudioGate.finish(); audioChange = false }
                    mutable.value = mutable.value.copy(saving = false)
                    done()
                } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message ?: "Could not save. Your previous library is unchanged.") }
                finally { if (audioChange) AudioGate.finish(); mutable.value = mutable.value.copy(saving = false) }
            }
        }
    }
    fun saveProfile(id: String?, name: String, avatar: Int, from: Int, to: Int, done: () -> Unit) = update(done) {
        it.saveProfile(id, name, avatar, from, to)
    }
    fun deleteProfile(id: String, done: () -> Unit) = update(done) { it.deleteProfile(id) }
    fun saveGenerated(draft: StoryDraft, done: (String) -> Unit) = update(done = {
        mutable.value = mutable.value.copy(selectedProfile = draft.guidance?.profileId ?: mutable.value.selectedProfile)
        done(draft.id)
    }, allowQueued = true) { library ->
        if (library.stories.any { it.id == draft.id }) library else {
            val guidance = requireNotNull(draft.guidance) { "Choose a profile and generate again." }.checked()
            val child = library.profiles.firstOrNull { it.id == guidance.profileId } ?: error("The profile no longer exists.")
            require(child.ageFrom == guidance.ageFrom && child.ageTo == guidance.ageTo) { "The profile's age range changed. Generate again." }
            val first = draft.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.removePrefix("#")?.trim()
            library.publish(child.id, first?.take(100)?.takeIf(String::isNotBlank) ?: "A little adventure",
                draft.text, guidance.language, StorySource.GENERATED, draft.complete, draft.id, draft.machineTranslated)
        }
    }
    fun bringStory(profile: String, title: String, text: String, language: StoryLanguage, editId: String?, done: (String) -> Unit) {
        val id = editId ?: java.util.UUID.randomUUID().toString()
        update(done = { done(id) }) { it.publish(profile, title, text, language, StorySource.PASTED, id = id) }
    }
    fun delete(id: String, done: () -> Unit = {}) = update(done) { it.delete(id) }
    fun saveCatalog(profile: String, catalog: String, language: StoryLanguage, done: (SavedStory) -> Unit) = update(done = {
        done(mutable.value.library.stories.first { it.id == BundledCatalog.story(catalog).savedId(profile, language) })
    }) { BundledCatalog.save(it, profile, listOf(catalog), language) }
    fun saveCatalogCollection(profile: String, collection: String, language: StoryLanguage, done: (FamilyLibrary, StoryGroup) -> Unit) = update(done = {
        val library = mutable.value.library
        done(library, library.groups.first { it.id == BundledCatalog.groupId(profile, collection, language) })
    }) { BundledCatalog.saveCollection(it, profile, collection, language) }
    fun progress(id: String, offset: Int) = update(allowQueued = true) { it.progress(id, offset) }
    fun appearance(size: Int, theme: String) = update { it.copy(fontSize = size.coerceIn(16, 32), appearance = theme).checked() }
    fun readerStyle(font: String, spacing: String) = update { it.copy(readerFont = font, readerSpacing = spacing).checked() }
    fun catalogLanguage(language: StoryLanguage, done: () -> Unit = {}) = update(done = done, allowQueued = true) {
        it.copy(catalogLanguage = language).checked()
    }
    fun autoplay(enabled: Boolean) = update(allowQueued = true) { it.copy(autoplay = enabled).checked() }
    fun createGroup(profile: String, title: String, kind: GroupKind) = update { it.createGroup(profile, title, kind) }
    fun deleteGroup(id: String) = update { it.deleteGroup(id) }
    fun addToGroup(group: String, story: String) = update { it.addToGroup(group, story) }
    fun removeEntry(group: String, entry: String) = update { it.removeEntry(group, entry) }
    fun moveEntry(group: String, entry: String, direction: Int) = update { it.moveEntry(group, entry, direction) }
    fun readingGroup(group: String, entry: String) = update { it.readingGroup(group, entry) }
    fun snapshot(): DriveSnapshot = snapshots.capture(mutable.value.library)
    fun hasRestoreUndo() = snapshots.hasUndo()
    fun previousSnapshot() = snapshots.undo()
    fun restoreSnapshot(remote: DriveSnapshot, expected: String, done: () -> Unit) {
        if (!mutable.value.ready || mutable.value.saving) return
        viewModelScope.launch {
            writes.withLock {
                val current = mutable.value
                mutable.value = current.copy(saving = true, error = null)
                var audioChange = false
                try {
                    val before = withContext(Dispatchers.IO) { snapshot() }
                    require(withContext(Dispatchers.IO) { DriveSnapshotCodec.fingerprint(before) == expected }) { "Your local library changed. Reload the backup preview and try again." }
                    val next = withContext(Dispatchers.IO) { DriveSnapshotCodec.forRestore(remote, before.library) }
                    audioChange = AudioGate.begin(current.library, next.library)
                    // Even an empty restore must stop any in-flight narration before applying progress.
                    if (!audioChange) AudioGate.invalidate()
                    AudioGate.awaitPreparation?.invoke()
                    withContext(Dispatchers.IO) {
                        snapshots.prepare(before, next)
                        snapshots.recover(store)
                        runCatching { NarrationCache(getApplication()).prune(next.library) }
                    }
                    mutable.value = mutable.value.copy(library = next.library, selectedProfile = next.library.profiles.firstOrNull()?.id)
                    done()
                } catch (e: Exception) {
                    mutable.value = mutable.value.copy(ready = !snapshots.hasPending(),
                        error = if (snapshots.hasPending()) "Restore was interrupted. Both copies are retained; tap Retry to finish restoring."
                        else e.message ?: "Backup could not be restored. Local stories are unchanged.")
                } finally { if (audioChange) AudioGate.finish(); mutable.value = mutable.value.copy(saving = false) }
            }
        }
    }
}
