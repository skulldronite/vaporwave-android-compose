package com.vui.vaporwave.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.vui.vaporwave.service.engine.EnginePlayer

/**
 * The custom "Add to Queue" and reorder operations on the player's queue. Both work in *play
 * order* (the shuffled order while shuffle is on, otherwise the list order), so they behave the
 * same with shuffle on or off.
 */
@OptIn(UnstableApi::class)
internal object PlaybackQueue {
    /**
     * "Add to Queue": the first song added plays right after the current one, and each song added
     * after that goes behind the ones already added this way -- so they play in the order they
     * were added, all before whatever was already queued. Works in play order, so it holds with
     * shuffle on as well (where the item is slotted into the shuffled order explicitly). False if
     * [args] do not describe a playable item.
     */
    fun add(
        player: EnginePlayer,
        args: Bundle,
    ): Boolean {
        val mediaId = args.getString(PlaybackCommands.EXTRA_QUEUE_MEDIA_ID)
        val uri = args.getString(PlaybackCommands.EXTRA_QUEUE_URI)
        val item = if (mediaId != null && uri != null) queuedItem(args, mediaId, uri) else null
        item?.let { added ->
            player.addQueued(added) {
                it.mediaMetadata.extras?.getBoolean(PlaybackCommands.EXTRA_USER_QUEUED) == true
            }
        }
        return item != null
    }

    private fun queuedItem(
        args: Bundle,
        mediaId: String,
        uri: String,
    ): MediaItem =
        MediaItem
            .Builder()
            .setMediaId(mediaId)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata
                    .Builder()
                    .setTitle(args.getString(PlaybackCommands.EXTRA_QUEUE_TITLE))
                    .setArtist(args.getString(PlaybackCommands.EXTRA_QUEUE_ARTIST))
                    .setAlbumTitle(args.getString(PlaybackCommands.EXTRA_QUEUE_ALBUM))
                    .setArtworkUri(args.getString(PlaybackCommands.EXTRA_QUEUE_ARTWORK)?.toUri())
                    .setExtras(
                        Bundle().apply {
                            putBoolean(PlaybackCommands.EXTRA_USER_QUEUED, true)
                            putLong(PlaybackCommands.EXTRA_QUEUE_UID, System.nanoTime())
                        },
                    ).build(),
            ).build()

    /** Moves between play-order positions; false if either position is outside the queue. */
    fun move(
        player: EnginePlayer,
        from: Int,
        to: Int,
    ): Boolean = player.movePlayOrder(from, to)

    /** Makes the player play its items in [order] (indices into its list) while shuffle is on. */
    fun setPlayOrder(
        player: EnginePlayer,
        order: List<Int>,
    ) = player.setPlayOrder(order)

    /**
     * The player's items as indices, in the order they will play -- the shuffled order while
     * shuffle is on, otherwise just the list order. Walks the timeline the same way the player
     * itself advances, so it always matches what actually plays next.
     */
    fun playOrder(player: EnginePlayer): List<Int> = player.queue.playOrder
}
