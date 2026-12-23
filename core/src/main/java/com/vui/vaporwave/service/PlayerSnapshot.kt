package com.vui.vaporwave.service

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import com.vui.vaporwave.service.engine.EnginePlayer

/** An immutable queue/transport capture, including duplicate entries and the exact shuffled order. */
@OptIn(UnstableApi::class)
internal data class PlayerSnapshot(
    val items: List<MediaItem>,
    val index: Int,
    val positionMs: Long,
    val isShuffle: Boolean,
    val repeatMode: Int,
    val shuffledOrder: List<Int>,
    val playbackParameters: PlaybackParameters,
    val playWhenReady: Boolean,
) {
    val hasQueue: Boolean get() = items.isNotEmpty()

    fun restoreInto(player: EnginePlayer) {
        if (!hasQueue) return
        player.setMediaItems(items, index, positionMs)
        player.repeatMode = repeatMode
        player.shuffleModeEnabled = isShuffle
        if (isShuffle) player.setPlayOrder(shuffledOrder)
        player.playbackParameters = playbackParameters
        player.prepare()
        player.playWhenReady = playWhenReady
    }

    companion object {
        fun capture(player: EnginePlayer): PlayerSnapshot =
            PlayerSnapshot(
                items = player.queue.items,
                index = player.queue.currentIndex,
                positionMs = player.currentPosition,
                isShuffle = player.queue.shuffle,
                repeatMode = player.queue.repeat,
                shuffledOrder = player.queue.playOrder,
                playbackParameters = player.playbackParameters,
                playWhenReady = player.playWhenReady,
            )
    }
}
