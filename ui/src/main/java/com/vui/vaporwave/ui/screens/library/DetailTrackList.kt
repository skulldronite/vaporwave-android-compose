package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.SortedMap

@Composable
fun DetailTrackList(
    title: String,
    subtitle: String,
    tracks: ImmutableList<AudioTrack>,
    currentTrack: AudioTrack?,
    onBack: () -> Unit,
    /** The clicked track and the list in the order it is shown, which is the order it plays in. */
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    modifier: Modifier = Modifier,
    showToolbar: Boolean = true,
    heroArtwork: HeroArtwork? = null,
    // Most Played only: renders a "Your top two" pair of equal, framed artwork squares for the
    // 2 most played tracks in the header instead of a single hero square. Mutually exclusive with
    // [heroArtwork].
    topTracks: ImmutableList<AudioTrack>? = null,
    showTrackArtwork: Boolean = true,
    // Artist/playlist/spotlight keep the original three; album detail overrides this to just
    // Shortest/Longest (see LibraryDetailPage), which also gates the scrollbars below (neither
    // applies once sorting is duration-based rather than alphabetical or by track number).
    availableSortOptions: ImmutableList<LibrarySortOption> = (DETAIL_SORT_OPTIONS).toImmutableList(),
    // Album detail only: renders tracks grouped under "Disc N" headers (by file metadata's disc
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
    // Non-null only for playlist detail: adds "Remove from Playlist" to each row menu.
    onRemoveTrack: ((AudioTrack) -> Unit)? = null,
    // The overlay this screen renders in (see LibraryDetailOverlay) draws its own MiniPlayer as a sibling
    // rather than through Scaffold's innerPadding, so this is the mini player's real measured
    // height rather than a guess -- letting the list scroll fully clear of it regardless of the
    // device's navigation bar style/inset, which a fixed dp constant can't account for.
    bottomContentPadding: Dp = 120.dp,
) {
    var sortOption by rememberSaveable(availableSortOptions) { mutableStateOf(availableSortOptions.first()) }
    val sortedTracks = rememberSortedTracks(tracks, sortOption, enabled = showToolbar)
    // Computed from the raw (unsorted) tracks, not sortedTracks -- see [stableTrackNumbers]'s doc.
    val trackNumbers = remember(tracks) { stableTrackNumbers(tracks) }

    val listState = rememberLazyListState()
    val actions = rememberTrackRowActions(onAddToQueue, onAddToPlaylist, onOpenTrackDetails)
    val isLandscape = rememberIsLandscape()
    val useLandscapeSplit = isLandscape && splitInLandscape && heroArtwork != null && tracks.isNotEmpty()
    val trackLabels =
        remember(sortedTracks, sortOption, alphabetScrollbarOverLetters) {
            alphabetScrollbarOverLetters?.let { trackLabelsFor(sortedTracks, sortOption).toImmutableList() }
        }
    val showGenreAlphabet = rememberShowsGenreAlphabet(trackLabels, sortOption, alphabetScrollbarOverLetters)
    val discs = rememberDiscLayout(sortedTracks, groupByDisc)
    val playTrack = rememberPlayInOrder(onTrackClick, discs.playbackOrder)
    val trackRows: LazyListScope.(highlightedTrackId: Long?) -> Unit = { highlightedTrackId ->
        detailTrackRows(
            sortedTracks = sortedTracks,
            discGroups = discs.groups,
            showDiscHeaders = discs.showHeaders,
            trackNumbers = trackNumbers,
            currentTrack = currentTrack,
            sortOption = sortOption,
            highlightedTrackId = highlightedTrackId,
            showTrackArtwork = showTrackArtwork,
            showTrackDuration = showTrackDuration,
            onTrackClick = playTrack,
            actions = actions,
            onRemoveTrack = onRemoveTrack,
        )
    }

    DetailTrackLayout(
        title,
        subtitle,
        heroArtwork,
        topTracks,
        currentTrack,
        tracks.isNotEmpty(),
        sortedTracks,
        sortOption,
        availableSortOptions,
        showToolbar,
        groupByDisc,
        showGenreAlphabet,
        listState,
        bottomContentPadding,
        onBack,
        playTrack,
        onShufflePlay,
        { sortOption = it },
        onEditMetadata,
        onEditPlaylistArtwork,
        trackRows,
        useLandscapeSplit,
        trackLabels,
        showTrackArtwork,
        actions,
        modifier,
    )
}

@Composable
private fun rememberShowsGenreAlphabet(
    trackLabels: ImmutableList<String>?,
    sortOption: LibrarySortOption,
    overLetters: Int?,
): Boolean {
    val startLetterCount = remember(trackLabels) { trackLabels?.let(::distinctStartLetters) ?: 0 }
    val sortedByName = sortOption == LibrarySortOption.NAME || sortOption == LibrarySortOption.ARTIST
    return overLetters != null && sortedByName && startLetterCount > overLetters
}

/** How an album splits into discs; [groups] is null when the list isn't grouped at all. */
private class DiscLayout(
    val groups: SortedMap<Int, List<AudioTrack>>?,
    sortedTracks: List<AudioTrack>,
) {
    // A plain single-disc album showing a lone "Disc 1" header above its only track list would just read as broken,
    // so it's only shown once there's actually more than one disc to distinguish.
    val showHeaders = (groups?.size ?: 0) > 1

    // What a tap queues is the list as shown (disc by disc for an album), not the unsorted input.
    val playbackOrder: List<AudioTrack> = groups?.values?.flatten() ?: sortedTracks
}

// Computed in a plain composable scope: a LazyColumn's content lambda is not composable and cannot remember it.
@Composable
private fun rememberDiscLayout(
    sortedTracks: List<AudioTrack>,
    groupByDisc: Boolean,
): DiscLayout =
    remember(sortedTracks, groupByDisc) {
        DiscLayout(if (groupByDisc) sortedTracks.groupBy { it.disc }.toSortedMap() else null, sortedTracks)
    }

@Composable
private fun rememberPlayInOrder(
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    order: List<AudioTrack>,
): (AudioTrack) -> Unit =
    remember(onTrackClick, order) {
        { track -> onTrackClick(track, order) }
    }
