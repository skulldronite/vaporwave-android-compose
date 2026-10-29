package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val PRECISE_SCROLLBAR_WIDTH = 20.dp

// Extra breathing room from the screen edge so the precise scrollbar's touch area doesn't
// overlap the system's edge-swipe-back gesture zone on devices with fullscreen gesture nav.
internal val PRECISE_SCROLLBAR_EDGE_INSET = 10.dp

/**
 * A precise, position-proportional scrollbar (thumb reflects exact scroll position and viewport
 * fraction). Drag anywhere along the track to jump straight there, unlike the alphabetical index.
 */
@Composable
internal fun PreciseScrollbar(
    itemCount: Int,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    // See the identical parameter on AlphabetScrollbar for why album detail overrides this.
    onJump: ((index: Int) -> Unit)? = null,
    // Album/artist detail's collapsing header lives as a real item 0 in the same LazyColumn, so
    // listState.firstVisibleItemIndex runs indexOffset ahead of a position within itemCount --
    // subtracted back out below so the thumb still reflects progress through the *tracks*, not
    // the tracks-plus-header list.
    indexOffset: Int = 0
) {
    val coroutineScope = rememberCoroutineScope()
    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    // layoutInfo changes on every frame of a scroll, so reading it directly in the composable
    // body would recompose this scrollbar every frame. derivedStateOf narrows that down to the
    // frames where the values actually change.
    val maxFirstIndex by remember(itemCount) {
        derivedStateOf {
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            (itemCount - visibleCount).coerceAtLeast(1)
        }
    }
    val thumbFraction by remember(itemCount) {
        derivedStateOf {
            val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            (visibleCount.toFloat() / itemCount).coerceIn(0.1f, 1f)
        }
    }
    val progress by remember(itemCount, indexOffset) {
        derivedStateOf {
            ((listState.firstVisibleItemIndex - indexOffset).toFloat() / maxFirstIndex).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = modifier
            .width(PRECISE_SCROLLBAR_WIDTH)
            // Landscape: it already sits PRECISE_SCROLLBAR_EDGE_INSET in from the edge, so leave the
            // edge itself to the system back gesture.
            .then(if (rememberIsLandscape()) Modifier else Modifier.systemGestureExclusion())
            .onGloballyPositioned { trackHeightPx = it.size.height.toFloat() }
            .pointerInput(itemCount, maxFirstIndex) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isDragging = true
                    val height = size.height.toFloat()
                    fun scrollToY(y: Float) {
                        val fraction = (y / height).coerceIn(0f, 1f)
                        val targetIndex = (fraction * maxFirstIndex).roundToInt().coerceIn(0, itemCount - 1)
                        if (onJump != null) {
                            onJump(targetIndex)
                        } else {
                            coroutineScope.launch { listState.scrollToItem(targetIndex) }
                        }
                    }
                    down.consume()
                    scrollToY(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        scrollToY(change.position.y)
                    }
                    isDragging = false
                }
            }
    ) {
        // Track line
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxHeight()
                .width(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        )

        // Draggable thumb
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, (progress * trackHeightPx * (1f - thumbFraction)).roundToInt()) }
                .fillMaxHeight(thumbFraction)
                .width(if (isDragging) 8.dp else 5.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
