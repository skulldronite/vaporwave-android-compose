package com.vui.vaporwave.ui.playback

import android.os.Bundle
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.SessionCommand
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.service.VaporwavePlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Sound sculpting: playback speed and pitch, and the equalizer. */
class PlaybackEffects(
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val player: PlayerConnection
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

    suspend fun loadPersisted() {
        _isEqEnabled.value = repository.playback.loadEqEnabled()
        repository.playback.loadEqBandGains()?.let { _eqBandGains.value = it }
        sendEqualizerStateToService()
    }

    /** Mirrors the player's own speed and pitch when the controller (re)connects or they change. */
    fun onPlayerParametersChanged(speed: Float, pitch: Float) {
        _playbackSpeed.value = speed
        _playbackPitch.value = pitch
    }

    /**
     * Re-applies the speed and pitch saved the last time they were changed. Compared against what
     * the player is already doing first, so reconnecting to a service that's still running (and
     * already has them) changes nothing.
     */
    fun restorePreferences(current: PlaybackParameters) {
        val (speed, pitch) = repository.playback.loadPlaybackSpeedPitch()
        if (!current.speed.approxEquals(speed) || !current.pitch.approxEquals(pitch)) {
            setSpeedAndPitch(speed, pitch)
        }
    }

    /**
     * Sets playback speed and pitch for real-time sound sculpting.
     */
    fun setSpeedAndPitch(speed: Float, pitch: Float) {
        val controller = player.controller ?: return
        val clampedSpeed = speed.coerceIn(0.25f, 2.5f)
        val clampedPitch = pitch.coerceIn(0.5f, 2.0f)
        // Updated immediately (not waiting on the debounce below) so the slider/preset UI reflects
        // the tap right away -- onPlaybackParametersChanged would otherwise re-confirm these same
        // values anyway once the debounced apply actually lands.
        _playbackSpeed.value = clampedSpeed
        _playbackPitch.value = clampedPitch
        _isSlowedAndReverb.value = clampedSpeed.approxEquals(0.85f) && clampedPitch.approxEquals(0.85f)
        repository.playback.savePlaybackSpeedPitch(clampedSpeed, clampedPitch)

        // Non-1.0 pitch forces ExoPlayer's audio sink to engage/reconfigure its time-stretch
        // processor and rebuild the underlying AudioTrack on every call -- rapid repeated taps
        // (FX Studio's presets apply with no debounce of their own) were reconfiguring it faster
        // than it could keep up with, including a real Media3 bug in that processor's own buffer
        // bookkeeping. Kept as short as possible (just enough to collapse a same-frame double-tap,
        // not long enough to make a single deliberate change feel laggy) -- VaporwavePlaybackService's
        // stallWatchdog/onPlayerError now catches and self-heals the underlying engine stall in a
        // couple of seconds regardless if it still fires at this rate, so this doesn't have to be
        // the only thing standing between a fast slider and dead audio anymore.
        android.util.Log.i("VaporwaveDebug", "setSpeedAndPitch: requested speed=$speed pitch=$pitch clampedSpeed=$clampedSpeed clampedPitch=$clampedPitch")
        speedAndPitchApplyJob?.cancel()
        speedAndPitchApplyJob = scope.launch {
            delay(20)
            android.util.Log.i("VaporwaveDebug", "setSpeedAndPitch: applying speed=$clampedSpeed pitch=$clampedPitch")
            controller.playbackParameters = PlaybackParameters(clampedSpeed, clampedPitch)
        }
    }

    /**
     * Toggles the iconic Vaporwave Slowed + Pitch Mode (0.85x speed, 0.85x pitch).
     */
    fun toggleSlowedAndReverb() {
        if (_isSlowedAndReverb.value) {
            setSpeedAndPitch(1.0f, 1.0f)
            _isSlowedAndReverb.value = false
        } else {
            setSpeedAndPitch(0.85f, 0.85f)
            _isSlowedAndReverb.value = true
        }
    }

    fun setEqualizer(enabled: Boolean, gains: List<Float>) {
        _isEqEnabled.value = enabled
        _eqBandGains.value = gains
        scope.launch {
            repository.playback.saveEqEnabled(enabled)
            repository.playback.saveEqBandGains(gains)
        }
        sendEqualizerStateToService()
    }

    /** Sends the last requested equalizer state to the service (also needed after it restarts). */
    fun sendEqualizerStateToService() {
        val controller = player.controller ?: return
        val args = Bundle().apply {
            putBoolean(VaporwavePlaybackService.EXTRA_EQ_ENABLED, _isEqEnabled.value)
            putFloatArray(VaporwavePlaybackService.EXTRA_EQ_GAINS, _eqBandGains.value.toFloatArray())
        }
        controller.sendCustomCommand(SessionCommand(VaporwavePlaybackService.COMMAND_EQ_APPLY, Bundle.EMPTY), args)
    }
}

/**
 * Tolerant float comparison for playback speed/pitch, which can drift by an ULP or two
 * from slider step accumulation or ExoPlayer's internal Sonic audio-processor rounding.
 */
internal fun Float.approxEquals(other: Float, epsilon: Float = 0.01f) = abs(this - other) < epsilon
