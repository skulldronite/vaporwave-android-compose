package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.vui.vaporwave.model.AudioTrack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun DetailTrackLayout(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork?,
    topTracks: ImmutableList<AudioTrack>?,
    currentTrack: AudioTrack?,
    hasTracks: Boolean,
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
    trackRows: LazyListScope.(Long?) -> Unit,
    useLandscapeSplit: Boolean,
    trackLabels: ImmutableList<String>?,
    showTrackArtwork: Boolean,
    actions: TrackRowActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (useLandscapeSplit && heroArtwork != null) {
            LandscapeTrackDetail(
                title,
                subtitle,
                heroArtwork,
                onBack,
                onEditMetadata,
                onEditPlaylistArtwork,
                showToolbar,
                sortOption,
                onSortOptionSelect,
                availableSortOptions,
                { onShufflePlay(sortedTracks) },
                bottomContentPadding,
                listState,
                sortedTracks,
                showGenreAlphabet,
                trackLabels,
                trackRows,
            )
        } else {
            PortraitTrackDetail(
                title,
                subtitle,
                heroArtwork,
                topTracks,
                currentTrack,
                hasTracks,
                sortedTracks,
                sortOption,
                availableSortOptions,
                showToolbar,
                groupByDisc,
                showGenreAlphabet,
                listState,
                bottomContentPadding,
                onBack,
                onTrackClick,
                onShufflePlay,
                onSortOptionSelect,
                onEditMetadata,
                onEditPlaylistArtwork,
                trackRows,
                showTrackArtwork,
                actions,
            )
        }
    }
}

/** The collapsing header over a list, an empty page that still has its artwork, or a plain list. */
@Composable
private fun ColumnScope.PortraitTrackDetail(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork?,
    topTracks: ImmutableList<AudioTrack>?,
    currentTrack: AudioTrack?,
    hasTracks: Boolean,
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
    trackRows: LazyListScope.(Long?) -> Unit,
    showTrackArtwork: Boolean,
    actions: TrackRowActions,
) {
    if ((heroArtwork != null || topTracks != null) && hasTracks) {
        DetailCollapsingList(
            title = title,
            subtitle = subtitle,
            heroArtwork = heroArtwork,
            topTracks = topTracks,
            currentTrack = currentTrack,
            sortedTracks = sortedTracks,
            sortOption = sortOption,
            availableSortOptions = availableSortOptions,
            showToolbar = showToolbar,
            groupByDisc = groupByDisc,
            showGenreAlphabet = showGenreAlphabet,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            onBack = onBack,
            onTrackClick = onTrackClick,
            onShufflePlay = onShufflePlay,
            onSortOptionSelect = onSortOptionSelect,
            onEditMetadata = onEditMetadata,
            onEditPlaylistArtwork = onEditPlaylistArtwork,
            trackRows = trackRows,
        )
    } else if (heroArtwork != null) {
        DetailEmptyWithHero(title, subtitle, heroArtwork, onBack)
    } else {
        DetailPlainList(
            title = title,
            subtitle = subtitle,
            sortedTracks = sortedTracks,
            currentTrack = currentTrack,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            showTrackArtwork = showTrackArtwork,
            onBack = onBack,
            onTrackClick = onTrackClick,
            actions = actions,
        )
    }
}

@Composable
private fun LandscapeTrackDetail(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork,
    onBack: () -> Unit,
    onEditMetadata: (() -> Unit)?,
    onEditPlaylistArtwork: (() -> Unit)?,
    showToolbar: Boolean,
    sortOption: LibrarySortOption,
    onSortOptionSelect: (LibrarySortOption) -> Unit,
    availableSortOptions: ImmutableList<LibrarySortOption>,
    onShuffleClick: () -> Unit,
    bottomContentPadding: Dp,
    listState: LazyListState,
    sortedTracks: ImmutableList<AudioTrack>,
    showGenreAlphabet: Boolean,
    trackLabels: ImmutableList<String>?,
    trackRows: LazyListScope.(Long?) -> Unit,
) {
    // No header item in this layout (it's a separate pane), so list index == track index.
    val (splitHighlightedId, splitAlphabetJump) =
        rememberTrackHighlight(
            remember(sortedTracks) {
                (sortedTracks).toImmutableList()
            },
            listState,
            indexOffset = 0,
        )
    AlbumLandscapeSplit(
        title = title,
        subtitle = subtitle,
        heroArtwork = heroArtwork,
        onBack = onBack,
        onEditMetadata = onEditMetadata,
        onEditPlaylistArtwork = onEditPlaylistArtwork,
        showToolbar = showToolbar,
        sortOption = sortOption,
        onSortOptionSelect = onSortOptionSelect,
        availableSortOptions = availableSortOptions,
        onShuffleClick = onShuffleClick,
        bottomContentPadding = bottomContentPadding,
        listState = listState,
        alphabetLabels =
            remember(if (showGenreAlphabet) trackLabels else null) {
                (if (showGenreAlphabet) trackLabels else null)?.toImmutableList()
            },
        onAlphabetJump = splitAlphabetJump,
        trackRows = { trackRows(splitHighlightedId) },
    )
}
