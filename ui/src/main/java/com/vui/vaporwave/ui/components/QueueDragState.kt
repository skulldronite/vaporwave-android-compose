package com.vui.vaporwave.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.QueueEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The drag-to-reorder state behind [QueuePanel]. While a row is held, [items] is a local copy that
 * is reordered live (so the row under the finger stays put while the rows around it shift out of
 * the way); the real queue is adopted again as soon as nothing is being dragged. Dropping commits
 * the new position through `onMove`.
 *
 * [entries] and [onMove] are read through [State] so a long-lived gesture always sees the latest
 * values rather than the ones captured when it started.
 */
@Stable
internal class QueueDragState(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val entries: State<List<QueueEntry>>,
    private val onMove: State<(from: Int, to: Int) -> Unit>,
    // How far past the list's edge (or past the handle's column, sideways) the finger can go
    // before the drag counts as having left the touch zone.
    private val exitMarginPx: Float,
    // How close to the list's top or bottom edge a held row starts scrolling the list.
    private val edgeZonePx: Float,
    private val maxScrollPerFramePx: Float,
) {
    var items by mutableStateOf(entries.value)
        private set
    var draggedPosition by mutableStateOf<Int?>(null)
        private set
    private var dragOffsetPx by mutableFloatStateOf(0f)
    private var dragStartPosition = 0
    private var originalKeys: List<Long> = emptyList()

    /** The list's width, to tell a drag off to the side from one along the handle's column. */
    var listWidthPx = 0f

    val isDragging: Boolean get() = draggedPosition != null

    /** Adopts the real queue, unless a drag is mid-way and the partly reordered copy has to stay put. */
    fun adoptQueue() {
        if (draggedPosition != null && queueChanged()) onDragCancel()
        if (draggedPosition == null) items = entries.value
    }

    /**
     * Where the dragged row is actually drawn: the finger's offset, held inside the list's own
     * bounds, so dragging over the title or below the list never slides the row out of the clipped
     * list. The raw offset keeps tracking the finger, so the row picks up again when it comes back.
     */
    fun clampedDragOffset(): Float {
        val current = draggedPosition
        val layout = listState.layoutInfo
        val info = layout.visibleItemsInfo.firstOrNull { it.index == current }
        return when {
            current == null -> {
                0f
            }

            info == null -> {
                dragOffsetPx
            }

            else -> {
                val min = layout.viewportStartOffset - info.offset.toFloat()
                val max = layout.viewportEndOffset - info.size - info.offset.toFloat()
                dragOffsetPx.coerceIn(min, max.coerceAtLeast(min))
            }
        }
    }

    fun onDragStart(key: Long) {
        items = entries.value
        originalKeys = items.map { it.key }
        draggedPosition = items.indexOfFirst { it.key == key }.takeIf { it >= 0 }
        dragStartPosition = draggedPosition ?: 0
        dragOffsetPx = 0f
    }

    private fun queueChanged(): Boolean {
        val current = entries.value
        return current.size != originalKeys.size || current.indices.any { current[it].key != originalKeys[it] }
    }

    fun onDragEnd() {
        if (queueChanged()) {
            onDragCancel()
            return
        }
        val to = draggedPosition
        draggedPosition = null
        dragOffsetPx = 0f
        if (to != null && to != dragStartPosition) onMove.value(dragStartPosition, to)
    }

    fun onDragCancel() {
        draggedPosition = null
        dragOffsetPx = 0f
        items = entries.value
    }

    /** [pointerX] is relative to the drag handle, which is [handleWidthPx] wide. */
    fun onDrag(
        pointerX: Float,
        dragY: Float,
        handleWidthPx: Float,
    ) {
        if (queueChanged()) {
            onDragCancel()
        } else {
            draggedPosition?.let { dragRow(it, pointerX, dragY, handleWidthPx) }
        }
    }

    private fun dragRow(
        current: Int,
        pointerX: Float,
        dragY: Float,
        handleWidthPx: Float,
    ) {
        dragOffsetPx += dragY
        val layout = listState.layoutInfo
        // Out of the touch zone: above the list or off to the side sends the row to the top, below the list sends
        // it to the end.
        val toFirst =
            layout.visibleItemsInfo.firstOrNull { it.index == current }?.let { info ->
                val rawCenter = info.offset + info.size / 2f + dragOffsetPx
                val outSide =
                    pointerX < -(listWidthPx - handleWidthPx) - exitMarginPx ||
                        pointerX > handleWidthPx + exitMarginPx
                when {
                    outSide || rawCenter < layout.viewportStartOffset - exitMarginPx -> true
                    rawCenter > layout.viewportEndOffset + exitMarginPx -> false
                    else -> null
                }
            }
        if (toFirst == null) swapIfOverAnotherRow() else dropAtEdge(toFirst)
    }

    private fun dropAtEdge(toFirst: Boolean) {
        val current = draggedPosition ?: return
        val reordered = items.toMutableList()
        val song = reordered.removeAt(current)
        val toIndex = if (toFirst) 0 else reordered.size
        reordered.add(toIndex, song)
        items = reordered
        draggedPosition = null
        dragOffsetPx = 0f
        if (dragStartPosition != toIndex) onMove.value(dragStartPosition, toIndex)
        scope.launch { listState.animateScrollToItem(if (toFirst) 0 else reordered.lastIndex) }
    }

    // Swaps the dragged row with whichever fully visible row its centre has moved over. Only a
    // fully visible row qualifies: a half-visible one at an edge has a clipped, shifting position,
    // and swapping with it makes the list jump.
    private fun swapIfOverAnotherRow() {
        val layout = listState.layoutInfo
        val info = layout.visibleItemsInfo.firstOrNull { it.index == draggedPosition }
        val target =
            info?.let { dragged ->
                val draggedCenter = dragged.offset + dragged.size / 2f + clampedDragOffset()
                layout.visibleItemsInfo.firstOrNull {
                    it.index != dragged.index &&
                        it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset &&
                        draggedCenter >= it.offset && draggedCenter <= it.offset + it.size
                }
            }
        if (info != null && target != null) {
            val reordered = items.toMutableList()
            reordered.add(target.index, reordered.removeAt(info.index))
            items = reordered
            draggedPosition = target.index
            // The row now lays out at the target's slot, so the finger-following offset is measured from there.
            dragOffsetPx -= (target.offset - info.offset)
        }
    }

    /**
     * While a row is held near the top or bottom edge, scrolls the list a little every frame (faster
     * the closer to the edge). Tied to the frame clock rather than pointer events, which only
     * arrive when the finger moves and make the scroll stutter. Whatever it scrolls is added to the
     * drag offset so the row stays under the finger instead of sliding away from it.
     */
    suspend fun autoScrollWhileDragging() {
        while (true) {
            if (queueChanged()) {
                onDragCancel()
                return
            }
            val current = draggedPosition ?: return
            val layout = listState.layoutInfo
            val info = layout.visibleItemsInfo.firstOrNull { it.index == current }
            if (info != null) {
                val center = info.offset + info.size / 2f + dragOffsetPx
                val towardStart = (layout.viewportStartOffset + edgeZonePx - center) / edgeZonePx
                val towardEnd = (center - (layout.viewportEndOffset - edgeZonePx)) / edgeZonePx
                val delta =
                    when {
                        towardStart > 0f -> -towardStart.coerceAtMost(1f) * maxScrollPerFramePx
                        towardEnd > 0f -> towardEnd.coerceAtMost(1f) * maxScrollPerFramePx
                        else -> 0f
                    }
                if (delta != 0f) {
                    dragOffsetPx += listState.scrollBy(delta)
                    swapIfOverAnotherRow()
                }
            }
            withFrameNanos { }
        }
    }
}

@Composable
internal fun rememberQueueDragState(
    listState: LazyListState,
    entries: ImmutableList<QueueEntry>,
    onMove: (from: Int, to: Int) -> Unit,
): QueueDragState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val latestEntries = rememberUpdatedState(entries)
    val latestOnMove = rememberUpdatedState(onMove)
    return remember(listState, density) {
        with(density) {
            QueueDragState(
                listState = listState,
                scope = scope,
                entries = latestEntries,
                onMove = latestOnMove,
                exitMarginPx = 36.dp.toPx(),
                edgeZonePx = 56.dp.toPx(),
                maxScrollPerFramePx = 10.dp.toPx(),
            )
        }
    }
}

/** Makes a row's drag handle start, track and finish the reorder drag of the row with [key]. */
internal fun Modifier.queueDragHandle(
    state: QueueDragState,
    key: Long,
): Modifier =
    pointerInput(state, key) {
        detectDragGestures(
            onDragStart = { state.onDragStart(key) },
            onDragEnd = state::onDragEnd,
            onDragCancel = state::onDragCancel,
        ) { change, dragAmount ->
            change.consume()
            state.onDrag(change.position.x, dragAmount.y, size.width.toFloat())
        }
    }
