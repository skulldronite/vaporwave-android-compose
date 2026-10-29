package com.vui.vaporwave.ui.playback

import androidx.media3.common.Player
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack

/** Play / pause, seeking, skipping and the repeat and shuffle modes. */
class TransportControls(
    private val player: PlayerConnection,
    private val state: PlaybackState,
    private val queue: QueueController,
    private val repository: MusicRepository
) {
    /** Re-applies the shuffle and repeat settings saved the last time they were changed. */
    fun restorePreferences(controller: Player) {
        val shuffle = repository.playback.loadShuffleEnabled()
        if (controller.shuffleModeEnabled != shuffle) {
            controller.shuffleModeEnabled = shuffle
            state.shuffleFlow.value = shuffle
        }
        val repeat = repository.playback.loadRepeatMode()
        if (controller.repeatMode != repeat) {
            controller.repeatMode = repeat
            state.repeatModeFlow.value = repeat
        }
    }

    fun togglePlayPause() {
        val controller = player.controller ?: return
        android.util.Log.i(
            "VaporwaveDebug",
            "togglePlayPause: isPlaying=${controller.isPlaying} playbackState=${controller.playbackState} " +
                "mediaItemCount=${controller.mediaItemCount} playerError=${controller.playerError}"
        )
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount == 0 && state.currentTrackFlow.value != null) {
                state.currentTrackFlow.value?.let { queue.playTrack(it) }
            } else {
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = player.controller ?: return
        val clamped = positionMs.coerceIn(0L, state.durationFlow.value.coerceAtLeast(0L))
        controller.seekTo(clamped)
        state.positionFlow.value = clamped
    }

    fun seekBy(offsetMs: Long) {
        val controller = player.controller ?: return
        // controller.duration is C.TIME_UNSET (negative) until the player reaches STATE_READY;
        // fall back to the last known duration, or skip the upper clamp entirely if neither is known yet.
        val knownDuration = controller.duration.takeIf { it > 0 } ?: state.durationFlow.value.takeIf { it > 0 }
        val rawTarget = controller.currentPosition + offsetMs
        val target = if (knownDuration != null) rawTarget.coerceIn(0L, knownDuration) else rawTarget.coerceAtLeast(0L)
        controller.seekTo(target)
        state.positionFlow.value = target
    }

    fun skipToNext() {
        player.controller?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        player.controller?.seekToPreviousMediaItem()
    }

    // OFF -> ONE -> ALL -> OFF -- matches the Now Playing repeat icon's own animated sequence
    // (bare "1" -> "1" ringed by arrows -> arrows only -> back to bare "1").
    fun cycleRepeatMode() {
        val controller = player.controller ?: return
        val newMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = newMode
        state.repeatModeFlow.value = newMode
        repository.playback.saveRepeatMode(newMode)
    }

    fun toggleShuffle() {
        val controller = player.controller ?: return
        val newShuffle = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newShuffle
        state.shuffleFlow.value = newShuffle
        repository.playback.saveShuffleEnabled(newShuffle)
    }

    /**
     * Picks a random track from [pool], starts playing it, and turns shuffle mode on
     * (used by the dice/shuffle button on the Tracks tab).
     */
    fun playRandomAndShuffle(pool: List<AudioTrack>) {
        if (pool.isEmpty()) return
        val randomTrack = pool.random()
        queue.playTrack(randomTrack, pool)
        player.controller?.shuffleModeEnabled = true
        repository.playback.saveShuffleEnabled(true)
        state.shuffleFlow.value = true
    }
}
