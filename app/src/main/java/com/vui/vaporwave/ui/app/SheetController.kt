package com.vui.vaporwave.ui.app

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import com.vui.vaporwave.ui.MusicViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Position of the Now Playing sheet. [progress] is how far it is open: 0 = collapsed to the mini
 * player, 1 = full screen. Kept as a progress fraction rather than a pixel offset so it stays
 * valid before the container has been measured. Dragging the mini player drives this directly,
 * which is what lets the sheet sit at any in-between position under the finger.
 */
@Stable
class SheetController(
    private val scope: CoroutineScope,
    private val viewModel: MusicViewModel
) {
    val progress = Animatable(0f)
    var containerHeightPx by mutableFloatStateOf(0f)

    /** Settles to whichever end is closer, unless the fling was fast enough to decide it. */
    fun settle(velocityPxPerSec: Float) {
        scope.launch {
            val flingUp = velocityPxPerSec < -800f
            val flingDown = velocityPxPerSec > 800f
            val target = when {
                flingUp -> 1f
                flingDown -> 0f
                else -> if (progress.value > 0.4f) 1f else 0f
            }
            progress.animateTo(target, tween(durationMillis = 250))
            viewModel.navigation.setNowPlayingExpanded(target == 1f)
        }
    }

    fun dragBy(deltaPx: Float) {
        if (containerHeightPx <= 0f) return
        scope.launch {
            // Drag up is negative, and up means "more open".
            val next = (progress.value - deltaPx / containerHeightPx).coerceIn(0f, 1f)
            progress.snapTo(next)
        }
    }

    /**
     * Lets the sheet be dragged down from anywhere in its body, not just the header, while still
     * leaving its content scrollable: the drag only starts moving the sheet once the content
     * itself has nothing left to consume (i.e. it's scrolled to the top).
     */
    val nestedScroll: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            // Dragging back up while partly collapsed re-opens the sheet before the
            // content is allowed to scroll.
            if (available.y < 0f && progress.value < 1f) {
                dragBy(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            // Downward drag the content couldn't use means it's at the top -- take it
            // and collapse instead of letting the scroll overscroll in place.
            if (available.y > 0f) {
                dragBy(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (progress.value < 1f) {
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
fun rememberSheetController(viewModel: MusicViewModel): SheetController {
    val scope = rememberCoroutineScope()
    val controller = remember(viewModel, scope) { SheetController(scope, viewModel) }
    // Tapping the mini player, the collapse button, or system back all go through the ViewModel
    // flag; this drives the animation to match whenever it changes.
    LaunchedEffect(controller) {
        viewModel.navigation.isNowPlayingExpanded.collectLatest { expanded ->
            val target = if (expanded) 1f else 0f
            if (controller.progress.value != target) {
                controller.progress.animateTo(target, tween(durationMillis = 300))
            }
        }
    }
    return controller
}
