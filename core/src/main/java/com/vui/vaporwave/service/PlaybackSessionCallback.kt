package com.vui.vaporwave.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

// What the media notification may not do: replace or release the queue, or change how it is decoded.
internal val NOTIFICATION_DENIED_COMMANDS =
    intArrayOf(
        Player.COMMAND_RELEASE,
        Player.COMMAND_SET_MEDIA_ITEM,
        Player.COMMAND_CHANGE_MEDIA_ITEMS,
        Player.COMMAND_SET_PLAYLIST_METADATA,
        Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS,
        Player.COMMAND_SET_AUDIO_ATTRIBUTES,
    )

/** App controllers can edit the queue; notification controllers get transport controls. */
@OptIn(UnstableApi::class)
internal fun playerCommandsFor(isOwnApp: Boolean): Player.Commands {
    val commands = Player.Commands.Builder().addAllCommands()
    if (!isOwnApp) commands.removeAll(*NOTIFICATION_DENIED_COMMANDS)
    return commands.build()
}

/**
 * Decides what each connecting controller may do, routes the three custom session commands
 * (equalizer, add to queue, move in queue) to the service's handlers, and supplies the saved queue
 * when playback is resumed after the app was closed ([onResume]).
 *
 * The service is exported so the system, Bluetooth and Assistant can bind to the session, which
 * means any app can connect. Only this app's own controller gets the custom commands; the media
 * notification gets playback control (see [playerCommandsFor]); everyone else gets Media3's
 * default, which grants trusted (system) controllers what they need and leaves the rest read-only.
 */
@OptIn(UnstableApi::class)
internal class PlaybackSessionCallback(
    private val ownPackageName: String,
    private val onEqualizer: (enabled: Boolean, gains: FloatArray?) -> Unit,
    private val onQueueAdd: (Bundle) -> Boolean,
    private val onQueueMove: (from: Int, to: Int) -> Boolean,
    private val onResume: () -> ListenableFuture<MediaSession.MediaItemsWithStartPosition>,
) : MediaSession.Callback {
    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
        val connectionResult = super.onConnect(session, controller)
        val isOwnApp = controller.packageName == ownPackageName
        // super.onConnect() drops to a read-only player command set unless a controller is trusted,
        // and play/pause/seek/skip need more than that for these two.
        return if (isOwnApp || session.isMediaNotificationController(controller)) {
            val available = connectionResult.availableSessionCommands
            val sessionCommands = if (isOwnApp) withOwnCommands(available) else available
            MediaSession.ConnectionResult.accept(sessionCommands, playerCommandsFor(isOwnApp))
        } else {
            connectionResult
        }
    }

    private fun withOwnCommands(available: SessionCommands): SessionCommands =
        available
            .buildUpon()
            .add(SessionCommand(PlaybackCommands.COMMAND_EQ_APPLY, Bundle.EMPTY))
            .add(SessionCommand(PlaybackCommands.COMMAND_QUEUE_ADD, Bundle.EMPTY))
            .add(SessionCommand(PlaybackCommands.COMMAND_QUEUE_MOVE, Bundle.EMPTY))
            .build()

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        val isOwnApp = controller.packageName == ownPackageName
        val accepted = if (isOwnApp) runCommand(customCommand.customAction, args) else false
        return when {
            !isOwnApp -> resultOf(SessionError.ERROR_PERMISSION_DENIED)
            accepted == null -> super.onCustomCommand(session, controller, customCommand, args)
            accepted -> resultOf(SessionResult.RESULT_SUCCESS)
            else -> resultOf(SessionError.ERROR_BAD_VALUE)
        }
    }

    private fun resultOf(code: Int): ListenableFuture<SessionResult> = Futures.immediateFuture(SessionResult(code))

    /** Runs one of this app's commands; null if [action] is not one of them. */
    private fun runCommand(
        action: String,
        args: Bundle,
    ): Boolean? =
        when (action) {
            PlaybackCommands.COMMAND_EQ_APPLY -> {
                onEqualizer(
                    args.getBoolean(PlaybackCommands.EXTRA_EQ_ENABLED, false),
                    args.getFloatArray(PlaybackCommands.EXTRA_EQ_GAINS),
                )
                true
            }

            PlaybackCommands.COMMAND_QUEUE_ADD -> {
                onQueueAdd(args)
            }

            PlaybackCommands.COMMAND_QUEUE_MOVE -> {
                onQueueMove(
                    args.getInt(PlaybackCommands.EXTRA_QUEUE_FROM, -1),
                    args.getInt(PlaybackCommands.EXTRA_QUEUE_TO, -1),
                )
            }

            else -> {
                null
            }
        }

    // A play press from a headset or the notification after the app was closed: the queue is read
    // back from where the service saved it.
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        isForPlayback: Boolean,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = onResume()
}
