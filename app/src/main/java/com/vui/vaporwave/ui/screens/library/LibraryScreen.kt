package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.ArtistSummary
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.GenreSummary
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.ui.LibraryTab
import com.vui.vaporwave.ui.SpotlightCategory
import com.vui.vaporwave.ui.components.ReachabilityPullBox
import com.vui.vaporwave.ui.rememberIsLandscape

@Composable
fun LibraryScreen(
    tracks: List<AudioTrack>,
    allTracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    searchQuery: String,
    favouriteTracks: List<AudioTrack>,
    albums: List<AlbumSummary>,
    genres: List<GenreSummary>,
    artists: List<ArtistSummary>,
    playlists: List<Playlist>,
    recentlyAddedTracks: List<AudioTrack>,
    mostPlayedTracks: List<AudioTrack>,
    recentlyPlayedTracks: List<AudioTrack>,
    currentTab: LibraryTab,
    onTabChanged: (LibraryTab) -> Unit,
    onSwipeDetected: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onOpenFileClick: () -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenSpotlight: (SpotlightCategory) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit = {},
    onAddToPlaylist: (AudioTrack) -> Unit = {},
    onOpenTrackDetails: (AudioTrack) -> Unit = {},
    modifier: Modifier = Modifier,
    // Hoisted (controlled), not owned here -- see ReachabilityPullBox's doc for why. Read by
    // every tab's own ReachabilityPullBox below, so a pull triggered on one tab (or before
    // switching away to another top-level destination entirely) is still reflected once you
    // return, instead of each tab/destination silently starting over from zero.
    reachabilityPullProgress: Float = 0f,
    onPullProgressChanged: (Float) -> Unit = {},
    isReachabilityLocked: Boolean = false,
    // One-shot signal (bump to request, any distinct value) rather than a plain "target tab"
    // value: see the effect below for why a request needs to be its own channel, separate from
    // currentTab, instead of just comparing currentTab against the pager's position.
    scrollToTracksSignal: Int = 0,
    // Hoisted up to MainActivity rather than rememberLazyListState() inside TracksList -- see the
    // comment where it's declared there for why this needs to survive this whole screen being
    // disposed and recomposed (e.g. navigating to FX Studio and back).
    tracksListState: LazyListState = rememberLazyListState()
) {
    val isLandscape = rememberIsLandscape()
    val tabs = remember { LibraryTab.entries.toList() }
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(currentTab)) { tabs.size }

    var hasComposedOnce by remember { mutableStateOf(false) }
    // currentPage, not settledPage: this also drives the top bar's title/dots (via onTabChanged
    // -> the ViewModel -> MainActivity), and settledPage only updates once a scroll/fling fully
    // stops -- noticeably late for that, especially a multi-page animated scroll (see
    // scrollToTracksSignal below), where the title should track the pager sliding through each
    // tab in between, not jump only once it lands.
    LaunchedEffect(pagerState.currentPage) {
        onTabChanged(tabs[pagerState.currentPage])
        // Only treat this as a real page change (not the initial composition) so the
        // swipe hint doesn't get dismissed before the user actually swipes.
        if (hasComposedOnce) {
            onSwipeDetected()
        }
        hasComposedOnce = true
    }

    // MainActivity's back handler jumping to Tracks from a different tab. Deliberately its own
    // signal rather than reacting to currentTab (as an earlier version of this did): the effect
    // above reports every intermediate page a multi-page animateScrollToPage passes through, and
    // since that round-trips back down as this same currentTab prop, keying off currentTab meant
    // this effect kept restarting mid-scroll on its own intermediate reports -- worse the longer
    // the jump (e.g. Albums or Artists back to Tracks crosses more intermediate pages), which cut
    // the animation short partway instead of ever reaching Tracks. A signal that only changes
    // once per real back-press can't be re-triggered by anything the resulting scroll itself
    // reports, so nothing can cut it off partway.
    LaunchedEffect(scrollToTracksSignal) {
        if (scrollToTracksSignal == 0) return@LaunchedEffect
        val targetPage = tabs.indexOf(LibraryTab.TRACKS)
        if (targetPage >= 0 && targetPage != pagerState.currentPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // beyondViewportPageCount = tabs.size - 1 (all tabs): keeps every tab composed permanently, never
        // disposed. A window of 1 was tried first, but it only delays disposal by one hop rather
        // than preventing it -- the window slides with you, so a normal explore-three-tabs-then-
        // return pattern (e.g. Tracks -> Playlists -> Artists -> Tracks) still evicts and
        // cold-rebuilds whichever tab falls furthest behind, which is exactly what was still
        // producing hitches. With only 5 tabs total, the honest way to guarantee every tab stays
        // warm is to keep all of them alive all the time. Trade-off: every tab starts composing
        // and loading its images at cold launch instead of as each is visited, and all 5 tabs'
        // worth of artwork stays resident in memory for the whole session -- offset somewhat by
        // the disk-cached ImageLoader (see VaporwaveApplication), which turns most of that
        // launch-time work into cache hits after the first cold start.
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = tabs.size - 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            // Attached per-page (not around the pager) so it only ever sees scroll deltas
            // bubbling from that page's own list -- fully isolated from the pager's own
            // horizontal swipe/settle gesture handling, which lives above this in the tree.
            ReachabilityPullBox(
                pullProgress = reachabilityPullProgress,
                onPullProgressChanged = onPullProgressChanged,
                isPagerScrollInProgress = { pagerState.isScrollInProgress },
                isLocked = isReachabilityLocked,
                isEnabled = !isLandscape,
                modifier = Modifier.fillMaxSize()
            ) {
                when (tabs[page]) {
                    LibraryTab.ALBUMS -> {
                        AlbumsList(
                            albums = albums,
                            onAlbumClick = onOpenAlbum,
                            onShuffleClick = { onShufflePlay(allTracks) }
                        )
                    }

                    LibraryTab.GENRES -> {
                        GenresList(
                            genres = genres,
                            onGenreClick = onOpenGenre,
                            onShuffleClick = { onShufflePlay(allTracks) }
                        )
                    }

                    LibraryTab.FAVOURITES -> {
                        val context = LocalContext.current
                        SimpleTrackList(
                            tracks = favouriteTracks,
                            currentTrack = currentTrack,
                            emptyIcon = Icons.Default.Favorite,
                            emptyMessage = "No favourites yet.\nTap the heart on Now Playing to add one.",
                            onTrackClick = { track -> onTrackClick(track, favouriteTracks) },
                            onShufflePlay = onShufflePlay,
                            onAddToQueue = onAddToQueue,
                            onAddToPlaylist = onAddToPlaylist,
                            onShare = { track -> shareTrack(context, track) },
                            onOpenTrackDetails = onOpenTrackDetails
                        )
                    }

                    LibraryTab.TRACKS -> {
                        val context = LocalContext.current
                        TracksList(
                            tracks = tracks,
                            currentTrack = currentTrack,
                            searchQuery = searchQuery,
                            onTrackClick = { track -> onTrackClick(track, tracks) },
                            onOpenFileClick = onOpenFileClick,
                            onShufflePlay = onShufflePlay,
                            onAddToQueue = onAddToQueue,
                            onAddToPlaylist = onAddToPlaylist,
                            onShare = { track -> shareTrack(context, track) },
                            onOpenTrackDetails = onOpenTrackDetails,
                            listState = tracksListState
                        )
                    }

                    LibraryTab.PLAYLISTS -> {
                        PlaylistsList(
                            playlists = playlists,
                            allTracks = allTracks,
                            onPlaylistClick = { onOpenPlaylist(it.id) },
                            recentlyAddedTrack = recentlyAddedTracks.firstOrNull(),
                            mostPlayedTrack = mostPlayedTracks.firstOrNull(),
                            recentlyPlayedTrack = recentlyPlayedTracks.firstOrNull(),
                            onCategoryClick = onOpenSpotlight
                        )
                    }

                    LibraryTab.ARTISTS -> {
                        ArtistsList(
                            artists = artists,
                            onArtistClick = onOpenArtist,
                            onShuffleClick = { onShufflePlay(allTracks) }
                        )
                    }
                }
            }
        }
    }
}
