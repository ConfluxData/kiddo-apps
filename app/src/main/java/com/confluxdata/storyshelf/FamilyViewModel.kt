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
    val pinSet: Boolean = false, val parent: Boolean = false, val error: String? = null,
    val library: FamilyLibrary = FamilyLibrary(), val selectedProfile: String? = null,
)
class FamilyViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LibraryStore(application)
    private val pin = ParentPin(application)
    private val mutable = MutableStateFlow(FamilyState())
    val state = mutable.asStateFlow()
    private var session = 0
    private val writes = Mutex()
    init { reload() }
    fun reload() {
        if (mutable.value.saving) return
        mutable.value = mutable.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val library = withContext(Dispatchers.IO) { store.read() }
                mutable.value = mutable.value.copy(library = library, ready = true,
                    pinSet = pin.configured(), selectedProfile = library.profiles.firstOrNull()?.id)
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(ready = false, error = "Your library couldn't be opened. Existing files have been preserved. Free some space or retry.")
            } finally { mutable.value = mutable.value.copy(loading = false) }
        }
    }
    fun lock() { session++; mutable.value = mutable.value.copy(parent = false, error = null) }
    fun clearError() { mutable.value = mutable.value.copy(error = null) }
    fun unlock(value: String, confirmation: String? = null, change: Boolean = false) {
        if (mutable.value.saving || !mutable.value.ready || (change && !mutable.value.parent)) return
        val attempt = session
        mutable.value = mutable.value.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (!pin.configured() || change) {
                        require(value == confirmation) { "The two PINs must match." }; pin.set(value)
                    } else pin.verify(value)
                }
                if (attempt == session) mutable.value = mutable.value.copy(parent = true, pinSet = true)
                else mutable.value = mutable.value.copy(pinSet = pin.configured())
            } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message ?: "PIN could not be checked.") }
            finally { mutable.value = mutable.value.copy(saving = false) }
        }
    }
    fun selectProfile(id: String) {
        if (mutable.value.library.profiles.any { it.id == id }) mutable.value = mutable.value.copy(selectedProfile = id)
    }
    private fun update(parentRequired: Boolean = true, done: () -> Unit = {}, transform: (FamilyLibrary) -> FamilyLibrary) {
        val requested = mutable.value
        if (!requested.ready || requested.loading || (parentRequired && (!requested.parent || requested.saving))) return
        viewModelScope.launch {
            writes.withLock {
            val current = mutable.value
            if (parentRequired && !current.parent) return@withLock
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
                mutable.value = mutable.value.copy(library = updated, error = if (cleanupFailed)
                    "Library saved. Old cached audio needs attention; clear cached narration in parent Settings." else null)
                done()
            } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message ?: "Could not save. Your previous library is unchanged.") }
            finally { if (audioChange) AudioGate.finish(); mutable.value = mutable.value.copy(saving = false) }
            }
        }
    }
    fun addProfile(name: String, avatar: Int) = update { it.addProfile(name, avatar) }
    fun saveDraft(profile: String, draft: StoryDraft, done: () -> Unit) = update(done = done) {
        val first = draft.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.removePrefix("#")?.trim()
        it.saveDraft(profile, first?.take(100)?.takeIf(String::isNotBlank) ?: "A little adventure", draft.text, draft.complete)
    }
    fun edit(id: String, title: String, text: String, done: () -> Unit) = update(done = done) { it.edit(id, title, text) }
    fun importStory(profile: String, title: String, text: String, englishConfirmed: Boolean, done: () -> Unit) =
        update(done = done) { it.importStory(profile, title, text, englishConfirmed) }
    fun approve(id: String) = update { it.approve(id) }
    fun delete(id: String) = update { it.delete(id) }
    fun progress(id: String, offset: Int) = update(parentRequired = false) { it.progress(id, offset) }
    fun appearance(size: Int, theme: String) = update(parentRequired = false) {
        it.copy(fontSize = size.coerceIn(16, 32), appearance = theme).checked()
    }
    fun createGroup(profile: String, title: String, kind: GroupKind) = update { it.createGroup(profile, title, kind) }
    fun deleteGroup(id: String) = update { it.deleteGroup(id) }
    fun addToGroup(group: String, story: String) = update { it.addToGroup(group, story) }
    fun removeEntry(group: String, entry: String) = update { it.removeEntry(group, entry) }
    fun moveEntry(group: String, entry: String, direction: Int) = update { it.moveEntry(group, entry, direction) }
    fun readingGroup(group: String, entry: String) = update(parentRequired = false) { it.readingGroup(group, entry) }
}
