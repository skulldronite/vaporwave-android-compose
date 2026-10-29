package com.vui.vaporwave.ui.playback

import android.app.Application
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.SessionCommand
import com.vui.vaporwave.VaporwaveApplication
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.service.VaporwavePlaybackService
import com.vui.vaporwave.ui.state.LibraryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The playback queue: building it from a list of tracks, mirroring the player's own queue for the
 * UI, and the "Add to Queue" and reorder operations (which the service carries out).
 */
class QueueController(
    private val application: Application,
    private val scope: CoroutineScope,
    private val player: PlayerConnection,
    private val library: LibraryState,
    private val state: PlaybackState
) {
    // The playback queue in the order it will play (shuffled order while shuffle is on), rebuilt
    // from the player's own timeline whenever that, the shuffle mode or the current item changes.
    private val _queue = MutableStateFlow<List<QueueEntry>>(emptyList())
    val queue: StateFlow<List<QueueEntry>> = _queue.asStateFlow()

    private var nextQueueUid = 1L
    private var currentPlaylist: List<AudioTrack> = emptyList()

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
    fun trackForMediaItem(mediaItem: MediaItem, durationMs: Long): AudioTrack? {
        val trackId = mediaItem.mediaId.toLongOrNull() ?: return null
        val known = library.trackById[trackId] ?: library.externalTrackById[trackId]
        if (known != null) return known
        val metadata = mediaItem.mediaMetadata
        return AudioTrack(
            id = trackId,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown",
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            album = metadata.albumTitle?.toString().orEmpty(),
            durationMs = durationMs,
            contentUri = mediaItem.localConfiguration?.uri,
            artworkUri = metadata.artworkUri,
            mimeType = "audio/*"
        )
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
                        key = mediaItem.mediaMetadata.extras
                            ?.getLong(VaporwavePlaybackService.EXTRA_QUEUE_UID, 0L)?.takeIf { it != 0L }
                            ?: -(index + 1L),
                        mediaItemIndex = index,
                        track = track,
                        isCurrent = index == currentIndex,
                        isUserQueued = mediaItem.mediaMetadata.extras
                            ?.getBoolean(VaporwavePlaybackService.EXTRA_USER_QUEUED) == true
                    )
                )
            }
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
        }
        _queue.value = entries
    }

    /** Jumps playback to the queue entry at play-order position [position]. */
    fun playQueueEntry(position: Int) {
        val controller = player.controller ?: return
        val entry = _queue.value.getOrNull(position) ?: return
        controller.seekToDefaultPosition(entry.mediaItemIndex)
        controller.play()
    }

    /** Moves a queue entry between play-order positions (the service reorders the real queue). */
    fun moveQueueItem(from: Int, to: Int) {
        val controller = player.controller ?: return
        val args = Bundle().apply {
            putInt(VaporwavePlaybackService.EXTRA_QUEUE_FROM, from)
            putInt(VaporwavePlaybackService.EXTRA_QUEUE_TO, to)
        }
        controller.sendCustomCommand(SessionCommand(VaporwavePlaybackService.COMMAND_QUEUE_MOVE, Bundle.EMPTY), args)
    }

    /** "Add to Queue": plays after the current song, behind anything already added this way. */
    fun addToQueue(track: AudioTrack) {
        val controller = player.controller ?: return
        val uri = track.contentUri ?: return
        val args = Bundle().apply {
            putString(VaporwavePlaybackService.EXTRA_QUEUE_MEDIA_ID, track.id.toString())
            putString(VaporwavePlaybackService.EXTRA_QUEUE_URI, uri.toString())
            putString(VaporwavePlaybackService.EXTRA_QUEUE_TITLE, track.title)
            putString(VaporwavePlaybackService.EXTRA_QUEUE_ARTIST, track.artist)
            putString(VaporwavePlaybackService.EXTRA_QUEUE_ALBUM, track.album)
            putString(VaporwavePlaybackService.EXTRA_QUEUE_ARTWORK, track.artworkUri?.toString())
        }
        val addCommand = SessionCommand(VaporwavePlaybackService.COMMAND_QUEUE_ADD, Bundle.EMPTY)
        if (controller.mediaItemCount > 0) {
            controller.sendCustomCommand(addCommand, args)
            return
        }
        // Nothing loaded yet (cold launch): load the library first so there's a current song to
        // follow, and only send the add once that load has actually landed -- sent straight after,
        // the two raced and the song could be slotted in before the queue it belongs to existed.
        scope.launch {
            ensureQueueLoaded()
            withTimeoutOrNull(3_000L) {
                while (controller.mediaItemCount == 0) delay(20)
            }
            controller.sendCustomCommand(addCommand, args)
        }
    }

    fun playTrack(track: AudioTrack, playlist: List<AudioTrack> = library.allTracks.value) {
        loadQueue(track, playlist, play = true)
    }

    /**
     * Cold launch leaves the player with nothing loaded (the mini player only *shows* the last
     * track), so the queue would be blank. Loads the library with that track selected -- paused, not
     * playing -- so there's a real queue to show, add to and reorder.
     */
    fun ensureQueueLoaded() {
        val controller = player.controller ?: return
        if (controller.mediaItemCount > 0) return
        val track = state.currentTrackFlow.value ?: return
        val allTracks = library.allTracks.value
        loadQueue(track, if (allTracks.any { it.id == track.id }) allTracks else listOf(track), play = false)
    }

    private fun loadQueue(track: AudioTrack, playlist: List<AudioTrack>, play: Boolean) {
        val controller = player.controller ?: return
        currentPlaylist = playlist
        state.currentTrackFlow.value = track

        val startIndex = playlist.indexOfFirst { it.contentUri == track.contentUri }.coerceAtLeast(0)

        // Kicks off artwork resolution for the track that's about to become current before
        // handing anything to the controller, rather than leaving Media3 to discover it needs
        // this bitmap only once it's already building the notification -- see
        // ContentUriBitmapLoader for why that gap matters on slower OEM MediaProvider stacks.
        (application as VaporwaveApplication).notificationBitmapLoader.prewarm(track.artworkUri)

        val mediaItems = playlist.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.artist)
                        .setAlbumTitle(item.album)
                        .setArtworkUri(item.artworkUri)
                        // A unique id per queue slot, so the queue UI can tell rows apart (and keep
                        // them the same rows) while they're reordered.
                        .setExtras(Bundle().apply { putLong(VaporwavePlaybackService.EXTRA_QUEUE_UID, nextQueueUid++) })
                        .build()
                )
                .build()
        }

        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        if (play) controller.play()
    }
}
