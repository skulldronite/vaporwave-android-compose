package com.vui.vaporwave.service

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Polls playback position every 150ms while actively playing, rather than waiting on Media3's own
 * fixed 10s stuck-playback timeout (the one onPlayerError eventually reports, which is
 * non-configurable) -- so a rebuild can fire in ~2s instead. Started/stopped from the player's
 * isPlaying changes so it's never running while genuinely paused, buffering (e.g. a normal
 * network/disk stall between tracks), or seeking, none of which should look like a stall.
 */
@OptIn(UnstableApi::class)
internal class StallWatchdog(
    private val scope: CoroutineScope,
    private val player: () -> ExoPlayer?,
    private val onStall: () -> Unit
) {
    private var job: Job? = null

    // The 1.3s-no-progress threshold below (not something shorter) is deliberate --
    // currentPosition's own reporting granularity isn't continuous, and a threshold too close to
    // its normal once-a-second-ish update cadence was firing on legitimate playback, not just the
    // real stall.
    fun start() {
        job?.cancel()
        job = scope.launch {
            var lastPosition = player()?.currentPosition ?: 0L
            var lastIndex = player()?.currentMediaItemIndex ?: 0
            var lastProgressAtMs = System.currentTimeMillis()
            while (true) {
                delay(150)
                val exoPlayer = player() ?: return@launch
                if (exoPlayer.playbackState != Player.STATE_READY || !exoPlayer.playWhenReady) {
                    lastPosition = exoPlayer.currentPosition
                    lastIndex = exoPlayer.currentMediaItemIndex
                    lastProgressAtMs = System.currentTimeMillis()
                    continue
                }
                val currentPosition = exoPlayer.currentPosition
                val currentIndex = exoPlayer.currentMediaItemIndex
                val now = System.currentTimeMillis()
                // A track change (or a backward seek) drops position back down rather than
                // advancing it -- checking only currentPosition > lastPosition missed both,
                // reading the reset itself as "no progress" and comparing against the *previous*
                // track's much larger position from then on, which would never catch up in time
                // and falsely tripped a rebuild on every single track transition.
                if (currentIndex != lastIndex || abs(currentPosition - lastPosition) > 50) {
                    lastPosition = currentPosition
                    lastIndex = currentIndex
                    lastProgressAtMs = now
                } else if (now - lastProgressAtMs > STALL_THRESHOLD_MS) {
                    Log.e(TAG, "stallWatchdog: no progress for ${now - lastProgressAtMs}ms at position=$currentPosition -- rebuilding")
                    onStall()
                    return@launch
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val STALL_THRESHOLD_MS = 1_300L
        const val TAG = "VaporwavePlayback"
    }
}
