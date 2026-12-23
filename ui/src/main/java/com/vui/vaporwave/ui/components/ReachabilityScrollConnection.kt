package com.vui.vaporwave.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

/** The scroll handling behind [ReachabilityPullBox]. */
internal class ReachabilityScrollConnection(
    private val maxPullPx: Float,
    private val pullProgress: State<() -> Float>,
    private val onPullProgressChange: State<(Float) -> Unit>,
    private val isPagerScrollInProgress: State<() -> Boolean>,
    private val isLocked: State<Boolean>,
    private val isEnabled: State<Boolean>,
) : NestedScrollConnection {
    // Scrolling further up (away from the top) retracts an open pull first, before the content itself scrolls.
    // This is the only way to dismiss reachability mode, unless it's locked (opened via the Now Playing toggle),
    // in which case only that same toggle can close it.
    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val current = currentPullPx()
        val retracts = isPullScroll(source) && !isLocked.value && current > 0f && available.y < 0f
        return if (retracts) pullTo(retractedPull(current, available.y)) else Offset.Zero
    }

    // Once the content can't consume any more downward drag (already at the top), extend the pull instead of
    // letting it bounce.
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val current = currentPullPx()
        val extended =
            if (isPullScroll(source) && available.y > 0f) {
                extendedPull(current, available.y, maxPullPx)
            } else {
                current
            }
        return if (extended == current) Offset.Zero else pullTo(extended)
    }

    // Snap open (stays pulled down for one-handed reach) once pulled far enough; otherwise spring back. Once open,
    // it only closes when the user scrolls the content back up (onPreScroll), not merely by releasing. Skipped
    // while the pager is still settling its own horizontal swipe, which caused a visible hitch.
    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        if (isEnabled.value && !isPagerScrollInProgress.value()) settle()
        return Velocity.Zero
    }

    // The pull is never touched while a horizontal page swipe is in progress: doing so fought the pager's own
    // gesture handling and broke its transitions.
    private fun isPullScroll(source: NestedScrollSource): Boolean =
        source == NestedScrollSource.UserInput && isEnabled.value && !isPagerScrollInProgress.value()

    private fun currentPullPx(): Float = pullProgress.value() * maxPullPx

    private fun pullTo(newPullPx: Float): Offset {
        val delta = newPullPx - currentPullPx()
        onPullProgressChange.value(newPullPx / maxPullPx)
        return Offset(0f, delta)
    }

    private suspend fun settle() {
        val current = currentPullPx()
        if (current > 0f) {
            val target = reachabilitySettleTarget(current, maxPullPx)
            animate(initialValue = current, targetValue = target) { value, _ ->
                onPullProgressChange.value(value / maxPullPx)
            }
        }
    }
}
