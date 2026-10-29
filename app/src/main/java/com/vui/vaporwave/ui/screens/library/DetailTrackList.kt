package com.vui.vaporwave.ui.screens.library

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.coroutines.flow.first

/** A centered hero square shown above the title on an album or artist detail page. */
data class HeroArtwork(val uri: Uri?, val placeholderIcon: ImageVector)

@Composable
fun DetailTrackList(
    title: String,
    subtitle: String,
    tracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    modifier: Modifier = Modifier,
    showToolbar: Boolean = true,
    heroArtwork: HeroArtwork? = null,
    // Most Played only: renders a "Your favourites" pair of equal, framed artwork squares for the
    // 2 most played tracks in the header instead of a single hero square. Mutually exclusive with
    // [heroArtwork].
    favouriteTracks: List<AudioTrack>? = null,
    showTrackArtwork: Boolean = true,
    // Artist/playlist/spotlight keep the original three; album detail overrides this to just
    // Shortest/Longest (see LibraryDetailPage), which also gates the scrollbars below (neither
    // applies once sorting is duration-based rather than alphabetical or by track number).
    availableSortOptions: List<LibrarySortOption> = DETAIL_SORT_OPTIONS,
    // Album detail only: renders tracks grouped under "Disk N" headers (by file metadata's disc
    // number) using a track-number/title/duration row instead of the standard artwork-forward
    // TrackItem, sorted within each disc rather than across the whole album at once.
    groupByDisc: Boolean = false,
    // True only for playlist detail -- Recently Added/Most Played/Recently Played show the
    // overflow menu but not the duration column.
    showTrackDuration: Boolean = false,
    // Album and genre detail: landscape splits into artwork + name on the left and the tracks on the
    // right. Playlist/spotlight detail keep their single-column layout.
    splitInLandscape: Boolean = false,
    // Genre detail: shows the A-Z scrollbar once the tracks start with more than this many different
    // letters (and are sorted by name or artist). Null means never.
    alphabetScrollbarOverLetters: Int? = null,
    // Only meaningful for groupByDisc rows, which carry their own overflow menu (album/artist
    // detail's other rows use the shared TrackItem and don't get this menu at all yet).
    onAddToQueue: (AudioTrack) -> Unit = {},
    onAddToPlaylist: (AudioTrack) -> Unit = {},
    onOpenTrackDetails: (AudioTrack) -> Unit = {},
    // Non-null only for album detail: pinned pencil icon (top right, alongside the back button)
    // opening the metadata editor for the whole album.
    onEditMetadata: (() -> Unit)? = null,
    // Non-null only for playlist detail: small draw icon on the hero artwork's own bottom-right
    // corner, opening a picker to choose which track's art stands in for the playlist's own.
    onEditPlaylistArtwork: (() -> Unit)? = null,
    // The overlay this screen renders in (see LibraryDetailOverlay) draws its own MiniPlayer as a sibling
    // rather than through Scaffold's innerPadding, so this is the mini player's real measured
    // height rather than a guess -- letting the list scroll fully clear of it regardless of the
    // device's navigation bar style/inset, which a fixed dp constant can't account for.
    bottomContentPadding: Dp = 120.dp
) {
    var sortOption by remember { mutableStateOf(availableSortOptions.first()) }
    val sortedTracks = remember(tracks, sortOption, showToolbar) {
        if (showToolbar) sortTracks(tracks, sortOption) else tracks
    }
    // Computed from the raw (unsorted) tracks, not sortedTracks -- see [stableTrackNumbers]'s doc.
    val trackNumbers = remember(tracks) { stableTrackNumbers(tracks) }

    val listState = rememberLazyListState()
    val isAtTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }
    val context = LocalContext.current
    val isLandscape = rememberIsLandscape()
    val useLandscapeSplit = isLandscape && splitInLandscape && heroArtwork != null && tracks.isNotEmpty()
    val startLetterCount = remember(sortedTracks, sortOption) {
        if (alphabetScrollbarOverLetters == null) 0 else distinctStartLetters(trackLabelsFor(sortedTracks, sortOption))
    }
    val showGenreAlphabet = alphabetScrollbarOverLetters != null &&
        (sortOption == LibrarySortOption.NAME || sortOption == LibrarySortOption.ARTIST) &&
        startLetterCount > alphabetScrollbarOverLetters

    // Computed here (a plain composable scope), not inside a LazyColumn's content lambda -- that's
    // a LazyListScope builder, not itself @Composable, so it can only host remember{} indirectly
    // via the item {} / items {} blocks it registers, not directly in its own body.
    val discGroups = remember(sortedTracks, groupByDisc) {
        if (groupByDisc) sortedTracks.groupBy { it.discNumber }.toSortedMap() else null
    }
    // A plain single-disc album showing a lone "Disk 0" header above its only track list
    // would just read as broken, so it's only shown once there's actually more than one
    // disc to distinguish.
    val showDiscHeaders = (discGroups?.size ?: 0) > 1

    val trackRows: LazyListScope.(highlightedTrackId: Long?) -> Unit = { highlightedTrackId ->
        detailTrackRows(
            context = context,
            sortedTracks = sortedTracks,
            discGroups = discGroups,
            showDiscHeaders = showDiscHeaders,
            trackNumbers = trackNumbers,
            currentTrack = currentTrack,
            sortOption = sortOption,
            highlightedTrackId = highlightedTrackId,
            showTrackArtwork = showTrackArtwork,
            showTrackDuration = showTrackDuration,
            onTrackClick = onTrackClick,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onOpenTrackDetails = onOpenTrackDetails
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (useLandscapeSplit) {
            // No header item in this layout (it's a separate pane), so list index == track index.
            val (splitHighlightedId, splitAlphabetJump) = rememberTrackHighlight(sortedTracks, listState, indexOffset = 0)
            AlbumLandscapeSplit(
                title = title,
                subtitle = subtitle,
                heroArtwork = heroArtwork,
                onBack = onBack,
                onEditMetadata = onEditMetadata,
                onEditPlaylistArtwork = onEditPlaylistArtwork,
                showToolbar = showToolbar,
                sortOption = sortOption,
                onSortOptionSelected = { sortOption = it },
                availableSortOptions = availableSortOptions,
                onShuffleClick = { onShufflePlay(sortedTracks) },
                bottomContentPadding = bottomContentPadding,
                listState = listState,
                alphabetLabels = if (showGenreAlphabet) trackLabelsFor(sortedTracks, sortOption) else null,
                onAlphabetJump = splitAlphabetJump,
                trackRows = { trackRows(splitHighlightedId) }
            )
        } else if ((heroArtwork != null || favouriteTracks != null) && tracks.isNotEmpty()) {
            DetailCollapsingList(
                title = title,
                subtitle = subtitle,
                heroArtwork = heroArtwork,
                favouriteTracks = favouriteTracks,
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
                onSortOptionSelected = { sortOption = it },
                onEditMetadata = onEditMetadata,
                onEditPlaylistArtwork = onEditPlaylistArtwork,
                trackRows = trackRows
            )
        } else if (heroArtwork != null) {
            DetailEmptyWithHero(title, subtitle, heroArtwork, onBack)
        } else {
            DetailPlainList(
                title = title,
                subtitle = subtitle,
                tracks = tracks,
                sortedTracks = sortedTracks,
                currentTrack = currentTrack,
                showToolbar = showToolbar,
                isAtTop = isAtTop,
                sortOption = sortOption,
                availableSortOptions = availableSortOptions,
                listState = listState,
                bottomContentPadding = bottomContentPadding,
                showTrackArtwork = showTrackArtwork,
                context = context,
                onBack = onBack,
                onTrackClick = onTrackClick,
                onShufflePlay = onShufflePlay,
                onSortOptionSelected = { sortOption = it },
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onOpenTrackDetails = onOpenTrackDetails
            )
        }
    }
}
