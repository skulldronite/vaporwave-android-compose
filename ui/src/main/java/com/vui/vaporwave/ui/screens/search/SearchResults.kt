package com.vui.vaporwave.ui.screens.search

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import kotlinx.collections.immutable.ImmutableList

private const val TOOLBAR_SCROLL_THRESHOLD = 3f

/**
 * The sorted result rows with the sort / shuffle toolbar floating over them. [bottomPadding] keeps
 * the rows clear of the mini player below.
 */
@Composable
internal fun SearchResults(
    sortedResults: ImmutableList<AudioTrack>,
    currentTrack: AudioTrack?,
    closestMatchId: Long?,
    dismissedHighlightId: Long?,
    rowEntrances: RowEntranceTracker,
    sortOption: SearchSortOption,
    onSortOptionSelect: (SearchSortOption) -> Unit,
    sortDirection: SearchSortDirection,
    onSortDirectionSelect: (SearchSortDirection) -> Unit,
    bottomPadding: Dp,
    onResultClick: (AudioTrack) -> Unit,
    onResultAdd: (AudioTrack) -> Unit,
    onShuffleClick: () -> Unit,
) {
    val listState = rememberLazyListState()
    // Hides on scroll down, returns on any scroll up (and whenever the list is
    // back at its very top). The toolbar floats over the list rather than sitting
    // above it in the Column, with the list's top padding reserving its height --
    // so hiding/showing it animates only a translation/alpha and never changes
    // the list's own size mid-scroll (which would re-measure it every frame).
    var isToolbarVisible by remember { mutableStateOf(true) }
    val density = LocalDensity.current
    // Starts at the toolbar's usual height so the first measurement does not shift the list.
    var toolbarHeightPx by remember { mutableIntStateOf(with(density) { 56.dp.roundToPx() }) }
    val toolbarHideFraction by animateFloatAsState(
        targetValue = if (isToolbarVisible) 0f else 1f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "search_toolbar_hide",
    )
    val toolbarScrollConnection =
        remember {
            searchToolbarScrollConnection(listState, { toolbarHeightPx }) { isToolbarVisible = it }
        }
    SearchToolbarTopEffect(listState, onAtTop = { isToolbarVisible = true })
    val toolbarHeightDp = with(density) { toolbarHeightPx.toDp() }

    // clipToBounds: the toolbar slides up *out of* this box and is cut off at its top
    // edge, instead of drawing over the search field above it while it leaves.
    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        LazyColumn(
            state = listState,
            // A real (layout-shrinking) padding, not just contentPadding: the mini player is a pill with
            // transparent margins, and rows must never show through them.
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(toolbarScrollConnection)
                    // With the player hidden behind the landscape keyboard there's nothing
                    // to clear below the list while it's up.
                    .padding(bottom = bottomPadding),
            contentPadding = PaddingValues(bottom = 16.dp, top = toolbarHeightDp + 4.dp, start = 8.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(items = sortedResults, key = { _, track -> track.id }) { index, track ->
                SearchResultRow(
                    index,
                    track,
                    rowEntrances,
                    currentTrack?.id == track.id,
                    track.id == closestMatchId && track.id != dismissedHighlightId,
                    onClick = {
                        onResultClick(track)
                    },
                    onAdd = { onResultAdd(track) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (toolbarHideFraction < 1f) {
            SearchToolbar(
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .onSizeChanged { toolbarHeightPx = it.height }
                        .graphicsLayer {
                            translationY = -toolbarHeightPx * toolbarHideFraction
                        }.background(MaterialTheme.colorScheme.background),
                sortOption = sortOption,
                onSortOptionSelect = onSortOptionSelect,
                sortDirection = sortDirection,
                onSortDirectionSelect = onSortDirectionSelect,
                onShuffleClick = onShuffleClick,
            )
        }
    }
}

private fun searchToolbarScrollConnection(
    listState: LazyListState,
    toolbarHeight: () -> Int,
    onVisible: (Boolean) -> Unit,
): NestedScrollConnection =
    object : NestedScrollConnection {
        override fun onPreScroll(
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            // Only starts hiding once scrolled past the toolbar's own height, so
            // it stays put while the user is still near the top of the results.
            val scrolledPastToolbar =
                listState.firstVisibleItemIndex > 0 ||
                    listState.firstVisibleItemScrollOffset > toolbarHeight()
            if (available.y < -TOOLBAR_SCROLL_THRESHOLD && scrolledPastToolbar) {
                onVisible(false)
            } else if (available.y > TOOLBAR_SCROLL_THRESHOLD) {
                onVisible(true)
            }
            return Offset.Zero
        }
    }

@Composable
private fun SearchToolbarTopEffect(
    listState: LazyListState,
    onAtTop: () -> Unit,
) {
    val currentOnAtTop by rememberUpdatedState(onAtTop)
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
            .collect { atTop -> if (atTop) currentOnAtTop() }
    }
}
