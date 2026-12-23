package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

/** The scrollable header and decorative pinned header have separate composition identities. */
@Composable
internal fun DetailScrollContent(
    sortedTracks: ImmutableList<AudioTrack>,
    sortOption: LibrarySortOption,
    showGenreAlphabet: Boolean,
    listState: LazyListState,
    pinned: PinnedHeaderState,
    listEndReserve: Dp,
    bottomContentPadding: Dp,
    headerHeight: () -> Int,
    onHeaderHeight: (Int) -> Unit,
    heroCollapseFraction: () -> Float,
    highlightedTrackId: Long?,
    showAlphabetScrollbar: Boolean,
    showPreciseScrollbar: Boolean,
    onAlphabetJump: (Int) -> Unit,
    onPreciseJump: (Int) -> Unit,
    scrollableHeader: @Composable ColumnScope.() -> Unit,
    pinnedHeader: @Composable ColumnScope.() -> Unit,
    trackRows: LazyListScope.(Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().nestedScroll(pinned.nestedScrollConnection)) {
        LazyColumn(
            state = listState,
            // Real (layout-shrinking) padding rather than contentPadding, which only adds blank
            // scroll space and leaves the list's clip bounds alone: the mini player is a rounded
            // pill with transparent margins, and rows must never be placed behind them.
            modifier =
                Modifier
                    .fillMaxSize()
                    .topInset { pinned.pinnedVisiblePx }
                    .padding(bottom = bottomContentPadding),
            contentPadding =
                PaddingValues(
                    bottom = 16.dp,
                    top = DETAIL_LIST_TOP_PADDING,
                    end = listEndReserve,
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = listEndReserve)
                            .onSizeChanged { onHeaderHeight(it.height) }
                            .graphicsLayer { alpha = 1f - heroCollapseFraction() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    scrollableHeader()
                }
            }

            trackRows(highlightedTrackId)
        }

        PinnedDetailHeader(pinned, headerHeight, listEndReserve, pinnedHeader)

        if (showAlphabetScrollbar) {
            DetailAlphabetScrollbar(
                sortedTracks,
                sortOption,
                showGenreAlphabet,
                onAlphabetJump,
                pinned,
                listState,
                headerHeight,
                bottomContentPadding,
            )
        }

        if (showPreciseScrollbar) {
            DetailPreciseScrollbar(
                sortedTracks.size,
                listState,
                onPreciseJump,
                headerHeight,
                heroCollapseFraction,
                bottomContentPadding,
            )
        }
    }
}

@Composable
private fun BoxScope.PinnedDetailHeader(
    pinned: PinnedHeaderState,
    headerHeight: () -> Int,
    listEndReserve: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    pinned.pinnedOffsetPx?.let { offsetPx ->
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .heightFromState { pinned.pinnedVisiblePx }
                    .clipToBounds(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        // The real header is in the list too: this copy is for the eye only, so a
                        // screen reader doesn't hear every button twice.
                        .clearAndSetSemantics {}
                        .padding(horizontal = listEndReserve)
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .offset {
                            IntOffset(0, (pinned.headerTopGapPx - offsetPx - pinned.pinnedCollapsePx).roundToInt())
                        }.graphicsLayer {
                            alpha =
                                (
                                    1f - (offsetPx + pinned.pinnedCollapsePx) /
                                        headerHeight()
                                            .coerceAtLeast(
                                                1,
                                            ).toFloat()
                                ).coerceIn(0f, 1f)
                        },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun BoxScope.DetailAlphabetScrollbar(
    sortedTracks: ImmutableList<AudioTrack>,
    sortOption: LibrarySortOption,
    showGenreAlphabet: Boolean,
    onAlphabetJump: (Int) -> Unit,
    pinned: PinnedHeaderState,
    listState: LazyListState,
    headerHeight: () -> Int,
    bottomContentPadding: Dp,
) {
    AlphabetScrollbar(
        labels =
            remember(sortedTracks, sortOption, showGenreAlphabet) {
                (
                    trackLabelsFor(
                        sortedTracks,
                        if (showGenreAlphabet) sortOption else LibrarySortOption.NAME,
                    )
                ).toImmutableList()
            },
        onJump = onAlphabetJump,
        onActiveChange = pinned::onAlphabetActiveChange,
        modifier =
            Modifier
                .align(Alignment.TopEnd)
                // Stops above the mini player, like the list it belongs to.
                .padding(bottom = bottomContentPadding)
                // Its top edge follows the last visible row: just beneath the header while that is
                // showing (or pinned), growing upward to full height as the header scrolls away.
                .layout { measurable, constraints ->
                    // The header's bottom edge, measured exactly as the pinned copy measures it (including
                    // the list's 4dp top gap) so the strip doesn't change size at the moment of pinning.
                    val liveHeaderBottomPx =
                        if (listState.firstVisibleItemIndex > 0) {
                            0
                        } else {
                            (pinned.headerTopGapPx + headerHeight() - listState.firstVisibleItemScrollOffset)
                                .roundToInt()
                                .coerceAtLeast(0)
                        }
                    val visibleHeaderPx =
                        (
                            if (pinned.pinnedOffsetPx != null) pinned.pinnedVisiblePx else liveHeaderBottomPx
                        ).coerceIn(0, constraints.maxHeight)
                    val rowsHeight = constraints.maxHeight - visibleHeaderPx
                    val placeable =
                        measurable.measure(
                            constraints.copy(minHeight = rowsHeight, maxHeight = rowsHeight),
                        )
                    layout(placeable.width, constraints.maxHeight) {
                        placeable.placeRelative(0, visibleHeaderPx)
                    }
                },
    )
}

@Composable
private fun BoxScope.DetailPreciseScrollbar(
    itemCount: Int,
    listState: LazyListState,
    onPreciseJump: (Int) -> Unit,
    headerHeight: () -> Int,
    heroCollapseFraction: () -> Float,
    bottomContentPadding: Dp,
) {
    PreciseScrollbar(
        itemCount = itemCount,
        listState = listState,
        onJump = onPreciseJump,
        // The header is list item 0, so listState.firstVisibleItemIndex runs one
        // ahead of a track-relative position -- this tells the scrollbar's own
        // progress/thumb math to subtract that back out.
        indexOffset = 1,
        modifier =
            Modifier
                .align(Alignment.TopEnd)
                // Stops above the mini player, like the list it belongs to.
                .padding(bottom = bottomContentPadding)
                .padding(end = PRECISE_SCROLLBAR_EDGE_INSET)
                // Same live-tracking mechanics as AlphabetScrollbar's identical
                // modifier above.
                .layout { measurable, constraints ->
                    val visibleHeaderPx =
                        (headerHeight() * (1f - heroCollapseFraction()))
                            .roundToInt()
                            .coerceIn(0, constraints.maxHeight)
                    val rowsHeight = constraints.maxHeight - visibleHeaderPx
                    val placeable =
                        measurable.measure(
                            constraints.copy(minHeight = rowsHeight, maxHeight = rowsHeight),
                        )
                    layout(placeable.width, constraints.maxHeight) {
                        placeable.placeRelative(0, visibleHeaderPx)
                    }
                },
    )
}
