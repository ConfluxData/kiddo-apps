package com.confluxdata.storyshelf

import android.content.Intent
import android.app.PendingIntent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionError
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.*
import java.util.UUID

@UnstableApi
class StoryPlaybackService : MediaSessionService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaSession
    private val handler = Handler(Looper.getMainLooper())
    private var deadline = 0L
    private var autoplay = true
    private val sleep = Runnable { player.pause(); deadline = 0; publishTimer(); saveResume() }
    private val stopAudio: () -> Unit = { saveResume(); player.stop(); player.clearMediaItems() }
    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
        }
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player).setSessionActivity(openApp).setCallback(object : MediaSession.Callback {
            override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                if (controller.uid != applicationInfo.uid && !controller.isTrusted) return MediaSession.ConnectionResult.reject()
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                if (controller.uid == applicationInfo.uid) commands.add(SessionCommand(SLEEP, Bundle.EMPTY)).add(SessionCommand(AUTOPLAY, Bundle.EMPTY))
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                if (controller.uid != applicationInfo.uid) {
                    playerCommands.remove(Player.COMMAND_CHANGE_MEDIA_ITEMS).remove(Player.COMMAND_SET_MEDIA_ITEM)
                }
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands.build()).setAvailablePlayerCommands(playerCommands.build()).build()
            }
            override fun onCustomCommand(session: MediaSession, controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
                if (controller.uid != applicationInfo.uid || customCommand.customAction !in listOf(SLEEP, AUTOPLAY))
                    return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
                if (customCommand.customAction == AUTOPLAY) {
                    autoplay = args.getBoolean("enabled", true)
                    updateStoryBoundary(); publishTimer()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                val minutes = args.getInt("minutes")
                if (minutes !in listOf(0, 5, 10, 20, 30)) return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                handler.removeCallbacks(sleep)
                deadline = if (minutes == 0) 0 else SystemClock.elapsedRealtime() + minutes * 60_000L
                if (minutes > 0) handler.postDelayed(sleep, minutes * 60_000L)
                publishTimer()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            override fun onAddMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> {
                val result = SettableFuture.create<List<MediaItem>>()
                if (controller.uid != applicationInfo.uid || AudioGate.editing || mediaItems.size !in 1..3300) {
                    result.setException(IllegalStateException("Playback isn't available while the library changes.")); return result
                }
                val epoch = AudioGate.epoch
                scope.launch {
                    try {
                        val verified = withContext(Dispatchers.IO) {
                            val library = LibraryStore(this@StoryPlaybackService).read()
                            val cache = NarrationCache(this@StoryPlaybackService)
                            var queueProfile: String? = null
                            mediaItems.map { item ->
                                val pieces = item.mediaId.split('/')
                                require(pieces.size == 3)
                                UUID.fromString(pieces[2])
                                val narration = cache.read(pieces[0]) ?: error("Cached audio is missing. Tap Narrate again to recreate it.")
                                val index = pieces[1].toInt()
                                require(index in narration.durations.indices)
                                val story = library.stories.firstOrNull { it.id == narration.storyId && it.revision == narration.revision && it.approved && it.complete }
                                    ?: error("This story is no longer eligible for playback. Open it from the bookshelf again.")
                                val profile = library.profiles.first { it.id == story.profileId }
                                require(BundledCatalog.eligible(story, profile)) { "This bundled story isn't available for this profile." }
                                require(queueProfile == null || queueProfile == story.profileId) { "Stories from different profiles cannot share a queue." }
                                queueProfile = story.profileId
                                val queue = item.mediaMetadata.extras?.getString("queue")?.take(80)
                                require(DriveSnapshotCodec.validResume(library, ListeningResume(queue.orEmpty(), pieces[2], index, 0))) { "This queue no longer contains the story." }
                                if (queue != story.id) require(library.groups.any { group -> group.id == queue && group.profileId == story.profileId && group.entries.any { it.id == pieces[2] && it.storyId == story.id } })
                                MediaItem.Builder().setMediaId(item.mediaId).setUri(narration.file(index).toURI().toString())
                                    .setMediaMetadata(MediaMetadata.Builder().setTitle(story.title).setArtist("${getString(R.string.app_name)} · ${story.language.label}" + if (story.machineTranslated) " · Google automatic translation" else "")
                                        .setExtras(Bundle().apply {
                                            putString("queue", queue)
                                            putString("story", story.id); putString("profile", story.profileId)
                                            putLong("partDuration", narration.durations[index])
                                            putBoolean("lastPart", index == narration.durations.lastIndex)
                                            putBoolean("laterEntries", queue != story.id && library.resolve(queue.orEmpty()).lastOrNull()?.first?.id != pieces[2])
                                            putBoolean("machineTranslated", story.machineTranslated)
                                        }).build()).build()
                            }
                        }
                        check(!AudioGate.editing && epoch == AudioGate.epoch) { "The library changed. Select the story again." }
                        result.set(verified)
                    } catch (e: Exception) { result.setException(e) }
                }
                return result
            }
        }).build()
        AudioGate.stopPlayback = stopAudio
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && deadline > 0 && SystemClock.elapsedRealtime() >= deadline) {
                    handler.removeCallbacks(sleep); sleep.run()
                }
                saveResume()
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { updateStoryBoundary(); saveResume() }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) { updateStoryBoundary() }
        })
        scope.launch { while (isActive) { delay(5000); saveResume() } }
    }
    private fun saveResume() {
        val item = player.currentMediaItem ?: return
        val queue = item.mediaMetadata.extras?.getString("queue") ?: return
        if (player.playbackState == Player.STATE_ENDED && item.mediaMetadata.extras?.getBoolean("laterEntries", false) != true) {
            getSharedPreferences("listening-progress", MODE_PRIVATE).edit().remove("$queue/item").remove("$queue/position")
                .remove("$queue/entry").remove("$queue/part").apply()
            return
        }
        getSharedPreferences("listening-progress", MODE_PRIVATE).edit().putString("$queue/item", item.mediaId)
            .putString("$queue/entry", item.mediaId.substringAfterLast('/'))
            .putInt("$queue/part", item.mediaId.split('/').getOrNull(1)?.toIntOrNull() ?: 0)
            .putLong("$queue/position", player.currentPosition.coerceAtLeast(0)).apply()
    }
    private fun updateStoryBoundary() {
        player.pauseAtEndOfMediaItems = !autoplay && (player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("lastPart", false) ?: false)
    }
    private fun publishTimer() { session.setSessionExtras(Bundle().apply { putLong("sleepDeadline", deadline); putBoolean("autoplay", autoplay) }) }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        if (controllerInfo.uid == applicationInfo.uid || controllerInfo.isTrusted) session else null
    override fun onTaskRemoved(rootIntent: Intent?) {
        saveResume()
        if (!player.playWhenReady) stopSelf()
    }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null); saveResume()
        if (AudioGate.stopPlayback === stopAudio) AudioGate.stopPlayback = null
        scope.cancel(); player.release(); session.release(); super.onDestroy()
    }
    companion object { const val SLEEP = "com.confluxdata.storyshelf.SLEEP"; const val AUTOPLAY = "com.confluxdata.storyshelf.AUTOPLAY" }
}
