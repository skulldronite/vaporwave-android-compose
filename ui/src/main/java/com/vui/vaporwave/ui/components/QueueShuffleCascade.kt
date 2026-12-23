package com.vui.vaporwave.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private const val CASCADE_MS = 550
private const val SETTLE_MS = 150L
private const val MAX_STAGGERED_ROWS = 14

// How late each row starts after the one above it, and how much faster the phase runs than the
// overall progress: fast enough that the last staggered row also finishes its dip by progress 1.
private const val ROW_DELAY = 0.06f
private const val PHASE_SPEED = 1f + MAX_STAGGERED_ROWS * ROW_DELAY

// How far a row shrinks at the bottom of its dip.
private const val DIP_SHRINK = 0.04f

/**
 * What the queue does when shuffle is toggled. That reorders every row at once, and letting the
 * list animate it itself sent hundreds of rows flying across huge distances simultaneously (worst
 * on a cold start, when the queue is the whole library). Instead the list's own placement
 * animation is held off for a moment ([isHoldingPlacement]) and the rows on screen play a short,
 * bounded cascade ([progress]) of their own.
 */
@Stable
internal class ShuffleCascade {
    val progress = Animatable(1f)

    var isHoldingPlacement by mutableStateOf(false)
        private set

    /** How many cascades have been asked for; a change starts the next one. */
    var requests by mutableIntStateOf(0)
        private set

    fun request() {
        isHoldingPlacement = true
        requests++
    }

    fun release() {
        isHoldingPlacement = false
    }
}

@Composable
internal fun rememberShuffleCascade(isShuffle: Boolean): ShuffleCascade {
    val cascade = remember { ShuffleCascade() }
    val lastShuffle = remember { booleanArrayOf(isShuffle) }
    // A SideEffect, not a LaunchedEffect: it runs before the list is measured, so the rows are told
    // to hold still before the reordered queue can reach them.
    SideEffect {
        if (lastShuffle[0] != isShuffle) {
            lastShuffle[0] = isShuffle
            cascade.request()
        }
    }
    LaunchedEffect(cascade.requests) {
        if (cascade.requests == 0) return@LaunchedEffect
        cascade.progress.snapTo(0f)
        cascade.progress.animateTo(1f, tween(CASCADE_MS, easing = FastOutSlowInEasing))
        // Rows keep settling into the new order for a beat after the cascade ends.
        delay(SETTLE_MS)
        cascade.release()
    }
    return cascade
}

/** How far through its own dip a row is, 0 to 1: rows further down start later. */
internal fun cascadePhase(
    progress: Float,
    rowFromTop: Int,
): Float = (progress * PHASE_SPEED - rowFromTop * ROW_DELAY).coerceIn(0f, 1f)

/** How deep the dip is at [phase]: 0 at both ends, 1 in the middle. */
internal fun cascadeDip(phase: Float): Float = sin(phase * PI.toFloat())

/**
 * A quick cascade down the visible rows: each fades down and shrinks a touch, then comes back in
 * the new order, a moment after the row above it. A no-op once [ShuffleCascade.progress] is done.
 */
internal fun Modifier.shuffleCascade(
    cascade: ShuffleCascade,
    position: Int,
    firstVisibleIndex: () -> Int,
): Modifier =
    graphicsLayer {
        val progress = cascade.progress.value
        if (progress < 1f) {
            val rowFromTop = (position - firstVisibleIndex()).coerceIn(0, MAX_STAGGERED_ROWS)
            val dip = cascadeDip(cascadePhase(progress, rowFromTop))
            alpha = 1f - dip
            scaleX = 1f - DIP_SHRINK * dip
            scaleY = 1f - DIP_SHRINK * dip
        }
    }
