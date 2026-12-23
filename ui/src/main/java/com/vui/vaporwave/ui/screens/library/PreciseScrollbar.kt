package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlin.math.roundToInt

internal val PRECISE_SCROLLBAR_WIDTH = 20.dp

// Extra breathing room from the screen edge so the precise scrollbar's touch area doesn't
// overlap the system's edge-swipe-back gesture zone on devices with fullscreen gesture nav.
internal val PRECISE_SCROLLBAR_EDGE_INSET = 10.dp

/**
 * A precise, position-proportional scrollbar (thumb reflects exact scroll position and viewport
 * fraction). Drag anywhere along the track to jump straight there, unlike the alphabetical index.
 *
 * [onJump] is called with the track index to show (see AlphabetScrollbar for why the list's owner
 * does the scrolling). [indexOffset] is the number of non-track items ahead of the tracks in the
 * list (album/artist detail's collapsing header is a real item 0), subtracted so the thumb follows
 * progress through the *tracks*.
 */
@Composable
internal fun PreciseScrollbar(
    itemCount: Int,
    listState: LazyListState,
    onJump: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    indexOffset: Int = 0,
) {
    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    // The gesture below must keep running while these change, so it reads them through state
    // instead of being restarted by them (a restart would drop the drag in progress).
    val currentItemCount = rememberUpdatedState(itemCount)
    val currentOnJump = rememberUpdatedState(onJump)
    val metrics = rememberPreciseScrollMetrics(listState, itemCount, indexOffset)

    Box(
        modifier =
            modifier
                .width(PRECISE_SCROLLBAR_WIDTH)
                // Landscape: it already sits PRECISE_SCROLLBAR_EDGE_INSET in from the edge, so leave the
                // edge itself to the system back gesture.
                .then(if (rememberIsLandscape()) Modifier else Modifier.systemGestureExclusion())
                .onSizeChanged { trackHeightPx = it.height.toFloat() }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isDragging = true
                        try {
                            fun jumpTo(y: Float) {
                                val fraction = scrollbarFraction(y, size.height.toFloat(), metrics.thumb.value)
                                currentOnJump.value(
                                    scrollbarTargetIndex(fraction, metrics.maximum.value, currentItemCount.value),
                                )
                            }
                            down.consume()
                            jumpTo(down.position.y)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change =
                                    event.changes.firstOrNull { it.id == down.id }?.takeIf { it.pressed } ?: break
                                change.consume()
                                jumpTo(change.position.y)
                            }
                        } finally {
                            isDragging = false
                        }
                    }
                },
    ) {
        // Track line
        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .width(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        )

        // Draggable thumb
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(0, (metrics.progress.value * trackHeightPx * (1f - metrics.thumb.value)).roundToInt())
                    }.fillMaxHeight(metrics.thumb.value)
                    .width(if (isDragging) 8.dp else 5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary),
        )
    }
}
