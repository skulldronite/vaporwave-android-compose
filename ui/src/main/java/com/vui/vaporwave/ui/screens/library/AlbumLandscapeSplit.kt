package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val ALBUM_ARTWORK_PANE_WEIGHT = 0.42f
private const val ALBUM_TRACKS_PANE_WEIGHT = 0.58f

/**
 * Landscape album detail: artwork, album name and song count on the left, the sort/shuffle bar over
 * the track list on the right -- the same half-and-half split the other landscape screens use.
 */
@Composable
internal fun AlbumLandscapeSplit(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork,
    onBack: () -> Unit,
    onEditMetadata: (() -> Unit)?,
    /** Playlist detail: the small draw button on the artwork's corner, to choose which track's art it uses. */
    onEditPlaylistArtwork: (() -> Unit)?,
    showToolbar: Boolean,
    sortOption: LibrarySortOption,
    onSortOptionSelect: (LibrarySortOption) -> Unit,
    availableSortOptions: ImmutableList<LibrarySortOption>,
    onShuffleClick: () -> Unit,
    bottomContentPadding: Dp,
    listState: LazyListState,
    /** Non-null shows the A-Z scrollbar over the track list, built from these (one per track, in list order). */
    alphabetLabels: ImmutableList<String>?,
    onAlphabetJump: (Int) -> Unit,
    trackRows: LazyListScope.() -> Unit,
) {
    // Both halves stop above the mini player the overlay draws as a sibling (see LibraryDetailOverlay).
    Row(modifier = Modifier.fillMaxSize().padding(bottom = bottomContentPadding)) {
        AlbumLandscapeHero(
            title,
            subtitle,
            heroArtwork,
            onBack,
            onEditMetadata,
            onEditPlaylistArtwork,
            modifier = Modifier.weight(ALBUM_ARTWORK_PANE_WEIGHT),
        )

        Column(
            modifier =
                Modifier
                    .weight(ALBUM_TRACKS_PANE_WEIGHT)
                    .fillMaxHeight(),
        ) {
            if (showToolbar) {
                LibraryToolbar(
                    sortOption = sortOption,
                    onSortOptionSelect = onSortOptionSelect,
                    onShuffleClick = onShuffleClick,
                    availableSortOptions = availableSortOptions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            bottom = 16.dp,
                            top = 4.dp,
                            end = if (alphabetLabels != null) alphabetScrollbarReserve() else 8.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = trackRows,
                )
                if (alphabetLabels != null) {
                    AlphabetScrollbar(
                        labels = remember(alphabetLabels) { (alphabetLabels).toImmutableList() },
                        onJump = onAlphabetJump,
                        modifier =
                            Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight(),
                    )
                }
            }
        }
    }
}
