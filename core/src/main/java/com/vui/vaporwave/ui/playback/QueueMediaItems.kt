package com.vui.vaporwave.ui.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.service.PlaybackCommands
import java.util.concurrent.atomic.AtomicLong

/** Builds queue slots with distinct identities even when a track appears several times. */
internal class QueueMediaItems {
    private val nextQueueUid = AtomicLong(1L)

    fun build(item: AudioTrack): MediaItem =
        MediaItem
            .Builder()
            .setMediaId(item.id.toString())
            .setUri(item.contentUri)
            .setMediaMetadata(
                MediaMetadata
                    .Builder()
                    .setTitle(item.title)
                    .setArtist(item.artist)
                    .setAlbumTitle(item.album)
                    .setArtworkUri(item.artworkUri)
                    // A unique id per queue slot, so the queue UI can tell rows apart (and keep
                    // them the same rows) while they're reordered.
                    .setExtras(
                        Bundle().apply { putLong(PlaybackCommands.EXTRA_QUEUE_UID, nextQueueUid.getAndIncrement()) },
                    ).build(),
            ).build()
}
