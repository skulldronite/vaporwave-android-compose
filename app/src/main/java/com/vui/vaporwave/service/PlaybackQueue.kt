package com.vui.vaporwave.service

import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder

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
     * shuffle on as well (where the item is slotted into the shuffled order explicitly).
     */
    fun add(exoPlayer: ExoPlayer, args: Bundle) {
        val mediaId = args.getString(VaporwavePlaybackService.EXTRA_QUEUE_MEDIA_ID) ?: return
        val uri = args.getString(VaporwavePlaybackService.EXTRA_QUEUE_URI) ?: return
        val item = MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(args.getString(VaporwavePlaybackService.EXTRA_QUEUE_TITLE))
                    .setArtist(args.getString(VaporwavePlaybackService.EXTRA_QUEUE_ARTIST))
                    .setAlbumTitle(args.getString(VaporwavePlaybackService.EXTRA_QUEUE_ALBUM))
                    .setArtworkUri(args.getString(VaporwavePlaybackService.EXTRA_QUEUE_ARTWORK)?.let { Uri.parse(it) })
                    .setExtras(
                        Bundle().apply {
                            putBoolean(VaporwavePlaybackService.EXTRA_USER_QUEUED, true)
                            putLong(VaporwavePlaybackService.EXTRA_QUEUE_UID, System.nanoTime())
                        }
                    )
                    .build()
            )
            .build()

        if (exoPlayer.mediaItemCount == 0) {
            exoPlayer.setMediaItem(item)
            exoPlayer.prepare()
            return
        }
        val order = playOrder(exoPlayer)
        val currentPosition = order.indexOf(exoPlayer.currentMediaItemIndex).coerceAtLeast(0)
        var insertPosition = currentPosition + 1
        while (insertPosition < order.size && isUserQueued(exoPlayer, order[insertPosition])) {
            insertPosition++
        }
        Log.i(
            TAG,
            "addToQueue: count=${exoPlayer.mediaItemCount} shuffle=${exoPlayer.shuffleModeEnabled} " +
                "currentIndex=${exoPlayer.currentMediaItemIndex} currentPosition=$currentPosition insertPosition=$insertPosition"
        )
        if (!exoPlayer.shuffleModeEnabled) {
            exoPlayer.addMediaItem(insertPosition, item)
        } else {
            val newIndex = exoPlayer.mediaItemCount
            exoPlayer.addMediaItem(item)
            order.add(insertPosition, newIndex)
            exoPlayer.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), System.nanoTime()))
        }
    }

    /** Moves the item at play-order position [from] to play-order position [to]. */
    fun move(exoPlayer: ExoPlayer, from: Int, to: Int) {
        val order = playOrder(exoPlayer)
        if (from !in order.indices || to !in order.indices || from == to) return
        if (!exoPlayer.shuffleModeEnabled) {
            exoPlayer.moveMediaItem(from, to)
        } else {
            order.add(to, order.removeAt(from))
            exoPlayer.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(order.toIntArray(), System.nanoTime()))
        }
    }

    /**
     * The player's items as indices, in the order they will play -- the shuffled order while
     * shuffle is on, otherwise just the list order. Walks the timeline the same way the player
     * itself advances, so it always matches what actually plays next.
     */
    private fun playOrder(exoPlayer: ExoPlayer): MutableList<Int> {
        val timeline = exoPlayer.currentTimeline
        val order = ArrayList<Int>()
        if (timeline.isEmpty) return order
        val shuffle = exoPlayer.shuffleModeEnabled
        var index = timeline.getFirstWindowIndex(shuffle)
        while (index != C.INDEX_UNSET) {
            order.add(index)
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
        }
        return order
    }

    private fun isUserQueued(exoPlayer: ExoPlayer, index: Int): Boolean = exoPlayer.getMediaItemAt(index).mediaMetadata.extras?.getBoolean(VaporwavePlaybackService.EXTRA_USER_QUEUED) == true

    private const val TAG = "VaporwaveDebug"
}
