package com.vui.vaporwave.service.engine

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/** The queue half of the player: what is in it, in which order it plays and where playback is within it. */
@androidx.annotation.OptIn(UnstableApi::class)
internal abstract class QueuePlayer(
    context: Context,
) : DeviceVolumePlayer(context) {
    protected abstract val playback: EnginePlayback

    val queue: QueueModel<MediaItem> get() = playback.queue

    override fun handleSetRepeatMode(repeatMode: Int) = command { queue.repeat = repeatMode }

    override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean) =
        command {
            queue.setShuffle(shuffleModeEnabled)
        }

    override fun handleSetMediaItems(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ) = command {
        playback.setItems(mediaItems, startIndex, startPositionMs)
    }

    override fun handleAddMediaItems(
        index: Int,
        mediaItems: List<MediaItem>,
    ) = command {
        playback.edit { queue.add(index, mediaItems) }
    }

    override fun handleMoveMediaItems(
        fromIndex: Int,
        toIndex: Int,
        newIndex: Int,
    ) = command {
        playback.edit { queue.move(fromIndex, toIndex, newIndex) }
    }

    override fun handleRemoveMediaItems(
        fromIndex: Int,
        toIndex: Int,
    ) = command {
        playback.edit { queue.remove(fromIndex, toIndex) }
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ) = command {
        if (mediaItemIndex != C.INDEX_UNSET) playback.seek(mediaItemIndex, positionMs)
    }

    fun addQueued(
        item: MediaItem,
        isUserQueued: (MediaItem) -> Boolean,
    ) {
        verifyApplicationThread()
        playback.edit { queue.queueAdd(item, isUserQueued) }
        invalidateState()
        if (playbackState == Player.STATE_IDLE) prepare()
    }

    fun movePlayOrder(
        from: Int,
        to: Int,
    ): Boolean {
        verifyApplicationThread()
        val moved = queue.movePlayOrder(from, to)
        if (moved) invalidateState()
        return moved
    }

    fun setPlayOrder(order: List<Int>) {
        verifyApplicationThread()
        queue.setPlayOrder(order)
        invalidateState()
    }
}
