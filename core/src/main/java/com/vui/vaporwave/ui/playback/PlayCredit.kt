package com.vui.vaporwave.ui.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val FULL_CREDIT_MS = 20_000L
private const val MIN_CREDIT_MS = 1_000L
private const val TICK_MS = 1_000L
private const val NANOSECONDS_PER_MILLISECOND = 1_000_000L

/**
 * How long a track must actually be heard before it counts as a play: 20 seconds, or half of a
 * track shorter than 40 seconds (so a short clip can still count), and 20 seconds while the
 * length is not known yet.
 */
internal fun playCreditThresholdMs(durationMs: Long): Long =
    if (durationMs <=
        0L
    ) {
        FULL_CREDIT_MS
    } else {
        minOf(FULL_CREDIT_MS, maxOf(durationMs / 2, MIN_CREDIT_MS))
    }

/**
 * Credits a play once the current track has been heard for long enough. Only time spent playing
 * counts, so pausing, buffering or skipping through a queue does not inflate Most Played.
 */
internal class PlayCredit(
    private val scope: CoroutineScope,
    private val isPlaying: StateFlow<Boolean>,
    private val durationMs: () -> Long,
    private val clockMs: () -> Long = { System.nanoTime() / NANOSECONDS_PER_MILLISECOND },
    private val onCredit: (trackId: Long) -> Unit,
) {
    private var job: Job? = null
    private var trackId: Long? = null

    /**
     * Starts listening time for [trackId]. With [restart] false, a track that is already being
     * timed (or was already credited) is left alone, so reconnecting to the player does not count twice.
     */
    fun start(
        trackId: Long,
        restart: Boolean,
    ) {
        if (!restart && trackId == this.trackId) return
        stop()
        this.trackId = trackId
        job =
            scope.launch {
                var heardMs = 0L
                var credited = false
                isPlaying.collectLatest { playing ->
                    if (!playing || credited) return@collectLatest
                    val startedAt = clockMs()
                    try {
                        while (true) {
                            val elapsed = (clockMs() - startedAt).coerceAtLeast(0L)
                            val remaining = playCreditThresholdMs(durationMs()) - heardMs - elapsed
                            if (remaining <= 0L) {
                                credited = true
                                onCredit(trackId)
                                break
                            }
                            delay(minOf(TICK_MS, remaining))
                        }
                    } finally {
                        heardMs += (clockMs() - startedAt).coerceAtLeast(0L)
                    }
                }
            }
    }

    fun stop() {
        job?.cancel()
        job = null
        trackId = null
    }
}
