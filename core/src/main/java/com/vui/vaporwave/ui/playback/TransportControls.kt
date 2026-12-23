package com.vui.vaporwave.ui.playback

import androidx.compose.runtime.Stable
import androidx.media3.common.Player
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.prefs.PlaybackSettings
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.state.SerialWriter
import kotlinx.coroutines.CoroutineScope

/** Play / pause, seeking, skipping and the repeat and shuffle modes. */
@Stable
class TransportControls(
    scope: CoroutineScope,
    private val player: PlayerConnection,
    private val state: PlaybackState,
    private val queue: QueueController,
    private val repository: MusicRepository,
) {
    // Saves are queued in the order they were made, off the main thread.
    private val writer = SerialWriter(scope)

    /**
     * Re-applies the saved shuffle and repeat settings to [controller], which may have disconnected since they were
     * read.
     */
    fun restorePreferences(
        controller: Player,
        saved: PlaybackSettings,
    ) {
        if (controller.shuffleModeEnabled != saved.shuffle) {
            controller.shuffleModeEnabled = saved.shuffle
            state.shuffleFlow.value = saved.shuffle
        }
        if (controller.repeatMode != saved.repeatMode) {
            controller.repeatMode = saved.repeatMode
            state.repeatModeFlow.value = saved.repeatMode
        }
    }

    fun togglePlayPause() {
        val controller = player.controller ?: return
        val action = playPauseAction(controller.playWhenReady, controller.playbackState)
        // Cold launch: the mini player shows the last song but nothing is loaded, so load the library.
        val shown = state.currentTrackFlow.value
        when {
            action == PlayPauseAction.Pause -> {
                controller.pause()
            }

            controller.mediaItemCount == 0 && shown != null -> {
                queue.playTrack(shown)
            }

            else -> {
                when (action) {
                    PlayPauseAction.PrepareAndResume -> controller.prepare()
                    PlayPauseAction.RestartAndResume -> controller.seekToDefaultPosition()
                    else -> Unit
                }
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = player.controller ?: return
        // The duration is 0 until the player is ready; clamp to it only once it is known.
        val clamped = clampSeek(positionMs, state.durationFlow.value)
        controller.seekTo(clamped)
        state.positionFlow.value = clamped
    }

    fun seekBy(offsetMs: Long) {
        val controller = player.controller ?: return
        // controller.duration is C.TIME_UNSET (negative) until the player reaches STATE_READY;
        // fall back to the last known duration, or skip the upper clamp entirely if neither is known yet.
        val knownDuration = controller.duration.takeIf { it > 0 } ?: state.durationFlow.value.takeIf { it > 0 }
        val target = clampSeek(controller.currentPosition + offsetMs, knownDuration)
        controller.seekTo(target)
        state.positionFlow.value = target
    }

    fun skipToNext() {
        player.controller?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        // Restarts the current song when it is past the first few seconds, like the notification button.
        player.controller?.seekToPrevious()
    }

    fun cycleRepeatMode() {
        val controller = player.controller ?: return
        val newMode = nextRepeatMode(controller.repeatMode)
        controller.repeatMode = newMode
        state.repeatModeFlow.value = newMode
        writer.write { repository.playback.saveRepeatMode(newMode) }
    }

    fun toggleShuffle() {
        val controller = player.controller ?: return
        val newShuffle = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newShuffle
        state.shuffleFlow.value = newShuffle
        writer.write { repository.playback.saveShuffleEnabled(newShuffle) }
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
        writer.write { repository.playback.saveShuffleEnabled(true) }
        state.shuffleFlow.value = true
    }
}
