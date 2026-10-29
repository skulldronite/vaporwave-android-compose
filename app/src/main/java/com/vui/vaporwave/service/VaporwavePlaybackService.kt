package com.vui.vaporwave.service

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.vui.vaporwave.MainActivity
import com.vui.vaporwave.VaporwaveApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * VaporwavePlaybackService manages background audio playback,
 * system media notifications, audio focus, and headset disconnect events.
 * Extends AndroidX Media3 MediaSessionService.
 */
@OptIn(UnstableApi::class)
class VaporwavePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val equalizer = EqualizerController(serviceScope)
    private val audioEffectSession = AudioEffectSession(this)

    // Media3's own stuck-playback detector (the one onPlayerError eventually reports) waits a
    // fixed, non-configurable 10 seconds of zero progress before reporting anything -- this polls
    // position ourselves so rebuildPlayer() can fire in ~2s instead of waiting out that full 10s.
    private val stallWatchdog = StallWatchdog(serviceScope, player = { player }, onStall = { rebuildPlayer() })

    // Guards against the watchdog and Media3's own (slower) detector both calling rebuildPlayer()
    // for the same stall -- the watchdog wins almost every time, so this just skips the redundant
    // second rebuild rather than running it twice back to back.
    private var isRecoveringPlayer = false

    // The speed/pitch the stalled player was at, to restore after rebuildPlayer() -- a fresh
    // ExoPlayer otherwise starts at 1.0x/1.0x, silently cancelling whatever effect the user had
    // dialed in. Applied once the new instance reaches READY (see playerListener's
    // onPlaybackStateChanged), not immediately alongside setMediaItems/prepare -- re-engaging the
    // exact pitch shift that's implicated in the stall before the new player has even stabilized
    // risks tripping the same deadlock again straight away.
    private var pendingRestoreParameters: PlaybackParameters? = null

    private lateinit var bitmapLoader: ContentUriBitmapLoader

    // ExoPlayer can (rarely) regenerate its AudioTrack session id across its lifetime -- the
    // Equalizer is rebuilt (not just left stale) whenever that happens, reapplying whatever
    // enabled/gain state was last requested. Reads `player` (the field) rather than closing over
    // a specific instance, so the same listener keeps working correctly across rebuildPlayer()
    // swapping which ExoPlayer that field points to.
    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            Log.i(TAG, "onAudioSessionIdChanged: $audioSessionId")
            audioEffectSession.open(audioSessionId)
            equalizer.scheduleRebuild(audioSessionId)
        }

        // Logged, debugged, and confirmed with the device attached: this is Media3's own
        // internal stall watchdog (ERROR_CODE_TIMEOUT, "Player stuck playing with no progress
        // for 10000 ms"), not a crash -- after enough rapid speed/pitch reconfiguration, the
        // renderer pipeline on this OEM's audio HAL silently deadlocks (no further AudioTrack
        // activity, no exception of its own) until this 10-second watchdog reports it.
        //
        // Two recovery attempts before this one did NOT work, both logged and confirmed
        // on-device: a plain prepare() got the player out of IDLE and into BUFFERING but never
        // any further; clearing and re-adding the whole queue on the *same* ExoPlayer instance
        // also got stuck in BUFFERING indefinitely. Both reuse the same player instance, which
        // means whatever's actually deadlocked survives them -- it's beneath ExoPlayer's own
        // queue/item bookkeeping, likely the native AudioTrack/renderer pipeline tied to this
        // specific ExoPlayer instance. Rebuilding the ExoPlayer instance itself (not just its
        // queue) is the next escalation -- see rebuildPlayer().
        override fun onPlayerError(error: PlaybackException) {
            val current = player
            Log.e(
                TAG,
                "onPlayerError: code=${error.errorCode} codeName=${error.errorCodeName} " +
                    "playbackState=${current?.playbackState} playWhenReady=${current?.playWhenReady} " +
                    "speed=${current?.playbackParameters?.speed} pitch=${current?.playbackParameters?.pitch}",
                error
            )
            // By the time this fires (Media3's own fixed 10s stall timeout), stallWatchdog below
            // has almost always already caught and fixed the exact same stall in ~2s -- skip the
            // redundant rebuild rather than doing it twice.
            if (!isRecoveringPlayer) {
                rebuildPlayer()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val stateName = when (playbackState) {
                Player.STATE_IDLE -> "IDLE"
                Player.STATE_BUFFERING -> "BUFFERING"
                Player.STATE_READY -> "READY"
                Player.STATE_ENDED -> "ENDED"
                else -> playbackState.toString()
            }
            Log.i(TAG, "onPlaybackStateChanged: $stateName")
            if (playbackState == Player.STATE_READY) {
                pendingRestoreParameters?.let { restoreParams ->
                    pendingRestoreParameters = null
                    Log.i(TAG, "onPlaybackStateChanged: restoring speed=${restoreParams.speed} pitch=${restoreParams.pitch} after rebuild")
                    player?.playbackParameters = restoreParams
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            Log.i(TAG, "onIsPlayingChanged: $isPlaying")
            if (isPlaying) stallWatchdog.start() else stallWatchdog.stop()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            Log.i(TAG, "onPlaybackParametersChanged: speed=${playbackParameters.speed} pitch=${playbackParameters.pitch}")
        }

        // Warms the notification artwork cache for whatever track is coming up *next* while
        // the current one is still playing, so by the time playback actually advances to it
        // and Media3 asks its BitmapLoader for that artwork, it's often already resolved
        // instead of triggering a fresh loadThumbnail IPC right as the notification needs it
        // -- this is the gap that shows up as a brief blank-artwork flash on a fast device
        // (a Samsung S9) and, on a slower/OEM-throttled one (observed on Vivo), can miss
        // entirely if the session moves on again before the load finishes.
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val exoPlayer = player ?: return
            val nextIndex = exoPlayer.nextMediaItemIndex
            if (nextIndex == C.INDEX_UNSET) return
            val nextArtworkUri = exoPlayer.getMediaItemAt(nextIndex).mediaMetadata.artworkUri
            bitmapLoader.prewarm(nextArtworkUri)
        }
    }

    private fun buildExoPlayer(): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
        return ExoPlayer.Builder(this)
            // Second argument: handleAudioFocus.
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .also { it.addListener(playerListener) }
    }

    // Escalation from the two recovery attempts documented on playerListener.onPlayerError that
    // didn't work -- releases the deadlocked ExoPlayer outright and hands the *same* MediaSession
    // a brand new one (MediaSession.setPlayer() rebinds it in place), so existing MediaControllers
    // -- the app's own UI -- don't need to detect a disconnect and reconnect on their own.
    private fun rebuildPlayer() {
        isRecoveringPlayer = true
        stallWatchdog.stop()
        val oldPlayer = player
        val queueItems = oldPlayer?.let { p -> (0 until p.mediaItemCount).map { p.getMediaItemAt(it) } } ?: emptyList()
        val stuckIndex = oldPlayer?.currentMediaItemIndex ?: 0
        val stuckPosition = oldPlayer?.currentPosition ?: 0L
        val stuckParameters = oldPlayer?.playbackParameters ?: PlaybackParameters.DEFAULT
        Log.i(
            TAG,
            "rebuildPlayer: queueSize=${queueItems.size} index=$stuckIndex position=$stuckPosition " +
                "speed=${stuckParameters.speed} pitch=${stuckParameters.pitch}"
        )
        // Only worth restoring if it was actually non-default -- skips a pointless no-op
        // reassignment on the common case where the stall happened at normal playback speed.
        pendingRestoreParameters = stuckParameters.takeIf { it != PlaybackParameters.DEFAULT }

        audioEffectSession.close()
        oldPlayer?.removeListener(playerListener)
        oldPlayer?.release()

        val newPlayer = buildExoPlayer()
        player = newPlayer
        mediaSession?.setPlayer(newPlayer)
        audioEffectSession.open(newPlayer.audioSessionId)
        equalizer.recreate(newPlayer.audioSessionId)

        if (queueItems.isNotEmpty()) {
            newPlayer.setMediaItems(queueItems, stuckIndex, stuckPosition)
            newPlayer.prepare()
            newPlayer.playWhenReady = true
        }
        isRecoveringPlayer = false
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "onCreate() pid=${android.os.Process.myPid()}")

        bitmapLoader = (application as VaporwaveApplication).notificationBitmapLoader

        val exoPlayer = buildExoPlayer()
        this.player = exoPlayer
        audioEffectSession.open(exoPlayer.audioSessionId)
        equalizer.recreate(exoPlayer.audioSessionId)

        // Intent to launch MainActivity when clicking on the system media notification
        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            // Media3's default BitmapLoader doesn't reliably resolve the content:// MediaStore
            // URIs this app uses for artwork -- see ContentUriBitmapLoader for why. Shared with
            // MusicViewModel's prewarm calls (see bitmapLoader assignment above) rather than a
            // fresh instance, so both sides hit the same cache.
            .setBitmapLoader(bitmapLoader)
            .setCallback(newSessionCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    // Without this, swipe-dismissing the app from Recents while paused (or with no queue) leaves
    // the service and its ExoPlayer instance alive indefinitely in the background.
    override fun onTaskRemoved(rootIntent: Intent?) {
        val activePlayer = player
        val willStop = activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0
        Log.i(TAG, "onTaskRemoved: willStop=$willStop playWhenReady=${activePlayer?.playWhenReady} mediaItemCount=${activePlayer?.mediaItemCount}")
        if (willStop) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun newSessionCallback() = PlaybackSessionCallback(
        onEqualizer = equalizer::request,
        onQueueAdd = { args -> player?.let { PlaybackQueue.add(it, args) } },
        onQueueMove = { from, to -> player?.let { PlaybackQueue.move(it, from, to) } }
    )

    override fun onDestroy() {
        Log.i(TAG, "onDestroy() pid=${android.os.Process.myPid()}", Exception("onDestroy stack trace"))
        serviceScope.cancel()
        audioEffectSession.close()
        equalizer.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    companion object {
        const val COMMAND_EQ_APPLY = "com.vui.vaporwave.eq.APPLY"
        const val EXTRA_EQ_ENABLED = "enabled"
        const val EXTRA_EQ_GAINS = "gains"
        const val COMMAND_QUEUE_ADD = "com.vui.vaporwave.queue.ADD"
        const val COMMAND_QUEUE_MOVE = "com.vui.vaporwave.queue.MOVE"
        const val EXTRA_QUEUE_MEDIA_ID = "mediaId"
        const val EXTRA_QUEUE_URI = "uri"
        const val EXTRA_QUEUE_TITLE = "title"
        const val EXTRA_QUEUE_ARTIST = "artist"
        const val EXTRA_QUEUE_ALBUM = "album"
        const val EXTRA_QUEUE_ARTWORK = "artwork"
        const val EXTRA_QUEUE_FROM = "from"
        const val EXTRA_QUEUE_TO = "to"

        /** MediaMetadata extra flagging an item that was added through "Add to Queue". */
        const val EXTRA_USER_QUEUED = "com.vui.vaporwave.userQueued"

        /** MediaMetadata extra giving every queued item a unique, reorder-proof identity. */
        const val EXTRA_QUEUE_UID = "com.vui.vaporwave.queueUid"
        private const val TAG = "VaporwaveDebug"
    }
}
