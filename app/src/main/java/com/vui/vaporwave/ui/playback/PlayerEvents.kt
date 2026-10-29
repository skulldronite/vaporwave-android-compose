package com.vui.vaporwave.ui.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.UserData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// A track only counts toward play stats (Most Played, Recently Played) once it's been the
// active media item for this long -- otherwise quickly skipping through a queue inflates play
// counts for tracks the user never actually listened to.
private const val PLAY_CREDIT_DELAY_MS = 20_000L

/**
 * Turns the player's events into [PlaybackState] updates, runs the position ticker while playing
 * and credits plays. Attach it once the controller has connected.
 */
class PlayerEvents(
    private val scope: CoroutineScope,
    private val player: PlayerConnection,
    private val state: PlaybackState,
    private val queue: QueueController,
    private val effects: PlaybackEffects,
    private val library: LibraryState,
    private val userData: UserData
) {
    private var progressJob: Job? = null

    // Guards recordPlay: a play only counts once a track has been the active media item for at
    // least PLAY_CREDIT_DELAY_MS, so skipping through tracks quickly doesn't inflate Most Played.
    // Cancelled and restarted on every transition; a track that's skipped away from before the
    // delay elapses never gets credited at all.
    private var pendingPlayCreditJob: Job? = null

    fun attach(connected: Player) {
        state.isPlayingFlow.value = connected.isPlaying
        effects.onPlayerParametersChanged(connected.playbackParameters.speed, connected.playbackParameters.pitch)
        state.repeatModeFlow.value = connected.repeatMode
        state.shuffleFlow.value = connected.shuffleModeEnabled
        state.durationFlow.value = connected.duration.coerceAtLeast(0L)
        state.positionFlow.value = connected.currentPosition.coerceAtLeast(0L)
        // Restores whatever the session is already playing when this (re)connects to it -- e.g.
        // playback kept running in the background after the app was closed, then reopened.
        // Without this, nothing resolves the current track until the next real
        // onMediaItemTransition fires (there isn't one here -- nothing is transitioning, it's
        // already mid-playback), so Now Playing/the mini player either stayed blank or got
        // overwritten by the library load's own default once the scan finished, instead of
        // showing the track actually playing.
        queue.restoreCurrentTrackFromPlayer(connected)
        queue.refreshQueue(connected)

        connected.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                queue.refreshQueue(connected)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state.isPlayingFlow.value = isPlaying
                if (isPlaying) {
                    startProgressTracker()
                } else {
                    stopProgressTracker()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    state.durationFlow.value = connected.duration.coerceAtLeast(0L)
                    state.positionFlow.value = connected.currentPosition.coerceAtLeast(0L)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val trackId = mediaItem?.mediaId?.toLongOrNull()
                val track = trackId?.let { library.trackById[it] ?: library.externalTrackById[it] }
                state.currentTrackFlow.value = track
                queue.refreshQueue(connected)
                state.durationFlow.value = connected.duration.coerceAtLeast(0L)
                pendingPlayCreditJob?.cancel()
                pendingPlayCreditJob = track?.let {
                    scope.launch {
                        delay(PLAY_CREDIT_DELAY_MS)
                        userData.recordPlay(it.id)
                    }
                }
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                effects.onPlayerParametersChanged(playbackParameters.speed, playbackParameters.pitch)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                state.repeatModeFlow.value = repeatMode
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                state.shuffleFlow.value = shuffleModeEnabled
                queue.refreshQueue(connected)
            }
        })

        if (connected.isPlaying) {
            startProgressTracker()
        }
    }

    fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
        player.controller?.let {
            state.positionFlow.value = it.currentPosition.coerceAtLeast(0L)
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                player.controller?.let { controller ->
                    state.positionFlow.value = controller.currentPosition.coerceAtLeast(0L)
                    if (controller.duration > 0) {
                        state.durationFlow.value = controller.duration
                    }
                }
                delay(250)
            }
        }
    }
}
