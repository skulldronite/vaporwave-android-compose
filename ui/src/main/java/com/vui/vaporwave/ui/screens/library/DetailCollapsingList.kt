package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

/**
 * Portrait detail layout with a hero / top-two header. The header (hero art + toolbar) is a
 * real item -- index 0 -- in the LazyColumn rather than a separate overlay with its own
 * hand-tracked scroll position, so the list's own state is the single source of truth for how far
 * it has scrolled. That keeps it correct for scrollbar jumps and for short or clamped lists, which
 * a second, approximate tracker could not.
 */
@Composable
internal fun ColumnScope.DetailCollapsingList(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork?,
    topTracks: ImmutableList<AudioTrack>?,
    currentTrack: AudioTrack?,
    sortedTracks: ImmutableList<AudioTrack>,
    sortOption: LibrarySortOption,
    availableSortOptions: ImmutableList<LibrarySortOption>,
    showToolbar: Boolean,
    groupByDisc: Boolean,
    showGenreAlphabet: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onSortOptionSelect: (LibrarySortOption) -> Unit,
    onEditMetadata: (() -> Unit)?,
    onEditPlaylistArtwork: (() -> Unit)?,
    trackRows: LazyListScope.(highlightedTrackId: Long?) -> Unit,
) {
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val heroCollapseFraction by rememberHeroCollapseFraction(listState) { headerHeightPx }

    // The Name / Track Number scrollbars only apply to a flat list sorted that way: not to album
    // detail's disc groups, whatever its sort options happen to be. Which of the two shows is
    // decided by the active sort mode alone.
    val tracksNumberable = !groupByDisc && availableSortOptions.contains(LibrarySortOption.TRACK_NUMBER)
    val showAlphabetScrollbar = (tracksNumberable && sortOption == LibrarySortOption.NAME) || showGenreAlphabet
    val showPreciseScrollbar = tracksNumberable && sortOption == LibrarySortOption.TRACK_NUMBER
    val canScroll by rememberListCanScroll(listState)
    // The header occupies item 0, so track index N in sortedTracks is list item N + 1 --
    // rememberTrackHighlight's indexOffset handles that translation for scrollToItem.
    val (highlightedTrackId, onAlphabetJump) =
        rememberTrackHighlight(
            sortedTracks,
            listState,
            indexOffset = 1,
        )
    // The precise (Track Number) scrollbar scrolls when it can, same +1 offset as above.
    // When the list can't actually scroll there's nothing useful to scroll to anyway
    // (everything's already on screen), so it just reuses the same highlight-and-scroll
    // handler -- scrollToItem on an unscrollable list is a harmless no-op, leaving the
    // highlight as the only visible effect.
    val onPreciseJump = rememberDetailPreciseJump(listState, canScroll, onAlphabetJump)

    // Room the list keeps free at its end for the scrollbar. The header is centred over the
    // *whole* width, so it gets the same amount again at its start -- otherwise it sat
    // off-centre (centred in the narrower list area), only snapping into place when the
    // pinned copy, which spans the full width, took over.
    val listEndReserve = scrollbarReserve(showAlphabetScrollbar, showPreciseScrollbar)
    // The header's contents, shared by the real header item (which scrolls with the list) and
    // the pinned copy shown while the A-Z strip is being used.
    val pinned = rememberPinnedHeaderState(listState) { headerHeightPx }

    // Only the top-two tiles show which song is playing; the other headers must not recompose on every track change.
    val headerTrackId = if (topTracks != null) currentTrack?.id else null
    val headerInner: @Composable ColumnScope.() -> Unit = {
        DetailHeaderContent(
            title = title,
            subtitle = subtitle,
            heroArtwork = heroArtwork,
            topTracks = topTracks,
            currentTrackId = headerTrackId,
            showToolbar = showToolbar,
            sortOption = sortOption,
            availableSortOptions = availableSortOptions,
            onBack = onBack,
            onTrackClick = onTrackClick,
            onSortOptionSelect = onSortOptionSelect,
            onShuffleClick = { onShufflePlay(sortedTracks) },
            onEditMetadata = onEditMetadata,
            onEditPlaylistArtwork = onEditPlaylistArtwork,
        )
    }

    DetailScrollContent(
        sortedTracks,
        sortOption,
        showGenreAlphabet,
        listState,
        pinned,
        listEndReserve,
        bottomContentPadding,
        { headerHeightPx },
        { headerHeightPx = it },
        { heroCollapseFraction },
        highlightedTrackId,
        showAlphabetScrollbar,
        showPreciseScrollbar,
        onAlphabetJump,
        onPreciseJump,
        scrollableHeader = { headerInner() },
        pinnedHeader = { headerInner() },
        trackRows = trackRows,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun rememberDetailPreciseJump(
    listState: LazyListState,
    canScroll: Boolean,
    onAlphabetJump: (Int) -> Unit,
): (Int) -> Unit {
    val coroutineScope = rememberCoroutineScope()
    val onPreciseJump: (Int) -> Unit =
        if (canScroll) {
            { index -> coroutineScope.launch { listState.scrollToItem(index + 1) } }
        } else {
            onAlphabetJump
        }
    return onPreciseJump
}

@Composable
@ReadOnlyComposable
private fun scrollbarReserve(
    showAlphabet: Boolean,
    showPrecise: Boolean,
): Dp =
    when {
        showAlphabet -> alphabetScrollbarReserve()
        showPrecise -> PRECISE_SCROLLBAR_WIDTH + PRECISE_SCROLLBAR_EDGE_INSET
        else -> 0.dp
    }
