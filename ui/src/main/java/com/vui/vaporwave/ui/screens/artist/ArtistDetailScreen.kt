package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.screens.library.rememberTrackRowActions
import com.vui.vaporwave.ui.screens.library.stableTrackNumbers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch

/**
 * Artist detail's own screen -- structurally unlike album detail (which this used to share via
 * DetailTrackList), so it's a dedicated composable rather than another mode bolted onto that one.
 *
 * Tracks mode groups every track under its album (alphabetically), showing each album's art/name/
 * year once above its tracks. Albums mode instead shows a 3-wide grid of this artist's albums,
 * each one opening the existing album detail screen (LibraryDetail.Album) rather than a separate
 * copy of it, so backing out of an album returns here via the same detail stack already used
 * elsewhere in the app.
 */
@Composable
fun ArtistDetailScreen(
    title: String,
    subtitle: String,
    heroArtworkUri: Uri?,
    albumGroups: ImmutableList<ArtistAlbumGroup>,
    currentTrack: AudioTrack?,
    onBack: () -> Unit,
    /** The tapped track and the Tracks list as shown, which is the order it plays in. */
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onOpenAlbum: (ArtistAlbumGroup) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenTrackDetails: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
    onAddToQueue: (AudioTrack) -> Unit = {},
    // The overlay this screen renders in (see LibraryDetailOverlay) draws its own MiniPlayer as a sibling
    // rather than through Scaffold's innerPadding, so this is the mini player's real measured
    // height rather than a guess -- letting the list scroll fully clear of it regardless of the
    // device's navigation bar style/inset, which a fixed dp constant can't account for.
    bottomContentPadding: Dp = 120.dp,
) {
    // rememberSaveable, not remember: opening an album from the Albums grid pushes it on top of
    // this screen in the library-detail stack, which disposes this composable outright rather
    // than just hiding it -- plain remember state would reset back to Tracks/Name by the time you
    // navigated back. LibraryDetailOverlay wraps each stack level in a SaveableStateProvider keyed by that
    // level's identity, which is what actually lets this survive that dispose/recreate cycle.
    var viewMode by rememberSaveable { mutableStateOf(ArtistViewMode.TRACKS) }
    var albumSort by rememberSaveable { mutableStateOf(ArtistAlbumSortOption.NAME) }

    // Tracks and Albums share one list, so they share one LazyListState. A scroll position deep
    // into a long Tracks section is meaningless against Albums' much shorter content, so the list
    // is reset to the top the moment the mode changes instead of being clamped back reactively
    // (which showed up as a blank frame).
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Whether viewMode was last changed by the user. Deliberately plain remember (always false on a
    // fresh composition), not rememberSaveable: only the pill/swipe handler below sets it, so a
    // restored mode (coming back to Albums after closing an album opened from here) never plays the
    // pill and content-switch animations as if the user had just switched tabs.
    var viewModeChangedByUser by remember { mutableStateOf(false) }

    fun setViewMode(mode: ArtistViewMode) {
        if (mode != viewMode) {
            // Instant jump (not an animated scroll) so the position is already valid for the
            // incoming content when it swaps in.
            coroutineScope.launch { listState.scrollToItem(0) }
        }
        viewMode = mode
        viewModeChangedByUser = true
    }

    val allTracks = remember(albumGroups) { albumGroups.flatMap { it.tracks } }
    // Computed per album group, not on the flattened list -- see [stableTrackNumbers]'s doc on
    // why numbering has to stay scoped to one album's own discs at a time.
    val trackNumbers =
        remember(albumGroups) {
            buildMap { albumGroups.forEach { group -> putAll(stableTrackNumbers(group.tracks)) } }
        }
    val tracksModeGroups = remember(albumGroups) { sortAlbumGroups(albumGroups, ArtistAlbumSortOption.NAME) }
    val albumsModeGroups = remember(albumGroups, albumSort) { sortAlbumGroups(albumGroups, albumSort) }
    // What a tap queues is the Tracks list as shown: album by album, each in disc and track order.
    val shownOrder = remember(tracksModeGroups) { tracksModeGroups.flatMap { it.tracks } }
    val playTrack: (
        AudioTrack,
    ) -> Unit = remember(onTrackClick, shownOrder) { { track -> onTrackClick(track, shownOrder) } }

    // A swipe anywhere on this screen -- header included -- triggers the same tab switch the pill
    // does. It's a threshold gesture (drag far enough, then the content switches), not a
    // finger-tracking pager.
    val isLandscape = rememberIsLandscape()

    // The Tracks/Albums rows, shared by the portrait list and the landscape split's right-hand list.
    val actions = rememberTrackRowActions(onAddToQueue, onAddToPlaylist, onOpenTrackDetails)
    val albumRows = remember(albumsModeGroups) { albumsModeGroups.chunked(ALBUMS_PER_ROW) }
    val modeContent: LazyListScope.() -> Unit = {
        artistModeItems(
            viewMode = viewMode,
            animateSwitch = viewModeChangedByUser,
            tracksModeGroups = tracksModeGroups,
            albumRows = albumRows,
            trackNumbers = trackNumbers,
            currentTrack = currentTrack,
            onTrackClick = playTrack,
            onOpenAlbum = onOpenAlbum,
            actions = actions,
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // On the whole screen body, not just the rows. Vertical scrolling is unaffected:
                    // detectHorizontalDragGestures only claims a touch once it crosses a *horizontal*
                    // touch-slop threshold, leaving vertical drags to the list.
                    .rememberArtistModeSwipe { setViewMode(it) },
        ) {
            ArtistDetailBody(
                title,
                subtitle,
                heroArtworkUri,
                viewMode,
                albumSort,
                viewModeChangedByUser,
                listState,
                bottomContentPadding,
                isLandscape,
                onBack,
                { setViewMode(it) },
                { albumSort = it },
                { onShufflePlay(allTracks) },
                modeContent,
            )
        }
    }
}
