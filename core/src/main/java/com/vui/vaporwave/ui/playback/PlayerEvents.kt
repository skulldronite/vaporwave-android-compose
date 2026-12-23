package com.vui.vaporwave.ui.playback

import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.vui.vaporwave.ui.state.UserData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val PROGRESS_INTERVAL_MS = 250L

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
    private val userData: UserData,
) {
    private var progressJob: Job? = null

    // A play only counts once the track has really been heard (see PlayCredit), so skipping through
    // a queue or leaving a track paused does not inflate Most Played.
    private val credit =
        PlayCredit(scope, state.isPlayingFlow, { state.durationFlow.value }) { userData.recordPlay(it) }

    fun attach(connected: Player) {
        state.isPlayingFlow.value = connected.isPlaying
        effects.onPlayerParametersChanged(connected.playbackParameters.speed, connected.playbackParameters.pitch)
        state.repeatModeFlow.value = connected.repeatMode
        state.shuffleFlow.value = connected.shuffleModeEnabled
        publishVolume(connected)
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
        // Whatever is already playing when this connects still counts as a play once heard.
        state.currentTrackFlow.value?.let { credit.start(it.id, restart = false) }

        connected.addListener(
            object : Player.Listener {
                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    queue.refreshQueue(connected)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    state.isPlayingFlow.value = isPlaying
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        state.durationFlow.value = connected.duration.coerceAtLeast(0L)
                        state.positionFlow.value = connected.currentPosition.coerceAtLeast(0L)
                    }
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    // An item the library doesn't know (yet) still gets a placeholder from its own
                    // metadata, so the mini player stays up and the play is still credited.
                    val track = mediaItem?.let { queue.trackForMediaItem(it, connected.duration.coerceAtLeast(0L)) }
                    state.currentTrackFlow.value = track
                    queue.updateCurrent(connected)
                    state.durationFlow.value = connected.duration.coerceAtLeast(0L)
                    if (track != null) credit.start(track.id, restart = true) else credit.stop()
                }

                // A seek from the notification, Bluetooth or Android Auto while the app is paused or
                // in the background: the position ticker is not running then, so publish it here.
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    publishProgress()
                }

                override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                    effects.onPlayerParametersChanged(playbackParameters.speed, playbackParameters.pitch)
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    state.repeatModeFlow.value = repeatMode
                }

                // The player reports the system media volume (hardware keys, another app, a Bluetooth device).
                override fun onDeviceVolumeChanged(
                    volume: Int,
                    muted: Boolean,
                ) {
                    publishVolume(connected)
                }

                override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
                    publishVolume(connected)
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    state.shuffleFlow.value = shuffleModeEnabled
                    queue.refreshQueue(connected)
                }
            },
        )

        startProgressTracker()
    }

    internal fun publishVolume(connected: Player) {
        state.volumePercentFlow.value =
            volumePercentOf(connected.deviceVolume, connected.deviceInfo.maxVolume, connected.isDeviceMuted)
    }

    fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
        publishProgress()
    }

    // Polls only while something is playing and the UI is collecting the position (those collectors
    // stop when the app leaves the foreground), so background playback does no per-tick work. The
    // position is also published whenever either of those changes, so a paused player that was
    // seeked elsewhere shows the right position as soon as the UI is back.
    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob =
            scope.launch {
                combine(state.isPlayingFlow, state.positionFlow.subscriptionCount) { playing, observers ->
                    playing to
                        (observers > 0)
                }.distinctUntilChanged()
                    .collectLatest { (playing, observed) ->
                        publishProgress()
                        if (playing && observed) {
                            while (true) {
                                delay(PROGRESS_INTERVAL_MS)
                                publishProgress()
                            }
                        }
                    }
            }
    }

    internal fun publishProgress() {
        val controller = player.controller ?: return
        state.positionFlow.value = controller.currentPosition.coerceAtLeast(0L)
        if (controller.duration > 0) {
            state.durationFlow.value = controller.duration
        }
    }
}
