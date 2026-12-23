package com.vui.vaporwave.service.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi

/** Media3 owns session/controller events; this adapter owns synchronous commands and the native transport. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class EnginePlayer(
    context: Context,
    backend: EngineBackend = checkNotNull(NativeEngine.create()) { "Native audio engine could not start" },
    sourceLoader: SourceLoader? = null,
    focusFactory: ((EnginePlayback) -> PlaybackFocus)? = null,
) : QueuePlayer(context) {
    private val handler = Handler(Looper.getMainLooper())
    private val stateBuilder = EnginePlayerState()
    override val playback: EnginePlayback =
        EnginePlayback(backend, sourceLoader ?: TrackLoader(context, handler), handler) {
            invalidateState()
        }

    init {
        playback.focus = focusFactory?.invoke(playback) ?: FocusController(
            context,
            handler,
            playback.transport::suppress,
            playback.transport::pauseForFocus,
            playback.backend::setDucked,
        )
        playback.startPolling()
    }

    override fun getState(): State = stateBuilder.build(playback, volume)

    override fun handleSetPlayWhenReady(playWhenReady: Boolean) =
        command {
            playback.transport.setPlaying(playWhenReady)
        }

    override fun handlePrepare() = command { playback.transport.prepare() }

    override fun handleStop() = command { playback.transport.stop() }

    override fun handleRelease() = command { playback.release() }

    override fun handleSetPlaybackParameters(playbackParameters: PlaybackParameters) =
        command {
            playback.transport.setParameters(playbackParameters)
        }
}
