package com.vui.vaporwave.ui.playback

import androidx.media3.common.Player
import kotlin.math.roundToInt

private const val FULL_VOLUME_PERCENT = 100

internal fun playPauseAction(
    playWhenReady: Boolean,
    playbackState: Int,
): PlayPauseAction =
    when {
        playWhenReady && (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING) -> {
            PlayPauseAction.Pause
        }

        playbackState == Player.STATE_IDLE -> {
            PlayPauseAction.PrepareAndResume
        }

        playbackState == Player.STATE_ENDED -> {
            PlayPauseAction.RestartAndResume
        }

        else -> {
            PlayPauseAction.Resume
        }
    }

/** [targetMs] kept inside the song: not before its start, and not past its end once the duration is known. */
internal fun clampSeek(
    targetMs: Long,
    knownDurationMs: Long?,
): Long =
    if (knownDurationMs != null && knownDurationMs > 0L) {
        targetMs.coerceIn(0L, knownDurationMs)
    } else {
        targetMs.coerceAtLeast(0L)
    }

/** OFF -> ONE -> ALL -> OFF, matching the Now Playing repeat icon's own sequence. */
internal fun nextRepeatMode(current: Int): Int =
    when (current) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
        Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
        else -> Player.REPEAT_MODE_OFF
    }

/**
 * The device media volume as 0-100 of its own range, so 50 reads the same on a 15-step and a 30-step device; muted is
 * 0.
 */
internal fun volumePercentOf(
    volume: Int,
    maxVolume: Int,
    muted: Boolean,
): Int =
    if (muted ||
        maxVolume <= 0
    ) {
        0
    } else {
        (volume * FULL_VOLUME_PERCENT.toFloat() / maxVolume).roundToInt().coerceIn(0, FULL_VOLUME_PERCENT)
    }
