package com.vui.vaporwave.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Accepts the app's own controller with the full command set, and routes the three custom session
 * commands (equalizer, add to queue, move in queue) to the service's handlers.
 */
@OptIn(UnstableApi::class)
internal class PlaybackSessionCallback(
    private val onEqualizer: (enabled: Boolean, gains: FloatArray?) -> Unit,
    private val onQueueAdd: (Bundle) -> Unit,
    private val onQueueMove: (from: Int, to: Int) -> Unit
) : MediaSession.Callback {

    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): MediaSession.ConnectionResult {
        val connectionResult = super.onConnect(session, controller)
        val sessionCommands = connectionResult.availableSessionCommands.buildUpon()
            .add(SessionCommand(VaporwavePlaybackService.COMMAND_EQ_APPLY, Bundle.EMPTY))
            .add(SessionCommand(VaporwavePlaybackService.COMMAND_QUEUE_ADD, Bundle.EMPTY))
            .add(SessionCommand(VaporwavePlaybackService.COMMAND_QUEUE_MOVE, Bundle.EMPTY))
            .build()
        // Media3 1.11's super.onConnect() default dropped to a read-only player command set
        // (no COMMAND_PLAY_PAUSE, seek, etc.) unless a controller is explicitly trusted -- this
        // app has exactly one controller (its own UI/notification), so there's no one to
        // restrict; granting the full command set here is what play/pause/seek/skip actually
        // need to keep working at all.
        val playerCommands = Player.Commands.Builder().addAllCommands().build()
        return MediaSession.ConnectionResult.accept(sessionCommands, playerCommands)
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle
    ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
            VaporwavePlaybackService.COMMAND_EQ_APPLY -> onEqualizer(
                args.getBoolean(VaporwavePlaybackService.EXTRA_EQ_ENABLED, false),
                args.getFloatArray(VaporwavePlaybackService.EXTRA_EQ_GAINS)
            )

            VaporwavePlaybackService.COMMAND_QUEUE_ADD -> onQueueAdd(args)

            VaporwavePlaybackService.COMMAND_QUEUE_MOVE -> onQueueMove(
                args.getInt(VaporwavePlaybackService.EXTRA_QUEUE_FROM, -1),
                args.getInt(VaporwavePlaybackService.EXTRA_QUEUE_TO, -1)
            )

            else -> return super.onCustomCommand(session, controller, customCommand, args)
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }
}
