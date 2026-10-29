package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.screens.library.stableTrackNumbers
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
    albumGroups: List<ArtistAlbumGroup>,
    currentTrack: AudioTrack?,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit = {},
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenTrackDetails: (AudioTrack) -> Unit,
    // The overlay this screen renders in (see LibraryDetailOverlay) draws its own MiniPlayer as a sibling
    // rather than through Scaffold's innerPadding, so this is the mini player's real measured
    // height rather than a guess -- letting the list scroll fully clear of it regardless of the
    // device's navigation bar style/inset, which a fixed dp constant can't account for.
    bottomContentPadding: Dp = 120.dp,
    modifier: Modifier = Modifier
) {
    // rememberSaveable, not remember: opening an album from the Albums grid pushes it on top of
    // this screen in the library-detail stack, which disposes this composable outright rather
    // than just hiding it -- plain remember state would reset back to Tracks/Name by the time you
    // navigated back. LibraryDetailOverlay wraps each stack level in a SaveableStateProvider keyed by that
    // level's identity, which is what actually lets this survive that dispose/recreate cycle.
    var viewMode by rememberSaveable { mutableStateOf(ArtistViewMode.TRACKS) }
    var albumSort by rememberSaveable { mutableStateOf(ArtistAlbumSortOption.NAME) }

    // Tracks and Albums are two branches sharing a single LazyColumn item (see the AnimatedContent
    // below) rather than separate lists, so they also share one LazyListState. AnimatedContent has
    // no SizeTransform here, so that item's measured height snaps straight to the incoming
    // content's height the instant viewMode changes -- if the list was scrolled deep into a long
    // Tracks section, that offset is now invalid against Albums' much shorter content, and Compose
    // has to clamp it back into bounds on the next layout pass. That reactive clamp is what showed
    // up as a blank frame before Albums content "snapped" into view. Resetting scroll to the top
    // ourselves the moment the mode changes means the offset is never invalid in the first place.
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Tracks *why* viewMode is whatever it currently is, not *when* it became that -- deliberately
    // plain remember (always starts false on a fresh composition), not rememberSaveable: only the
    // pill/swipe's own handler below ever sets this true, so a restored viewMode (e.g. coming back
    // to Albums after closing an album opened from this screen) never flips it, and the pill/
    // content-switch animations both stay off until an actual tap or swipe happens. An earlier
    // attempt guessed restoration finished "one frame after mount" and gated on that instead --
    // wrong guess, since the animation still played, so this tracks the real cause directly rather
    // than trying to time it.
    var viewModeChangedByUser by remember { mutableStateOf(false) }
    fun setViewMode(mode: ArtistViewMode) {
        if (mode != viewMode) {
            // Instant jump (not an animated scroll) so the position is already valid for the
            // incoming content by the time AnimatedContent swaps it in, rather than animating from
            // a soon-to-be-invalid offset.
            coroutineScope.launch { listState.scrollToItem(0) }
        }
        viewMode = mode
        viewModeChangedByUser = true
    }

    val allTracks = remember(albumGroups) { albumGroups.flatMap { it.tracks } }
    // Computed per album group, not on the flattened list -- see [stableTrackNumbers]'s doc on
    // why numbering has to stay scoped to one album's own discs at a time.
    val trackNumbers = remember(albumGroups) {
        buildMap { albumGroups.forEach { group -> putAll(stableTrackNumbers(group.tracks)) } }
    }
    val tracksModeGroups = remember(albumGroups) { sortAlbumGroups(albumGroups, ArtistAlbumSortOption.NAME) }
    val albumsModeGroups = remember(albumGroups, albumSort) { sortAlbumGroups(albumGroups, albumSort) }

    // A swipe anywhere on this screen -- header included, not just over the track/album rows --
    // triggers the same tab switch the pill does. It's a threshold gesture (drag far enough, then
    // it snaps to the fixed crossfade below), not a finger-tracking pager: a real pager needs to
    // own its own horizontal drag axis independently of this list's vertical one, which is more
    // than what's being asked for here. Hoisted to this outer scope (rather than declared inside
    // the LazyColumn's own item{} block) so the gesture can be attached to the Box that wraps the
    // whole screen body below, not just the list content beneath the header.
    var dragAccumulatorPx by remember { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    val isLandscape = rememberIsLandscape()

    // The Tracks/Albums content, shared by the portrait list (as one lazy item) and the landscape
    // split's right-hand list.
    val modeContent: @Composable () -> Unit = {
        ArtistModeContent(
            viewMode = viewMode,
            viewModeChangedByUser = viewModeChangedByUser,
            tracksModeGroups = tracksModeGroups,
            albumsModeGroups = albumsModeGroups,
            trackNumbers = trackNumbers,
            currentTrack = currentTrack,
            onTrackClick = onTrackClick,
            onOpenAlbum = onOpenAlbum,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onOpenTrackDetails = onOpenTrackDetails
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // Attached here rather than on the AnimatedContent below (as it used to be) so the
                // whole screen -- hero artwork, title, toolbar, and the list -- is a valid swipe
                // zone, not just the track/album rows themselves. Vertical scrolling is unaffected:
                // detectHorizontalDragGestures only claims a touch once it crosses a *horizontal*
                // touch-slop threshold, so a vertical drag is left unconsumed for the LazyColumn's
                // own scroll handling underneath to pick up, exactly as it already did when this
                // was scoped to a single item.
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulatorPx = 0f },
                        onDragEnd = {
                            if (dragAccumulatorPx <= -swipeThresholdPx) {
                                setViewMode(ArtistViewMode.ALBUMS)
                            } else if (dragAccumulatorPx >= swipeThresholdPx) {
                                setViewMode(ArtistViewMode.TRACKS)
                            }
                            dragAccumulatorPx = 0f
                        },
                        onDragCancel = { dragAccumulatorPx = 0f }
                    ) { change, dragAmount ->
                        dragAccumulatorPx += dragAmount
                        change.consume()
                    }
                }
        ) {
            if (isLandscape) {
                ArtistLandscapeLayout(
                    title = title,
                    subtitle = subtitle,
                    heroArtworkUri = heroArtworkUri,
                    viewMode = viewMode,
                    albumSort = albumSort,
                    animatePill = viewModeChangedByUser,
                    listState = listState,
                    bottomContentPadding = bottomContentPadding,
                    onBack = onBack,
                    onViewModeChange = { setViewMode(it) },
                    onAlbumSortChange = { albumSort = it },
                    onShuffleClick = { onShufflePlay(allTracks) },
                    modeContent = modeContent
                )
            } else {
                ArtistPortraitList(
                    title = title,
                    subtitle = subtitle,
                    heroArtworkUri = heroArtworkUri,
                    viewMode = viewMode,
                    albumSort = albumSort,
                    animatePill = viewModeChangedByUser,
                    listState = listState,
                    bottomContentPadding = bottomContentPadding,
                    onBack = onBack,
                    onViewModeChange = { setViewMode(it) },
                    onAlbumSortChange = { albumSort = it },
                    onShuffleClick = { onShufflePlay(allTracks) },
                    modeContent = modeContent
                )
            }
        }
    }
}
