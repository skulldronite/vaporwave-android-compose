package com.vui.vaporwave.ui.playback

import android.app.Application
import android.content.ComponentName
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.vui.vaporwave.service.VaporwavePlaybackService
import kotlinx.coroutines.suspendCancellableCoroutine

/** The app's [MediaController] connection to [VaporwavePlaybackService]. */
class PlayerConnection(private val application: Application) {

    private var future: ListenableFuture<MediaController>? = null

    /** Null until the connection to the service has been established. */
    var controller: MediaController? = null
        private set

    /** Connects to the service; [onConnected] runs once the controller is ready. */
    fun connect(onConnected: (MediaController) -> Unit) {
        val sessionToken = SessionToken(application, ComponentName(application, VaporwavePlaybackService::class.java))
        val connecting = MediaController.Builder(application, sessionToken).buildAsync()
        future = connecting

        connecting.addListener({
            try {
                val connected = connecting.get()
                controller = connected
                onConnected(connected)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, MoreExecutors.directExecutor())
    }

    /** Suspends until the MediaController has finished connecting (or failed to). */
    suspend fun await(): MediaController? {
        controller?.let { return it }
        val connecting = future ?: return null
        return suspendCancellableCoroutine { cont ->
            connecting.addListener({
                val connected = try {
                    connecting.get()
                } catch (e: Exception) {
                    null
                }
                cont.resume(connected) { _, _, _ -> }
            }, MoreExecutors.directExecutor())
        }
    }

    fun release() {
        future?.let { MediaController.releaseFuture(it) }
    }
}
