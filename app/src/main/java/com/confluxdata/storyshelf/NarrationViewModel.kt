package com.confluxdata.storyshelf

import android.app.Application
import android.content.ComponentName
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ListeningState(
    val connected: Boolean = false, val preparing: Boolean = false, val status: String = "",
    val error: String? = null, val title: String = "", val playing: Boolean = false,
    val position: Long = 0, val duration: Long = 0, val speed: Float = 1f,
    val sleepSeconds: Long = 0, val hasAudio: Boolean = false,
    val machineTranslated: Boolean = false,
    val storyId: String = "", val profileId: String = "",
    val queue: List<QueueStory> = emptyList(), val queueIndex: Int = 0, val autoplay: Boolean = true,
)
@UnstableApi
class NarrationViewModel(application: Application) : AndroidViewModel(application) {
    private val mutable = MutableStateFlow(ListeningState())
    val state = mutable.asStateFlow()
    private val cache = NarrationCache(application)
    private var controller: MediaController? = null
    private val future = MediaController.Builder(application, SessionToken(application,
        ComponentName(application, StoryPlaybackService::class.java))).buildAsync()
    private var task: Job? = null
    private val cancelPending: () -> Unit = { task?.cancel() }
    private val awaitPending: suspend () -> Unit = { task?.cancelAndJoin(); Unit }
    init {
        AudioGate.cancelPreparation = cancelPending
        AudioGate.awaitPreparation = awaitPending
        future.addListener({
            try {
                controller = future.get().also { player -> player.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) { refresh() }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        mutable.value = mutable.value.copy(error = "Audio couldn't be played. Tap Narrate to recreate missing audio, or check the offline voice in Settings.")
                    }
                }) }
                refresh()
            } catch (_: Exception) { mutable.value = mutable.value.copy(error = "The audio player couldn't connect. Close and reopen BookBunny to retry.") }
        }, application.mainExecutor)
        viewModelScope.launch { while (isActive) { delay(500); refresh() } }
    }
    private fun refresh() {
        val player = controller ?: return
        val deadline = player.sessionExtras.getLong("sleepDeadline")
        val parts = parts(player)
        val queue = StoryQueue.stories(parts)
        val index = StoryQueue.current(parts, player.currentMediaItemIndex).coerceAtLeast(0)
        mutable.value = mutable.value.copy(connected = true, title = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty(),
            playing = player.isPlaying, position = StoryQueue.position(parts, player.currentMediaItemIndex, player.currentPosition),
            duration = queue.getOrNull(index)?.duration ?: 0,
            speed = player.playbackParameters.speed, sleepSeconds = if (deadline > 0) ((deadline - SystemClock.elapsedRealtime()) / 1000).coerceAtLeast(0) else 0,
            hasAudio = player.mediaItemCount > 0,
            machineTranslated = player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("machineTranslated", false) ?: false,
            storyId = player.currentMediaItem?.mediaMetadata?.extras?.getString("story").orEmpty(),
            profileId = player.currentMediaItem?.mediaMetadata?.extras?.getString("profile").orEmpty(), queue = queue, queueIndex = index,
            autoplay = player.sessionExtras.getBoolean("autoplay", true))
    }
    private fun parts(player: Player): List<QueuePart> = (0 until player.mediaItemCount).map { index ->
        val item = player.getMediaItemAt(index)
        QueuePart(item.mediaId.substringAfterLast('/'), item.mediaMetadata.extras?.getString("story").orEmpty(),
            item.mediaMetadata.title?.toString().orEmpty(), item.mediaMetadata.extras?.getLong("partDuration", 1)?.coerceAtLeast(1) ?: 1)
    }
    fun narrate(library: FamilyLibrary, profile: String, story: SavedStory) = start(library, profile, story.id,
        listOf(StoryEntry(id = story.id, storyId = story.id) to story))
    fun narrateGroup(library: FamilyLibrary, group: StoryGroup) = start(library, group.profileId, group.id, library.resolve(group.id))
    private fun start(library: FamilyLibrary, profile: String, queue: String, entries: List<Pair<StoryEntry, SavedStory>>) {
        val player = controller ?: run {
            mutable.value = mutable.value.copy(error = "The audio player isn't connected yet. Try Listen again in a moment, or reopen BookBunny.")
            return
        }
        if ((task?.isActive == true && mutable.value.preparing) || AudioGate.editing) return
        if (entries.isEmpty() || entries.any { (_, story) -> library.shelf(profile).none { it.id == story.id && it.revision == story.revision } }) {
            mutable.value = mutable.value.copy(error = "This queue has no stories ready to narrate."); return
        }
        val previous = task
        previous?.cancel()
        player.pause()
        autoplay(library.autoplay)
        val epoch = AudioGate.epoch
        val prefs = getApplication<Application>().getSharedPreferences("listening-progress", Application.MODE_PRIVATE)
        val last = prefs.getString("$queue/item", null)
        val stableEntry = prefs.getString("$queue/entry", null) ?: last?.substringAfterLast('/')
        val stablePart = prefs.getInt("$queue/part", 0)
        val resumePosition = prefs.getLong("$queue/position", 0).coerceAtLeast(0)
        val resumeStory = entries.indexOfFirst { it.first.id == stableEntry }.coerceAtLeast(0)
        mutable.value = mutable.value.copy(preparing = true, error = null, status = "Checking matching offline voices…")
        task = viewModelScope.launch {
            var started = false
            try {
                previous?.join()
                mutable.value = mutable.value.copy(preparing = true, error = null, status = "Checking matching offline voices…")
                val prepared = mutableListOf<MediaItem>()
                cache.render(entries.map { it.second }, progress = { message ->
                    withContext(Dispatchers.Main.immediate) { mutable.value = mutable.value.copy(status = message) }
                }, storyReady = { narration, storyIndex ->
                    withContext(Dispatchers.Main.immediate) {
                        ensureActive()
                        check(epoch == AudioGate.epoch && !AudioGate.editing) { "The library changed. Select the story again." }
                        val entry = entries[storyIndex].first
                        val items = narration.durations.indices.map { index -> MediaItem.Builder()
                            .setMediaId("${narration.key}/$index/${entry.id}")
                            .setMediaMetadata(MediaMetadata.Builder().setExtras(Bundle().apply { putString("queue", queue) }).build()).build() }
                        prepared += items
                        if (!started && storyIndex >= resumeStory) {
                            val resume = StoryQueue.resume(prepared.map { it.mediaId }, last, stableEntry, stablePart, resumePosition)
                            player.setMediaItems(prepared.toList(), resume.first, resume.second)
                            player.prepare(); player.play(); started = true
                            mutable.value = mutable.value.copy(preparing = false)
                        } else if (started) {
                            val nextIndex = player.mediaItemCount
                            val awaitingNext = player.playbackState == Player.STATE_ENDED && player.playWhenReady
                            player.addMediaItems(items)
                            if (awaitingNext) { player.seekTo(nextIndex, 0); player.prepare(); player.play() }
                        }
                    }
                })
                mutable.value = mutable.value.copy(status = "Offline narration ready")
            } catch (e: CancellationException) {
                mutable.value = mutable.value.copy(status = if (started) "Remaining audio preparation stopped. Prepared stories can still play."
                    else if (e is TimeoutCancellationException) "Audio preparation timed out. Try a shorter story." else "Audio preparation stopped. Tap Narrate to retry.")
            } catch (e: Exception) {
                mutable.value = mutable.value.copy(error = e.message ?: "Offline narration couldn't be prepared.")
            } finally { mutable.value = mutable.value.copy(preparing = false) }
        }
    }
    fun background() { if (mutable.value.preparing) task?.cancel() }
    fun cancelPreparation() { task?.cancel() }
    fun toggle() { controller?.let {
        if (it.isPlaying) it.pause() else {
            if (it.playbackState == Player.STATE_ENDED) it.seekToDefaultPosition(0)
            it.play()
        }
    } }
    fun stop() { task?.cancel(); controller?.stop(); controller?.clearMediaItems(); refresh() }
    fun seek(position: Long) { controller?.let { player ->
        StoryQueue.seek(parts(player), player.currentMediaItemIndex, position)?.let { player.seekTo(it.first, it.second) }
    } }
    fun skip(next: Boolean) { controller?.let { player ->
        val parts = parts(player)
        val stories = StoryQueue.stories(parts)
        val current = StoryQueue.current(parts, player.currentMediaItemIndex)
        val target = if (next) current + 1 else if (mutable.value.position > 3000) current else current - 1
        stories.getOrNull(target.coerceAtLeast(0))?.let { player.seekTo(it.firstPart, 0) }
    } }
    fun selectEntry(entry: String) { controller?.let { player ->
        StoryQueue.stories(parts(player)).firstOrNull { it.entryId == entry }?.let { player.seekTo(it.firstPart, 0); player.play() }
    } }
    fun autoplay(enabled: Boolean) { controller?.sendCustomCommand(SessionCommand(StoryPlaybackService.AUTOPLAY, Bundle.EMPTY), Bundle().apply { putBoolean("enabled", enabled) }) }
    fun speed(speed: Float) { if (speed in listOf(.75f, 1f, 1.25f, 1.5f)) controller?.setPlaybackSpeed(speed) }
    fun timer(minutes: Int) { controller?.sendCustomCommand(SessionCommand(StoryPlaybackService.SLEEP, Bundle.EMPTY), Bundle().apply { putInt("minutes", minutes) }) }
    fun clearCache() {
        if (task?.isActive == true) {
            mutable.value = mutable.value.copy(error = "Audio is still being prepared. Stop playback before clearing cached audio."); return
        }
        val previous = task
        AudioGate.invalidate(); stop()
        task = viewModelScope.launch {
            mutable.value = mutable.value.copy(preparing = true, error = null, status = "Clearing cached audio…")
            try { previous?.join(); withContext(Dispatchers.IO) { cache.clear() }; mutable.value = mutable.value.copy(status = "Cached audio cleared. Stories are unchanged.") }
            catch (_: Exception) { mutable.value = mutable.value.copy(error = "Some audio couldn't be cleared. Retry after playback stops.") }
            finally { mutable.value = mutable.value.copy(preparing = false) }
        }
    }
    override fun onCleared() {
        task?.cancel()
        if (AudioGate.cancelPreparation === cancelPending) AudioGate.cancelPreparation = null
        if (AudioGate.awaitPreparation === awaitPending) AudioGate.awaitPreparation = null
        MediaController.releaseFuture(future); super.onCleared()
    }
}
