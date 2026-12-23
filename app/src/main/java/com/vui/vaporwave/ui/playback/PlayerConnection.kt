package com.vui.vaporwave.ui.playback

import android.app.Application
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.vui.vaporwave.completedResult
import com.vui.vaporwave.service.VaporwavePlaybackService
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val CONNECTION_TIMEOUT_MS = 10_000L
private const val RECONNECT_DELAY_MS = 1_000L
private const val MAX_RECONNECT_DELAY_MS = 30_000L
private const val MAX_BACKOFF_EXPONENT = 5

/** The app's [MediaController] connection to [VaporwavePlaybackService]; reconnects if the service goes away. */
class PlayerConnection(
    private val application: Application,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var future: ListenableFuture<MediaController>? = null
    private var onConnected: ((MediaController) -> Unit)? = null
    private var failedAttempts = 0
    private var released = false

    /** Null while the connection to the service is not established. */
    var controller: MediaController? = null
        private set

    /** Connects to the service; [onConnected] runs every time a controller becomes ready, reconnects included. */
    fun connect(onConnected: (MediaController) -> Unit) {
        this.onConnected = onConnected
        if (!released && future == null) open()
    }

    private fun open() {
        if (released) return
        val previous = future
        future = null
        controller = null
        previous?.let { MediaController.releaseFuture(it) }
        val sessionToken = SessionToken(application, ComponentName(application, VaporwavePlaybackService::class.java))
        val connecting =
            MediaController
                .Builder(application, sessionToken)
                .setListener(
                    object : MediaController.Listener {
                        override fun onDisconnected(controller: MediaController) {
                            if (this@PlayerConnection.controller !== controller || released) return
                            this@PlayerConnection.controller = null
                            scheduleReconnect()
                        }
                    },
                ).buildAsync()
        future = connecting

        connecting.addListener({
            val connected =
                connecting
                    .completedResult()
                    ?.onFailure { error ->
                        Log.w("PlayerConnection", "Could not connect to playback service", error)
                    }?.getOrNull()
            when {
                released || future !== connecting -> {}

                connected == null -> {
                    scheduleReconnect()
                }

                else -> {
                    failedAttempts = 0
                    controller = connected
                    onConnected?.invoke(connected)
                }
            }
        }, application.mainExecutor)
    }

    // Backs off (1 s, 2 s, 4 s ... up to 30 s) so a service that cannot start is not hammered.
    internal fun scheduleReconnect() {
        if (released) return
        val delayMs =
            (
                RECONNECT_DELAY_MS shl
                    failedAttempts.coerceAtMost(
                        MAX_BACKOFF_EXPONENT,
                    )
            ).coerceAtMost(MAX_RECONNECT_DELAY_MS)
        failedAttempts = (failedAttempts + 1).coerceAtMost(MAX_BACKOFF_EXPONENT)
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed(::open, delayMs)
    }

    /** Waits for this attempt, bounded so an unresponsive service cannot leave a file opening forever. */
    suspend fun await(): MediaController? {
        if (released) return null
        return controller?.takeIf { it.isConnected } ?: awaitPending()
    }

    private suspend fun awaitPending(): MediaController? {
        val connecting = future ?: return null
        return withTimeoutOrNull(CONNECTION_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                connecting.addListener({
                    val connected = connecting.completedResult()?.getOrNull()
                    val current = connected?.takeIf { !released && future === connecting && it.isConnected }
                    if (cont.isActive) cont.resume(current)
                }, application.mainExecutor)
            }
        }
    }

    fun release() {
        released = true
        handler.removeCallbacksAndMessages(null)
        val connecting = future
        future = null
        controller = null
        onConnected = null
        connecting?.let { MediaController.releaseFuture(it) }
    }
}
