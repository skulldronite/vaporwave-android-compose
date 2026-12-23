package com.vui.vaporwave.ui.playback

import android.app.Application
import android.os.Bundle
import androidx.compose.runtime.Stable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.SessionCommand
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.service.PlaybackCommands
import com.vui.vaporwave.service.PlaybackHost
import com.vui.vaporwave.ui.state.LibraryState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val QUEUE_LOAD_TIMEOUT_MS = 3_000L
private const val QUEUE_LOAD_POLL_MS = 20L

/**
 * The playback queue: building it from a list of tracks, mirroring the player's own queue for the
 * UI, and the "Add to Queue" and reorder operations (which the service carries out).
 */
@Stable
class QueueController(
    private val application: Application,
    private val scope: CoroutineScope,
    private val player: PlayerConnection,
    private val library: LibraryState,
    private val state: PlaybackState,
    private val queueBuildDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    // The playback queue in the order it will play (shuffled order while shuffle is on), rebuilt
    // from the player's own timeline whenever that, the shuffle mode or the current item changes.
    private val _queue = MutableStateFlow<List<QueueEntry>>(emptyList())
    val queue: StateFlow<List<QueueEntry>> = _queue.asStateFlow()

    private val mediaItems = QueueMediaItems()

    private var loadJob: Job? = null

    /**
     * Resolves the current track from whatever the session is already sitting on, same id lookup
     * onMediaItemTransition uses -- but with a fallback: the library lookups may still be empty at
     * connect time (the library scan runs concurrently and can finish either before or after
     * this), so build a placeholder directly from the media item's own embedded metadata (set when
     * it was originally queued) rather than showing nothing. Once the scan does finish, the
     * ViewModel upgrades this placeholder to the real AudioTrack.
     */
    fun restoreCurrentTrackFromPlayer(connected: Player) {
        val mediaItem = connected.currentMediaItem ?: return
        state.currentTrackFlow.value = trackForMediaItem(mediaItem, connected.duration.coerceAtLeast(0L)) ?: return
    }

    /**
     * The library track for a media item, or -- when it isn't in the library (yet) -- a placeholder
     * built from the item's own embedded metadata.
     */
    fun trackForMediaItem(
        mediaItem: MediaItem,
        durationMs: Long,
    ): AudioTrack? =
        mediaItem.mediaId.toLongOrNull()?.let {
            library.trackById[it] ?: library.externalTrackById[it] ?: placeholderTrack(it, mediaItem, durationMs)
        }

    fun refreshQueue(connected: Player) {
        val timeline = connected.currentTimeline
        if (timeline.isEmpty) {
            _queue.value = emptyList()
            return
        }
        val shuffle = connected.shuffleModeEnabled
        val currentIndex = connected.currentMediaItemIndex
        val entries = ArrayList<QueueEntry>(timeline.windowCount)
        var index = timeline.getFirstWindowIndex(shuffle)
        while (index != C.INDEX_UNSET) {
            val mediaItem = connected.getMediaItemAt(index)
            val track = trackForMediaItem(mediaItem, 0L)
            if (track != null) {
                entries.add(
                    QueueEntry(
                        key =
                            mediaItem.mediaMetadata.extras
                                ?.getLong(PlaybackCommands.EXTRA_QUEUE_UID, 0L)
                                ?.takeIf { it != 0L }
                                ?: -(index + 1L),
                        mediaItemIndex = index,
                        track = track,
                        isCurrent = index == currentIndex,
                        isUserQueued =
                            mediaItem.mediaMetadata.extras
                                ?.getBoolean(PlaybackCommands.EXTRA_USER_QUEUED) == true,
                    ),
                )
            }
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
        }
        _queue.value = entries
    }

    /**
     * The current song changed inside an unchanged queue: only which entry is current differs, so
     * the entries are kept instead of being rebuilt for every item (the queue is the whole library).
     */
    fun updateCurrent(connected: Player) {
        val entries = _queue.value
        if (entries.size != connected.currentTimeline.windowCount) {
            refreshQueue(connected)
            return
        }
        val currentIndex = connected.currentMediaItemIndex
        _queue.value =
            entries.map { entry ->
                val isCurrent = entry.mediaItemIndex == currentIndex
                if (entry.isCurrent == isCurrent) entry else entry.copy(isCurrent = isCurrent)
            }
    }

    /** Takes every copy of the track with [trackId] out of the player's queue (it was deleted). */
    fun removeTrack(trackId: Long) {
        val controller = player.controller ?: return
        val mediaId = trackId.toString()
        for (index in controller.mediaItemCount - 1 downTo 0) {
            if (controller.getMediaItemAt(index).mediaId == mediaId) controller.removeMediaItem(index)
        }
    }

    /** Jumps playback to the queue entry at play-order position [position]. */
    fun playQueueEntry(position: Int) {
        val controller = player.controller ?: return
        val entry = _queue.value.getOrNull(position) ?: return
        controller.seekToDefaultPosition(entry.mediaItemIndex)
        controller.play()
    }

    /** Moves a queue entry between play-order positions (the service reorders the real queue). */
    fun moveQueueItem(
        from: Int,
        to: Int,
    ) {
        val controller = player.controller ?: return
        val args =
            Bundle().apply {
                putInt(PlaybackCommands.EXTRA_QUEUE_FROM, from)
                putInt(PlaybackCommands.EXTRA_QUEUE_TO, to)
            }
        controller.sendCustomCommand(SessionCommand(PlaybackCommands.COMMAND_QUEUE_MOVE, Bundle.EMPTY), args)
    }

    /** "Add to Queue": plays after the current song, behind anything already added this way. */
    fun addToQueue(track: AudioTrack) {
        val controller = player.controller ?: return
        val uri = track.contentUri ?: return
        val args =
            Bundle().apply {
                putString(PlaybackCommands.EXTRA_QUEUE_MEDIA_ID, track.id.toString())
                putString(PlaybackCommands.EXTRA_QUEUE_URI, uri.toString())
                putString(PlaybackCommands.EXTRA_QUEUE_TITLE, track.title)
                putString(PlaybackCommands.EXTRA_QUEUE_ARTIST, track.artist)
                putString(PlaybackCommands.EXTRA_QUEUE_ALBUM, track.album)
                putString(PlaybackCommands.EXTRA_QUEUE_ARTWORK, track.artworkUri?.toString())
            }
        val addCommand = SessionCommand(PlaybackCommands.COMMAND_QUEUE_ADD, Bundle.EMPTY)
        if (controller.mediaItemCount > 0) {
            controller.sendCustomCommand(addCommand, args)
        } else {
            // Nothing loaded yet (cold launch): load the library first so there's a current song to follow, and
            // only send the add once that load has actually landed -- sent straight after, the two raced and the
            // song could be slotted in before the queue it belongs to existed.
            scope.launch {
                ensureQueueLoaded()
                withTimeoutOrNull(QUEUE_LOAD_TIMEOUT_MS) {
                    while (controller.mediaItemCount == 0) delay(QUEUE_LOAD_POLL_MS)
                }
                if (player.controller === controller && controller.isConnected) {
                    controller.sendCustomCommand(addCommand, args)
                }
            }
        }
    }

    fun playTrack(
        track: AudioTrack,
        playlist: List<AudioTrack> = library.allTracks.value,
    ) {
        loadQueue(track, playlist, play = true)
    }

    /**
     * Cold launch leaves the player with nothing loaded (the mini player only *shows* the last
     * track), so the queue would be blank. Loads the library with that track selected -- paused, not
     * playing -- so there's a real queue to show, add to and reorder.
     */
    fun ensureQueueLoaded() {
        val controller = player.controller ?: return
        val idle = controller.mediaItemCount == 0 && loadJob?.isActive != true
        val track = state.currentTrackFlow.value?.takeIf { idle } ?: return
        val allTracks = library.allTracks.value
        loadQueue(track, if (allTracks.any { it.id == track.id }) allTracks else listOf(track), play = false)
    }

    private fun loadQueue(
        track: AudioTrack,
        playlist: List<AudioTrack>,
        play: Boolean,
    ) {
        val controller = player.controller ?: return
        state.currentTrackFlow.value = track

        // Kicks off artwork resolution for the track that's about to become current before
        // handing anything to the controller, rather than leaving Media3 to discover it needs
        // this bitmap only once it's already building the notification -- see
        // ContentUriBitmapLoader for why that gap matters on slower OEM MediaProvider stacks.
        (application as PlaybackHost).notificationBitmapLoader.prewarm(track.artworkUri)

        // A MediaItem (and its Bundle) per track is real work for a whole library, so it is built off
        // the main thread; a newer request replaces one that is still being built.
        loadJob?.cancel()
        loadJob =
            scope.launch {
                val (mediaItems, startIndex) =
                    withContext(queueBuildDispatcher) {
                        playlist.map(mediaItems::build) to
                            playlist.indexOfFirst { it.contentUri == track.contentUri }.coerceAtLeast(0)
                    }
                if (player.controller !== controller || !controller.isConnected) return@launch
                controller.setMediaItems(mediaItems, startIndex, 0L)
                controller.prepare()
                if (play) controller.play()
            }
    }
}

/** Stands in for a queued track the library doesn't (yet) know, from the metadata stored on its media item. */
private fun placeholderTrack(
    trackId: Long,
    mediaItem: MediaItem,
    durationMs: Long,
): AudioTrack {
    val metadata = mediaItem.mediaMetadata
    return AudioTrack(
        id = trackId,
        title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown",
        artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
        album = metadata.albumTitle?.toString().orEmpty(),
        durationMs = durationMs,
        contentUri = mediaItem.localConfiguration?.uri,
        artworkUri = metadata.artworkUri,
        mimeType = "audio/*",
    )
}
