package com.vui.vaporwave.ui.playback

import android.os.Bundle
import androidx.compose.runtime.Stable
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.SessionCommand
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.prefs.PlaybackSettings
import com.vui.vaporwave.service.PlaybackCommands
import com.vui.vaporwave.ui.state.SerialWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val PARAMETER_APPLY_DELAY_MS = 20L

/** Sound sculpting: playback speed and pitch, and the equalizer. */
@Stable
class PlaybackEffects(
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val player: PlayerConnection,
) {
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playbackPitch = MutableStateFlow(1.0f)
    val playbackPitch: StateFlow<Float> = _playbackPitch.asStateFlow()

    private val _isSlowedAndReverb = MutableStateFlow(false)
    val isSlowedAndReverb: StateFlow<Boolean> = _isSlowedAndReverb.asStateFlow()

    // The real android.media.audiofx.Equalizer lives in VaporwavePlaybackService (it has to --
    // see that file's comment), so these two just mirror the last enabled/gain state requested
    // and are sent across to the service via a custom session command in setEqualizer().
    private val _isEqEnabled = MutableStateFlow(false)
    val isEqEnabled: StateFlow<Boolean> = _isEqEnabled.asStateFlow()

    // Empty until either a saved value loads or the UI (which is the only side that knows the
    // device's real band count) sets an initial flat curve.
    private val _eqBandGains = MutableStateFlow<List<Float>>(emptyList())
    val eqBandGains: StateFlow<List<Float>> = _eqBandGains.asStateFlow()

    // Debounced (see setSpeedAndPitch) rather than applied inline -- cancel-and-relaunch so only
    // the last of a rapid-fire burst (e.g. repeatedly tapping between FX Studio's presets)
    // actually reaches the engine.
    private var speedAndPitchApplyJob: Job? = null

    // Settings are saved in the order they were changed; two quick slider releases could otherwise
    // finish out of order and leave the older value stored.
    private val writer = SerialWriter(scope)

    suspend fun loadPersisted() {
        _isEqEnabled.value = repository.playback.loadEqEnabled()
        repository.playback.loadEqBandGains()?.let { _eqBandGains.value = it }
        sendEqualizerStateToService()
    }

    /** Mirrors the player's own speed and pitch when the controller (re)connects or they change. */
    fun onPlayerParametersChanged(
        speed: Float,
        pitch: Float,
    ) {
        _playbackSpeed.value = speed
        _playbackPitch.value = pitch
        refreshSlowedFlag()
    }

    // Derived from the speed and pitch wherever they change, so it is also right when the player
    // was already slowed (a service that kept running) and nothing was tapped.
    private fun refreshSlowedFlag() {
        val slowedTempo = _playbackSpeed.value.approxEquals(SLOWED_SPEED)
        _isSlowedAndReverb.value = slowedTempo && _playbackPitch.value.approxEquals(SLOWED_SPEED)
    }

    /**
     * Re-applies the speed and pitch saved the last time they were changed. Compared against what
     * the player is already doing first, so reconnecting to a service that's still running (and
     * already has them) changes nothing.
     */
    fun restorePreferences(
        current: PlaybackParameters,
        saved: PlaybackSettings,
    ) {
        if (!current.speed.approxEquals(saved.speed) || !current.pitch.approxEquals(saved.pitch)) {
            setSpeedAndPitch(saved.speed, saved.pitch)
        }
    }

    /**
     * Sets playback speed and pitch for real-time sound sculpting.
     */
    fun setSpeedAndPitch(
        speed: Float,
        pitch: Float,
    ) {
        val controller = player.controller ?: return
        val clampedSpeed = (speed.takeIf(Float::isFinite) ?: 1f).coerceIn(ENGINE_SPEED_RANGE)
        val clampedPitch = (pitch.takeIf(Float::isFinite) ?: 1f).coerceIn(ENGINE_PITCH_RANGE)
        // Updated immediately (not waiting on the debounce below) so the slider/preset UI reflects
        // the tap right away -- onPlaybackParametersChanged would otherwise re-confirm these same
        // values anyway once the debounced apply actually lands.
        _playbackSpeed.value = clampedSpeed
        _playbackPitch.value = clampedPitch
        refreshSlowedFlag()
        writer.write { repository.playback.saveSpeedPitch(clampedSpeed, clampedPitch) }

        // Collapse same-frame preset taps before sending parameters to the native engine.
        // SignalSmith ramps changes in the existing output stream, so a speed/pitch change
        // keeps the audio session (and its attached equalizer) intact.
        speedAndPitchApplyJob?.cancel()
        speedAndPitchApplyJob =
            scope.launch {
                delay(PARAMETER_APPLY_DELAY_MS)
                if (player.controller === controller && controller.isConnected) {
                    controller.playbackParameters = PlaybackParameters(clampedSpeed, clampedPitch)
                }
            }
    }

    fun setEqualizer(
        enabled: Boolean,
        gains: List<Float>,
    ) {
        _isEqEnabled.value = enabled
        val checked = gains.map { it.takeIf(Float::isFinite) ?: 0f }
        _eqBandGains.value = checked
        writer.write { repository.playback.saveEq(enabled, checked) }
        sendEqualizerStateToService()
    }

    /** Sends the last requested equalizer state to the service (also needed after it restarts). */
    fun sendEqualizerStateToService() {
        val controller = player.controller ?: return
        val args =
            Bundle().apply {
                putBoolean(PlaybackCommands.EXTRA_EQ_ENABLED, _isEqEnabled.value)
                putFloatArray(PlaybackCommands.EXTRA_EQ_GAINS, _eqBandGains.value.toFloatArray())
            }
        controller.sendCustomCommand(SessionCommand(PlaybackCommands.COMMAND_EQ_APPLY, Bundle.EMPTY), args)
    }
}
