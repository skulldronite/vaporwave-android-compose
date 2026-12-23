package com.vui.vaporwave.service

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.vui.vaporwave.MainActivity
import com.vui.vaporwave.VaporwaveApplication
import com.vui.vaporwave.service.engine.EnginePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.cancel
import java.util.concurrent.Callable

internal const val PLAYBACK_TAG = "VaporwavePlayback"

/** Native audio playback with Media3 sessions, notifications and saved-queue resumption. */
@OptIn(UnstableApi::class)
class VaporwavePlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: EnginePlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val equalizer = EqualizerController(serviceScope)
    private val audioEffectSession = AudioEffectSession(this)
    private val resumeStore by lazy { ResumeStore(applicationContext) }
    internal val resumeSaver by lazy { ResumeSaver(serviceScope, player = { player }, store = resumeStore) }
    private lateinit var bitmapLoader: ContentUriBitmapLoader
    private var consecutiveFailures = 0

    private val playerListener =
        object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId <= 0) audioEffectSession.close() else audioEffectSession.open(audioSessionId)
                equalizer.scheduleRebuild(audioSessionId)
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(PLAYBACK_TAG, "Native playback failed: ${error.errorCodeName}", error)
                val current = player ?: return
                consecutiveFailures++
                // Do not cycle forever when every file in a repeating queue is unavailable.
                if (consecutiveFailures >= current.mediaItemCount || !current.hasNextMediaItem()) {
                    current.pause()
                } else {
                    current.seekToNextMediaItem()
                    current.prepare()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) consecutiveFailures = 0
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                resumeSaver.onPlayingChanged(isPlaying)
            }

            override fun onTimelineChanged(
                timeline: Timeline,
                reason: Int,
            ) {
                resumeSaver.scheduleSave()
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                resumeSaver.scheduleSave()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                resumeSaver.scheduleSave()
            }

            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int,
            ) {
                resumeSaver.scheduleSave()
                val current = player ?: return
                val nextIndex = current.nextMediaItemIndex
                if (nextIndex != C.INDEX_UNSET) {
                    bitmapLoader.prewarm(current.getMediaItemAt(nextIndex).mediaMetadata.artworkUri)
                }
            }
        }

    override fun onCreate() {
        super.onCreate()
        bitmapLoader = (application as VaporwaveApplication).notificationBitmapLoader
        val enginePlayer = EnginePlayer(this).also { it.addListener(playerListener) }
        player = enginePlayer
        val activityIntent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        val activity =
            PendingIntent.getActivity(
                this,
                0,
                activityIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        mediaSession =
            MediaSession
                .Builder(this, enginePlayer)
                .setSessionActivity(activity)
                .setBitmapLoader(bitmapLoader)
                .setCallback(newSessionCallback())
                .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = player
        if (current == null || !current.playWhenReady || current.mediaItemCount == 0) {
            resumeSaver.saveNow()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun newSessionCallback() =
        PlaybackSessionCallback(
            ownPackageName = packageName,
            onEqualizer = equalizer::request,
            onQueueAdd = { args -> player?.let { PlaybackQueue.add(it, args) } ?: false },
            onQueueMove = { from, to -> player?.let { PlaybackQueue.move(it, from, to) } ?: false },
            onResume = ::readSavedQueue,
        )

    private fun readSavedQueue() =
        Futures.submit(
            Callable {
                resumeStore.load()?.toItemsWithStart() ?: throw UnsupportedOperationException("No saved queue")
            },
            Dispatchers.IO.asExecutor(),
        )

    override fun onDestroy() {
        resumeSaver.saveNow()
        serviceScope.cancel()
        audioEffectSession.close()
        equalizer.release()
        player?.removeListener(playerListener)
        player?.release()
        mediaSession?.release()
        mediaSession = null
        player = null
        bitmapLoader.clear()
        super.onDestroy()
    }
}
