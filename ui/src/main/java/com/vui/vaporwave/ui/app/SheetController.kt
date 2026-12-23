package com.vui.vaporwave.ui.app

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.vui.vaporwave.ui.state.NavigationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val SETTLE_DURATION_MS = 250
private const val FOLLOW_DURATION_MS = 300

/**
 * Position of the Now Playing sheet. [progress] is how far it is open: 0 = collapsed to the mini
 * player, 1 = full screen. Kept as a progress fraction rather than a pixel offset so it stays
 * valid before the container has been measured. Dragging the mini player drives this directly,
 * which is what lets the sheet sit at any in-between position under the finger.
 *
 * A drag writes [progress] at once (no coroutine per touch event) and stops any animation running;
 * at most one animation runs at a time. [onExpandedChange] is told where a drag or fling settled.
 */
@Stable
class SheetController(
    private val scope: CoroutineScope,
    private val onExpandedChange: (Boolean) -> Unit,
) {
    var progress by mutableFloatStateOf(0f)
        private set
    var containerHeightPx by mutableFloatStateOf(0f)

    private var animation: Job? = null

    /** Settles to whichever end is closer, unless the fling was fast enough to decide it. */
    fun settle(velocityPxPerSec: Float) {
        val target = sheetSettleTarget(progress, velocityPxPerSec)
        animateTo(target, SETTLE_DURATION_MS) { onExpandedChange(target == 1f) }
    }

    /** Animates to open or closed when something other than a drag changed whether the sheet is expanded. */
    fun follow(expanded: Boolean) {
        val target = if (expanded) 1f else 0f
        if (progress != target) animateTo(target, FOLLOW_DURATION_MS) {}
    }

    fun dragBy(deltaPx: Float) {
        if (containerHeightPx <= 0f) return
        animation?.cancel()
        animation = null
        // Drag up is negative, and up means "more open".
        progress = (progress - deltaPx / containerHeightPx).coerceIn(0f, 1f)
    }

    private fun consumeDrag(deltaY: Float): Offset {
        dragBy(deltaY)
        return Offset(0f, deltaY)
    }

    // A drag (or a newer animation) cancels this one, in which case [onFinish] does not run.
    private fun animateTo(
        target: Float,
        durationMillis: Int,
        onFinish: () -> Unit,
    ) {
        animation?.cancel()
        animation =
            scope.launch {
                animate(progress, target, animationSpec = tween(durationMillis)) { value, _ -> progress = value }
                onFinish()
            }
    }

    /**
     * Lets the sheet be dragged down from anywhere in its body, not just the header, while still
     * leaving its content scrollable: the drag only starts moving the sheet once the content
     * itself has nothing left to consume (i.e. it's scrolled to the top).
     */
    val nestedScroll: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // Dragging back up while partly collapsed re-opens the sheet before the content is allowed to scroll.
                val reopens = source == NestedScrollSource.UserInput && available.y < 0f && progress < 1f
                return if (reopens) consumeDrag(available.y) else Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // Downward drag the content couldn't use means it's at the top -- take it and collapse instead of
                // letting the scroll overscroll in place.
                val collapses = source == NestedScrollSource.UserInput && available.y > 0f
                return if (collapses) consumeDrag(available.y) else Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                if (progress < 1f) {
                    // Passed through with its sign intact: settle uses the same convention as a drag
                    // gesture's velocity, where negative is upward. Negating it here made a fast
                    // downward flick read as a fling *up* and snap the sheet back open instead of
                    // dismissing it.
                    settle(available.y)
                }
                return Velocity.Zero
            }
        }
}

@Composable
fun rememberSheetController(navigation: NavigationState): SheetController {
    val scope = rememberCoroutineScope()
    val controller =
        remember(navigation, scope) {
            SheetController(scope) { expanded -> navigation.setNowPlayingExpanded(expanded) }
        }
    // Tapping the mini player, the collapse button, or system back all go through the ViewModel
    // flag; this drives the animation to match whenever it changes.
    LaunchedEffect(controller) {
        navigation.isNowPlayingExpanded.collect { expanded -> controller.follow(expanded) }
    }
    return controller
}
