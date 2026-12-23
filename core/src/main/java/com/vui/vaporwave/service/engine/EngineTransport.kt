package com.vui.vaporwave.service.engine

import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player

private const val MIN_ENGINE_SPEED = 0.25f
private const val MAX_ENGINE_SPEED = 2.5f
private const val MIN_ENGINE_PITCH = 0.5f
private const val MAX_ENGINE_PITCH = 2f

/** Transport state and commands, separate from descriptor generations and queue loading. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class EngineTransport(
    private val host: EngineTransportHost,
) {
    var prepared = false
        private set
    var wantsPlay = false
        private set
    var suppressed = false
        private set
    var ended = false
        private set
    var error: PlaybackException? = null
        private set
    var parameters = PlaybackParameters.DEFAULT
        private set
    var reason = Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
        private set
    private val canResume get() = wantsPlay && prepared && !host.isOpening && !ended

    fun setPlaying(
        play: Boolean,
        changeReason: Int = Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
    ) {
        wantsPlay = play
        reason = changeReason
        if (play) {
            suppressed = !host.focus.request()
            if (ended && host.hasCurrentItem) host.loadCurrent(0)
            if (prepared && !suppressed && !host.isOpening) runCatching { host.backend.play() }.onFailure(host::fail)
        } else {
            host.backend.pause()
            host.focus.abandon()
            suppressed = false
        }
        host.sample()
    }

    fun suppress(value: Boolean) {
        suppressed = value
        if (value) {
            host.backend.pause()
        } else if (canResume) {
            runCatching { host.backend.play() }.onFailure(host::fail)
        }
        host.sample()
        host.changed()
    }

    fun pauseForFocus() {
        setPlaying(false, Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)
        host.changed()
    }

    fun prepare() {
        prepared = true
        clearFailure()
        // A failure or the end of the queue gave the focus up while the wish to play stayed.
        if (wantsPlay) suppressed = !host.focus.request()
        if (!host.hasLoadedItem) host.loadCurrent(host.startPositionMs)
    }

    fun setParameters(value: PlaybackParameters) {
        parameters =
            PlaybackParameters(
                value.speed.coerceIn(MIN_ENGINE_SPEED, MAX_ENGINE_SPEED),
                value.pitch.coerceIn(MIN_ENGINE_PITCH, MAX_ENGINE_PITCH),
            )
        host.backend.setSpeed(parameters.speed)
        host.backend.setPitch(parameters.pitch)
    }

    fun stop() {
        host.reset(host.positionMs())
        prepared = false
        setPlaying(false)
    }

    fun clearFailure() {
        ended = false
        error = null
    }

    fun markEnded() {
        ended = true
    }

    fun fail(cause: Throwable) {
        host.backend.pause()
        host.focus.abandon()
        prepared = false
        error = PlaybackException("Cannot play this track", cause, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
    }
}
