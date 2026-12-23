package com.vui.vaporwave.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vui.vaporwave.model.QueueEntry
import kotlinx.collections.immutable.ImmutableList

/**
 * The playback queue, shown in place of the album art on Now Playing. Rows are in play order; the
 * handle on the right drags a song up or down (and it keeps the song under the finger while the
 * rows around it shift out of the way). Dropping commits the new position to the player.
 */
@Composable
fun QueuePanel(
    entries: ImmutableList<QueueEntry>,
    onEntryClick: (position: Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    /** Toggling shuffle reorders the whole queue at once -- see [ShuffleCascade]. */
    isShuffle: Boolean,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val drag = rememberQueueDragState(listState, entries, onMove)
    val cascade = rememberShuffleCascade(isShuffle)
    val items = drag.items

    LaunchedEffect(entries) { drag.adoptQueue() }
    LaunchedEffect(drag.isDragging) {
        if (drag.isDragging) drag.autoScrollWhileDragging()
    }

    QueuePlaybackFollowEffect(entries, items.indexOfFirst { it.isCurrent }, items.lastIndex, listState, drag)

    Column(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Text(
            text = "Queue • ${items.size}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
        )
        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { drag.listWidthPx = it.width.toFloat() },
            contentPadding = PaddingValues(start = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(items, key = { _, entry -> entry.key }) { position, entry ->
                val rowModifier =
                    if (drag.draggedPosition == position) {
                        Modifier
                            .zIndex(1f)
                            .graphicsLayer { translationY = drag.clampedDragOffset() }
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp))
                    } else {
                        (if (cascade.isHoldingPlacement) Modifier else Modifier.animateItem())
                            .shuffleCascade(cascade, position) { listState.firstVisibleItemIndex }
                    }
                QueueRow(
                    entry = entry,
                    onClick = { onEntryClick(position) },
                    modifier = rowModifier,
                    handleModifier = Modifier.queueDragHandle(drag, entry.key),
                    onMoveUp = if (position > 0) ({ onMove(position, position - 1) }) else null,
                    onMoveDown = if (position < items.lastIndex) ({ onMove(position, position + 1) }) else null,
                )
            }
        }
    }
}

@Composable
private fun QueuePlaybackFollowEffect(
    entries: ImmutableList<QueueEntry>,
    currentPosition: Int,
    lastIndex: Int,
    listState: LazyListState,
    drag: QueueDragState,
) {
    // Follows playback: whenever the playing song changes (e.g. pressing next repeatedly), scrolls
    // just far enough that the row *after* it is fully in view too, so you always see what's coming
    // instead of the playing row sitting stuck at the bottom edge. Left alone while dragging.
    LaunchedEffect(currentPosition) {
        if (currentPosition < 0 || drag.isDragging) return@LaunchedEffect
        val layout = listState.layoutInfo
        val nextPosition = (currentPosition + 1).coerceAtMost(lastIndex)
        val next = layout.visibleItemsInfo.firstOrNull { it.index == nextPosition }
        when {
            // Out of view entirely (a long jump): bring it up near the top, previous song in view.
            next == null -> {
                listState.animateScrollToItem((currentPosition - 1).coerceAtLeast(0))
            }

            next.offset + next.size > layout.viewportEndOffset -> {
                listState.animateScrollBy((next.offset + next.size - layout.viewportEndOffset).toFloat())
            }

            next.offset < layout.viewportStartOffset -> {
                listState.animateScrollBy((next.offset - layout.viewportStartOffset).toFloat())
            }
        }
    }

    // Opens scrolled to what's playing, with the song before it still in view.
    LaunchedEffect(Unit) {
        val playing = entries.indexOfFirst { it.isCurrent }
        if (playing > 0) listState.scrollToItem(playing - 1)
    }
}
