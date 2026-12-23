package com.vui.vaporwave.ui.app

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.GenreSummary
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.SpotlightCategory
import com.vui.vaporwave.model.formatDuration
import com.vui.vaporwave.model.isInGenre
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.screens.library.DETAIL_SORT_OPTIONS
import com.vui.vaporwave.ui.screens.library.DetailTrackList
import com.vui.vaporwave.ui.screens.library.HeroArtwork
import com.vui.vaporwave.ui.screens.library.LibrarySortOption
import com.vui.vaporwave.ui.showAddedToQueueToast
import com.vui.vaporwave.ui.songCountLabel
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// Each page below builds its payload inside remember{}: filtering the library is real work, and
// the page recomposes whenever the playing track changes (for the highlight). Each collects only
// the data its payload is made from.

@Composable
internal fun AlbumDetailPage(
    detail: LibraryDetail.Album,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    metadata: MetadataEditing,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    val allTracks by library.allTracks.collectAsStateWithLifecycle()
    val albums by library.albums.collectAsStateWithLifecycle()
    val payload =
        remember(detail, allTracks, albums) {
            albumPayload(
                detail,
                allTracks,
                albums,
                metadata,
            )
        }
    TrackListDetail(
        payload,
        playback,
        navigation,
        userData,
        playbackQueue,
        transport,
        bottomContentPadding,
    )
}

@Composable
internal fun PlaylistDetailPage(
    detail: LibraryDetail.PlaylistDetail,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    val allTracks by library.allTracks.collectAsStateWithLifecycle()
    val playlists by userData.playlists.collectAsStateWithLifecycle()
    val payload =
        remember(detail, allTracks, playlists) {
            playlistPayload(
                detail,
                allTracks,
                playlists,
                userData,
            )
        }
    TrackListDetail(
        payload,
        playback,
        navigation,
        userData,
        playbackQueue,
        transport,
        bottomContentPadding,
    )
}

@Composable
internal fun SpotlightDetailPage(
    detail: LibraryDetail.Spotlight,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    val tracksFlow =
        when (detail.category) {
            SpotlightCategory.RECENTLY_ADDED -> library.recentlyAddedTracks
            SpotlightCategory.MOST_PLAYED -> library.mostPlayedTracks
            SpotlightCategory.RECENTLY_PLAYED -> library.recentlyPlayedTracks
        }
    val tracks by tracksFlow.collectAsStateWithLifecycle()
    val payload =
        remember(detail, tracks) {
            DetailPayload(
                title = detail.category.label,
                subtitle = songCountLabel(tracks.size),
                tracks = tracks,
                showToolbar = false,
                topTracks = if (detail.category == SpotlightCategory.MOST_PLAYED) tracks.take(2) else null,
            )
        }
    TrackListDetail(
        payload,
        playback,
        navigation,
        userData,
        playbackQueue,
        transport,
        bottomContentPadding,
    )
}

@Composable
internal fun GenreDetailPage(
    detail: LibraryDetail.Genre,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    val allTracks by library.allTracks.collectAsStateWithLifecycle()
    val genres by library.genres.collectAsStateWithLifecycle()
    val payload = remember(detail, allTracks, genres) { genrePayload(detail, allTracks, genres) }
    TrackListDetail(
        payload,
        playback,
        navigation,
        userData,
        playbackQueue,
        transport,
        bottomContentPadding,
    )
}

@Composable
private fun TrackListDetail(
    payload: DetailPayload,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    val context = LocalContext.current
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    DetailTrackList(
        title = payload.title,
        subtitle = payload.subtitle,
        tracks = remember(payload.tracks) { (payload.tracks).toImmutableList() },
        currentTrack = currentTrack,
        onBack = { navigation.overlays.closeLibraryDetail() },
        onTrackClick = { track, shownOrder -> playbackQueue.playTrack(track, shownOrder) },
        onShufflePlay = { pool -> transport.playRandomAndShuffle(pool) },
        showToolbar = payload.showToolbar,
        heroArtwork = payload.heroArtwork,
        showTrackArtwork = payload.showTrackArtwork,
        availableSortOptions =
            remember(payload.availableSortOptions) {
                (payload.availableSortOptions).toImmutableList()
            },
        groupByDisc = payload.groupByDisc,
        splitInLandscape = payload.splitInLandscape,
        alphabetScrollbarOverLetters = payload.alphabetScrollbarOverLetters,
        onAddToQueue = { track ->
            playbackQueue.addToQueue(track)
            context.showAddedToQueueToast()
        },
        onAddToPlaylist = { track -> userData.openPlaylistPicker(track) },
        onOpenTrackDetails = { track -> navigation.overlays.openTrackDetails(track) },
        onEditMetadata = payload.onEditMetadata,
        onEditPlaylistArtwork = payload.onEditPlaylistArtwork,
        onRemoveTrack = payload.onRemoveTrack,
        topTracks = remember(payload.topTracks) { (payload.topTracks)?.toImmutableList() },
        showTrackDuration = payload.showTrackDuration,
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.windowInsetsPadding(detailPageInsets()),
    )
}
