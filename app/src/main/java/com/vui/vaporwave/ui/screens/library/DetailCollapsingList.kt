package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Portrait detail layout with a hero / favourites header. The header (hero art + toolbar) is a
 * real item -- index 0 -- in the LazyColumn, not a separate overlay with its own hand-tracked
 * scroll position. Every earlier version of this (a NestedScrollConnection summing drag deltas,
 * reading listState back after a jump, precomputing a max-achievable-push ceiling) kept breaking
 * in a new way, because there were two independent trackers of "how far has this scrolled" -- the
 * list's real position, and an approximation of it -- and a scrollbar jump is exactly the kind of
 * instant, non-drag movement that exposes the gap between them. Making the header actual
 * scrollable content means there's only one source of truth: listState itself, always correct by
 * construction, including for jumps and clamped/short lists.
 */
@Composable
internal fun ColumnScope.DetailCollapsingList(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork?,
    favouriteTracks: List<AudioTrack>?,
    currentTrack: AudioTrack?,
    sortedTracks: List<AudioTrack>,
    sortOption: LibrarySortOption,
    availableSortOptions: List<LibrarySortOption>,
    showToolbar: Boolean,
    groupByDisc: Boolean,
    showGenreAlphabet: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onSortOptionSelected: (LibrarySortOption) -> Unit,
    onEditMetadata: (() -> Unit)?,
    onEditPlaylistArtwork: (() -> Unit)?,
    trackRows: LazyListScope.(highlightedTrackId: Long?) -> Unit
) {
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val heroCollapseFraction by remember {
        derivedStateOf {
            if (headerHeightPx <= 0) {
                0f
            } else if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / headerHeightPx.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    // Only album detail offered these (Name/Track Number) scrollbars in the first place;
    // now that album detail is grouped by disc and sorted by duration instead, neither
    // applies there any more than it does for artist/playlist/spotlight -- excluded
    // explicitly (rather than relying only on availableSortOptions no longer containing
    // TRACK_NUMBER) so this stays correct even if album detail's options change again.
    // Otherwise the only thing that switches between the two scrollbars is which sort
    // mode is active -- neither is additionally hidden for being "not scrollable enough".
    val tracksNumberable = !groupByDisc && availableSortOptions.contains(LibrarySortOption.TRACK_NUMBER)
    val showAlphabetScrollbar = (tracksNumberable && sortOption == LibrarySortOption.NAME) || showGenreAlphabet
    val showPreciseScrollbar = tracksNumberable && sortOption == LibrarySortOption.TRACK_NUMBER
    val canScroll by remember {
        derivedStateOf { listState.layoutInfo.totalItemsCount > listState.layoutInfo.visibleItemsInfo.size }
    }
    val coroutineScope = rememberCoroutineScope()
    // The header occupies item 0, so track index N in sortedTracks is list item N + 1 --
    // rememberTrackHighlight's indexOffset handles that translation for scrollToItem.
    val (highlightedTrackId, onAlphabetJump) = rememberTrackHighlight(sortedTracks, listState, indexOffset = 1)
    // The precise (Track Number) scrollbar scrolls when it can, same +1 offset as above.
    // When the list can't actually scroll there's nothing useful to scroll to anyway
    // (everything's already on screen), so it just reuses the same highlight-and-scroll
    // handler -- scrollToItem on an unscrollable list is a harmless no-op, leaving the
    // highlight as the only visible effect.
    val onPreciseJump: (Int) -> Unit = if (canScroll) {
        { index -> coroutineScope.launch { listState.scrollToItem(index + 1) } }
    } else {
        onAlphabetJump
    }

    // Room the list keeps free at its end for the scrollbar. The header is centred over the
    // *whole* width, so it gets the same amount again at its start -- otherwise it sat
    // off-centre (centred in the narrower list area), only snapping into place when the
    // pinned copy, which spans the full width, took over.
    val listEndReserve = when {
        showAlphabetScrollbar -> alphabetScrollbarReserve()
        showPreciseScrollbar -> PRECISE_SCROLLBAR_WIDTH + PRECISE_SCROLLBAR_EDGE_INSET
        else -> 0.dp
    }

    // The header's contents, shared by the real header item (which scrolls with the list) and
    // the pinned copy shown while the A-Z strip is being used.
    val pinned = rememberPinnedHeaderState(listState) { headerHeightPx }

    val headerInner: @Composable ColumnScope.() -> Unit = {
        DetailHeaderContent(
            title = title,
            subtitle = subtitle,
            heroArtwork = heroArtwork,
            favouriteTracks = favouriteTracks,
            currentTrack = currentTrack,
            showToolbar = showToolbar,
            sortOption = sortOption,
            availableSortOptions = availableSortOptions,
            onBack = onBack,
            onTrackClick = onTrackClick,
            onSortOptionSelected = onSortOptionSelected,
            onShuffleClick = { onShufflePlay(sortedTracks) },
            onEditMetadata = onEditMetadata,
            onEditPlaylistArtwork = onEditPlaylistArtwork
        )
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(pinned.nestedScrollConnection)) {
        LazyColumn(
            state = listState,
            // A real (layout-shrinking) padding, not just contentPadding -- contentPadding
            // only adds blank scroll space before the first/after the last item, it doesn't
            // shrink this LazyColumn's own clip bounds. Since the mini player floats as a
            // rounded pill with transparent margins around it (see MiniPlayer.kt), rows laid
            // out at the very bottom of a fillMaxSize list showed through those margins at
            // any scroll position, not just once scrolled to the true end -- shrinking the
            // list's own box means rows can never be placed there at all.
            modifier = Modifier
                .fillMaxSize()
                .padding(top = with(LocalDensity.current) { pinned.pinnedVisiblePx.toDp() }, bottom = bottomContentPadding),
            contentPadding = PaddingValues(
                bottom = 16.dp,
                top = 4.dp,
                end = listEndReserve
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = listEndReserve)
                        .onSizeChanged { headerHeightPx = it.height }
                        .graphicsLayer { alpha = 1f - heroCollapseFraction },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    headerInner()
                }
            }

            trackRows(highlightedTrackId)
        }

        pinned.pinnedOffsetPx?.let { offsetPx ->
            val pinnedFade = (1f - (offsetPx + pinned.pinnedCollapsePx) / headerHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(with(LocalDensity.current) { pinned.pinnedVisiblePx.toDp() })
                    .clipToBounds()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = listEndReserve)
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .offset {
                            IntOffset(0, (pinned.headerTopGapPx - offsetPx - pinned.pinnedCollapsePx).roundToInt())
                        }
                        .graphicsLayer { alpha = pinnedFade },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    headerInner()
                }
            }
        }

        if (showAlphabetScrollbar) {
            AlphabetScrollbar(
                labels = remember(sortedTracks, sortOption, showGenreAlphabet) {
                    trackLabelsFor(sortedTracks, if (showGenreAlphabet) sortOption else LibrarySortOption.NAME)
                },
                onJump = onAlphabetJump,
                onActiveChange = pinned::onAlphabetActiveChange,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // Stops above the mini player, like the list it belongs to.
                    .padding(bottom = bottomContentPadding)
                    // Its top edge follows the last visible row: just beneath the header while that is
                    // showing (or pinned), growing upward to full height as the header scrolls away.
                    .layout { measurable, constraints ->
                        // The header's bottom edge, measured exactly as the pinned copy measures it (including
                        // the list's 4dp top gap) so the strip doesn't change size at the moment of pinning.
                        val liveHeaderBottomPx = if (listState.firstVisibleItemIndex > 0) {
                            0
                        } else {
                            (pinned.headerTopGapPx + headerHeightPx - listState.firstVisibleItemScrollOffset)
                                .roundToInt().coerceAtLeast(0)
                        }
                        val visibleHeaderPx = (
                            if (pinned.pinnedOffsetPx != null) pinned.pinnedVisiblePx else liveHeaderBottomPx
                            ).coerceIn(0, constraints.maxHeight)
                        val rowsHeight = constraints.maxHeight - visibleHeaderPx
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = rowsHeight, maxHeight = rowsHeight)
                        )
                        layout(placeable.width, constraints.maxHeight) {
                            placeable.placeRelative(0, visibleHeaderPx)
                        }
                    }
            )
        }

        if (showPreciseScrollbar) {
            PreciseScrollbar(
                itemCount = sortedTracks.size,
                listState = listState,
                onJump = onPreciseJump,
                // The header is list item 0, so listState.firstVisibleItemIndex runs one
                // ahead of a track-relative position -- this tells the scrollbar's own
                // progress/thumb math to subtract that back out.
                indexOffset = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // Stops above the mini player, like the list it belongs to.
                    .padding(bottom = bottomContentPadding)
                    .padding(end = PRECISE_SCROLLBAR_EDGE_INSET)
                    // Same live-tracking mechanics as AlphabetScrollbar's identical
                    // modifier above.
                    .layout { measurable, constraints ->
                        val visibleHeaderPx = (headerHeightPx * (1f - heroCollapseFraction))
                            .roundToInt().coerceIn(0, constraints.maxHeight)
                        val rowsHeight = constraints.maxHeight - visibleHeaderPx
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = rowsHeight, maxHeight = rowsHeight)
                        )
                        layout(placeable.width, constraints.maxHeight) {
                            placeable.placeRelative(0, visibleHeaderPx)
                        }
                    }
            )
        }
    }
}
