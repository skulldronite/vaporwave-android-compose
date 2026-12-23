package com.vui.vaporwave.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.vui.vaporwave.ui.rememberIsLandscape

/**
 * One-handed "reachability" gesture: pulling down again once a list is already at the top pushes
 * the top bar and content down (and enlarges the title) so they're easier to reach one-handed,
 * then springs back once released. The mini player stays docked at the bottom rather than moving
 * with the rest -- it should always stay reachable/visible.
 *
 * [pullProgress] is deliberately handed out as a MutableFloatState rather than read with `by`:
 * the gesture writes it every touch-move frame during the pull, and the settle spring-back writes
 * it every animation frame on release. Readers read `.floatValue` inside their own lambdas, so a
 * drag/settle frame only re-walks the spacer + top bar instead of the whole screen.
 */
@Stable
class ReachabilityState {
    val pullProgress = mutableFloatStateOf(0f)

    /**
     * Separate from [pullProgress] itself -- a plain gesture-opened pull also settles to exactly
     * 1f, so deriving "locked" from pullProgress >= 1f (an earlier version of this) made every
     * gesture-opened pull un-closable by scrolling too, not just the toggle's. Only this flag, not
     * the pull amount, decides whether scrolling is allowed to retract it.
     */
    var isLocked by mutableStateOf(false)
        private set

    /** One-handed reach isn't offered in landscape (width/height are too tight to give up space to it). */
    fun isActive(isLandscape: Boolean): Boolean = isLocked && !isLandscape

    fun toggleLocked() {
        val newLocked = !isLocked
        isLocked = newLocked
        pullProgress.floatValue = if (newLocked) 1f else 0f
    }
}

/**
 * The user's toggle is remembered, just not applied while landscape: the pull is forced closed on
 * entering, and restored to match the toggle on returning.
 */
@Composable
fun rememberReachabilityState(): ReachabilityState {
    val state = remember { ReachabilityState() }
    val isLandscape = rememberIsLandscape()
    LaunchedEffect(isLandscape) {
        state.pullProgress.floatValue = if (!isLandscape && state.isLocked) 1f else 0f
    }
    return state
}
