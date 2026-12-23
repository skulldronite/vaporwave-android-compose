package com.vui.vaporwave.service.engine

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi

@androidx.annotation.OptIn(UnstableApi::class)
internal class EnginePlayerState {
    private var timeline: QueueTimeline? = null
    private var timelineKey: List<Long>? = null

    fun build(
        playback: EnginePlayback,
        volume: DeviceVolume,
    ): SimpleBasePlayer.State {
        val queue = playback.queue
        val snapshot = playback.snapshot
        val duration = if (snapshot.durationSec > 0) (snapshot.durationSec * 1_000_000).toLong() else C.TIME_UNSET
        val key = listOf(queue.version, queue.currentIndex.toLong(), duration)
        if (key != timelineKey) {
            timeline = QueueTimeline(queue.entries, queue.playOrder, queue.currentIndex, duration)
            timelineKey = key
        }
        val state = playbackState(playback.prepared, queue.entries.isEmpty(), playback.ended, snapshot)
        val position = playback.positionMs()
        val positionSupplier =
            if (state == Player.STATE_READY && playback.wantsPlay && !playback.suppressed) {
                SimpleBasePlayer.PositionSupplier.getExtrapolating(position, playback.parameters.speed)
            } else {
                SimpleBasePlayer.PositionSupplier.getConstant(position)
            }
        val metadata =
            queue.entries
                .getOrNull(queue.currentIndex)
                ?.item
                ?.mediaMetadata
        val builder =
            SimpleBasePlayer.State
                .Builder()
                .setAvailableCommands(EnginePlayerCommands.available)
                .setPlaylist(checkNotNull(timeline), Tracks.EMPTY, metadata)
                .setCurrentMediaItemIndex(queue.currentIndex)
                .setPlayWhenReady(playback.wantsPlay, playback.reason)
                .setPlaybackState(state)
                .setPlayerError(playback.error)
                .setIsLoading(state == Player.STATE_BUFFERING)
                .setPlaybackSuppressionReason(
                    if (playback.suppressed) {
                        Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
                    } else {
                        Player.PLAYBACK_SUPPRESSION_REASON_NONE
                    },
                ).setRepeatMode(queue.repeat)
                .setShuffleModeEnabled(queue.shuffle)
                .setPlaybackParameters(playback.parameters)
                .setContentPositionMs(positionSupplier)
                .setContentBufferedPositionMs(positionSupplier)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                ).setAudioSessionId(snapshot.audioSessionId)
                .setDeviceInfo(volume.info)
                .setDeviceVolume(volume.volume)
                .setIsDeviceMuted(volume.muted)
        playback.discontinuity?.let {
            builder.setPositionDiscontinuity(it, playback.positionMs())
            playback.discontinuity = null
        }
        return builder.build()
    }
}

internal fun playbackState(
    prepared: Boolean,
    empty: Boolean,
    ended: Boolean,
    snapshot: EngineSnapshot,
): Int =
    when {
        !prepared -> Player.STATE_IDLE
        empty || ended -> Player.STATE_ENDED
        snapshot.loading || !snapshot.hasTrack -> Player.STATE_BUFFERING
        else -> Player.STATE_READY
    }

@androidx.annotation.OptIn(UnstableApi::class)
internal object EnginePlayerCommands {
    val available: Player.Commands =
        Player.Commands
            .Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_RELEASE,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD,
                Player.COMMAND_SET_SPEED_AND_PITCH,
                Player.COMMAND_SET_SHUFFLE_MODE,
                Player.COMMAND_SET_REPEAT_MODE,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                Player.COMMAND_GET_DEVICE_VOLUME,
                Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
                Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS,
            ).build()
}
