package com.vui.vaporwave.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.vui.vaporwave.service.engine.EnginePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SAVE_DELAY_MS = 1_000L
private const val PERIODIC_SAVE_MS = 30_000L

/**
 * Keeps the saved queue (see [ResumeCodec]) up to date while the service runs: shortly after the
 * queue or the playing item changes, when playback pauses or stops, and every half minute while
 * it plays so the position is never far out. Runs on [scope], which is the main thread, because
 * the player may only be read there; the writing is moved to a background thread.
 */
@OptIn(UnstableApi::class)
internal class ResumeSaver(
    private val scope: CoroutineScope,
    private val player: () -> EnginePlayer?,
    private val store: ResumeStore,
) {
    private data class Captured(
        val revision: Long,
        val snapshot: ResumeSnapshot,
    )

    private var pendingSave: Job? = null
    private var periodic: Job? = null

    /** Saves soon: repeated calls within a moment collapse into one save. */
    fun scheduleSave() {
        pendingSave?.cancel()
        pendingSave =
            scope.launch {
                delay(SAVE_DELAY_MS)
                val snapshot = capture()
                withContext(Dispatchers.IO) { write(snapshot) }
            }
    }

    fun onPlayingChanged(isPlaying: Boolean) {
        periodic?.cancel()
        periodic = null
        if (isPlaying) {
            periodic =
                scope.launch {
                    while (true) {
                        delay(PERIODIC_SAVE_MS)
                        val snapshot = capture()
                        withContext(Dispatchers.IO) { write(snapshot) }
                    }
                }
        } else {
            scheduleSave()
        }
    }

    /** Saves right now on the calling (main) thread, for when the service is about to go away. */
    fun saveNow() {
        pendingSave?.cancel()
        write(capture())
    }

    // An empty player writes nothing: a service just started to resume would otherwise erase the
    // very queue it is about to read.
    private fun write(captured: Captured?) {
        if (captured != null) store.save(captured.snapshot, captured.revision)
    }

    private fun capture(): Captured? =
        player()?.takeIf { it.queue.entries.isNotEmpty() }?.let { current ->
            val queue = current.queue
            val window = ResumeCodec.window(queue.playOrder, queue.currentIndex)
            val snapshot =
                ResumeSnapshot(
                    items = window.indices.map { savedItemOf(queue.entries[it].item) },
                    index = window.currentPosition,
                    positionMs = current.currentPosition.coerceAtLeast(0L),
                )
            Captured(store.nextRevision(), snapshot)
        }
}

internal fun savedItemOf(item: MediaItem): SavedItem {
    val metadata = item.mediaMetadata
    return SavedItem(
        mediaId = item.mediaId,
        uri =
            item.localConfiguration
                ?.uri
                ?.toString()
                .orEmpty(),
        title = metadata.title?.toString(),
        artist = metadata.artist?.toString(),
        album = metadata.albumTitle?.toString(),
        artworkUri = metadata.artworkUri?.toString(),
        userQueued = metadata.extras?.getBoolean(PlaybackCommands.EXTRA_USER_QUEUED) == true,
    )
}

/**
 * The saved queue as items to play, with the playing one and its position. Every item gets a fresh
 * identity ([PlaybackCommands.EXTRA_QUEUE_UID]) from a clock-based range that the app's own small
 * counter cannot reach, so rows added later can never share a key with a restored one.
 */
@OptIn(UnstableApi::class)
internal fun ResumeSnapshot.toItemsWithStart(): MediaSession.MediaItemsWithStartPosition {
    val firstUid = System.nanoTime()
    val mediaItems =
        items.mapIndexed { position, saved ->
            MediaItem
                .Builder()
                .setMediaId(saved.mediaId)
                .setUri(saved.uri)
                .setMediaMetadata(
                    MediaMetadata
                        .Builder()
                        .setTitle(saved.title)
                        .setArtist(saved.artist)
                        .setAlbumTitle(saved.album)
                        .setArtworkUri(saved.artworkUri?.toUri())
                        .setExtras(
                            Bundle().apply {
                                if (saved.userQueued) putBoolean(PlaybackCommands.EXTRA_USER_QUEUED, true)
                                putLong(PlaybackCommands.EXTRA_QUEUE_UID, firstUid + position)
                            },
                        ).build(),
                ).build()
        }
    return MediaSession.MediaItemsWithStartPosition(mediaItems, index, positionMs)
}
