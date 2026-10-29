package com.vui.vaporwave.ui.screens.search

import androidx.compose.animation.core.Animatable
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
import com.vui.vaporwave.ui.components.TrackItem
import kotlinx.coroutines.delay

/**
 * The sorted result rows with the sort / shuffle toolbar floating over them. [bottomPadding] keeps
 * the rows clear of the mini player below.
 */
@Composable
internal fun SearchResults(
    sortedResults: List<AudioTrack>,
    currentTrack: AudioTrack?,
    closestMatchId: Long?,
    dismissedHighlightId: Long?,
    animatedTrackIds: MutableSet<Long>,
    sortOption: SearchSortOption,
    onSortOptionSelected: (SearchSortOption) -> Unit,
    sortDirection: SearchSortDirection,
    onSortDirectionSelected: (SearchSortDirection) -> Unit,
    bottomPadding: Dp,
    onResultClick: (AudioTrack) -> Unit,
    onResultAdd: (AudioTrack) -> Unit,
    onShuffleClick: () -> Unit
) {
    val listState = rememberLazyListState()
    // Hides on scroll down, returns on any scroll up (and whenever the list is
    // back at its very top). The toolbar floats over the list rather than sitting
    // above it in the Column, with the list's top padding reserving its height --
    // so hiding/showing it animates only a translation/alpha and never changes
    // the list's own size mid-scroll (which would re-measure it every frame).
    var isToolbarVisible by remember { mutableStateOf(true) }
    var toolbarHeightPx by remember { mutableIntStateOf(0) }
    val toolbarHideFraction by animateFloatAsState(
        targetValue = if (isToolbarVisible) 0f else 1f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "search_toolbar_hide"
    )
    val toolbarScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Only starts hiding once scrolled past the toolbar's own height, so
                // it stays put while the user is still near the top of the results.
                val scrolledPastToolbar = listState.firstVisibleItemIndex > 0 ||
                    listState.firstVisibleItemScrollOffset > toolbarHeightPx
                if (available.y < -3f && scrolledPastToolbar) {
                    isToolbarVisible = false
                } else if (available.y > 3f) {
                    isToolbarVisible = true
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
            .collect { atTop -> if (atTop) isToolbarVisible = true }
    }
    val toolbarHeightDp = with(LocalDensity.current) { toolbarHeightPx.toDp() }

    // clipToBounds: the toolbar slides up *out of* this box and is cut off at its top
    // edge, instead of drawing over the search field above it while it leaves.
    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        LazyColumn(
            state = listState,
            // A real (layout-shrinking) padding, not just contentPadding -- see the
            // miniPlayerHeight comment above for why this needs to be measured, and
            // the matching comment in LibraryScreen's DetailTrackList for why
            // contentPadding alone isn't enough to keep rows from showing through
            // the mini player's transparent margins.
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(toolbarScrollConnection)
                // With the player hidden behind the landscape keyboard there's nothing
                // to clear below the list while it's up.
                .padding(bottom = bottomPadding),
            contentPadding = PaddingValues(bottom = 16.dp, top = toolbarHeightDp + 4.dp, start = 8.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(items = sortedResults, key = { _, track -> track.id }) { index, track ->
                // Rows genuinely new to the composition (a track that wasn't already
                // showing, and hasn't already played its entrance elsewhere in this
                // search session) animate in; rows that were already visible, or are
                // scrolling back into view after having played once already, appear
                // immediately at full opacity instead of replaying. Staggered by list
                // position for a ripple-down-the-list reveal instead of every row
                // popping in at once -- capped low and quick so scrolling to reveal
                // further rows doesn't feel like it's lagging behind the scroll.
                val alreadyAnimated = remember(track.id) { track.id in animatedTrackIds }
                val appear = remember { Animatable(if (alreadyAnimated) 1f else 0f) }
                LaunchedEffect(Unit) {
                    if (!alreadyAnimated) {
                        // Marked immediately, not after the animation completes --
                        // scrolling this row out of view mid-animation cancels this
                        // effect before it would otherwise get marked, which would
                        // make it replay from scratch instead of just appearing.
                        animatedTrackIds += track.id
                        delay(minOf(index, 4) * 6L)
                        appear.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
                    }
                }
                TrackItem(
                    track = track,
                    isPlayingThisTrack = currentTrack?.id == track.id,
                    isHighlighted = track.id == closestMatchId && track.id != dismissedHighlightId,
                    onAdd = { onResultAdd(track) },
                    onClick = { onResultClick(track) },
                    modifier = Modifier
                        .animateItem()
                        .graphicsLayer {
                            alpha = appear.value
                            val fromScale = 0.92f
                            scaleX = fromScale + (1f - fromScale) * appear.value
                            scaleY = fromScale + (1f - fromScale) * appear.value
                            translationY = (1f - appear.value) * 18.dp.toPx()
                        }
                )
            }
        }
        if (toolbarHideFraction < 1f) {
            SearchToolbar(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .onSizeChanged { toolbarHeightPx = it.height }
                    .graphicsLayer {
                        translationY = -toolbarHeightPx * toolbarHideFraction
                    }
                    .background(MaterialTheme.colorScheme.background),
                sortOption = sortOption,
                onSortOptionSelected = onSortOptionSelected,
                sortDirection = sortDirection,
                onSortDirectionSelected = onSortDirectionSelected,
                onShuffleClick = onShuffleClick
            )
        }
    }
}
