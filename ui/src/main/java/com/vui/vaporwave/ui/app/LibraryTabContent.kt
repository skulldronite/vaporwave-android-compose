package com.vui.vaporwave.ui.app

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.model.LibraryTab
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.screens.library.AlbumsList
import com.vui.vaporwave.ui.screens.library.ArtistsList
import com.vui.vaporwave.ui.screens.library.GenresList
import com.vui.vaporwave.ui.screens.library.PlaylistsList
import com.vui.vaporwave.ui.screens.library.TracksList
import com.vui.vaporwave.ui.screens.library.shareTrack
import com.vui.vaporwave.ui.showAddedToQueueToast
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val SCANNING_MESSAGE = "Scanning your library..."

/**
 * One Library tab. Each tab collects only the state it shows, so a play-count update or a finished
 * scan recomposes the tabs it affects instead of the whole Library.
 */
@Composable
internal fun LibraryTabContent(
    tab: LibraryTab,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    tracksListState: LazyListState,
    onPickAudioFile: () -> Unit,
) {
    when (tab) {
        LibraryTab.ALBUMS -> {
            AlbumsTab(
                navigation,
                library,
                transport,
            )
        }

        LibraryTab.GENRES -> {
            GenresTab(
                navigation,
                library,
                transport,
            )
        }

        LibraryTab.FAVOURITES -> {
            FavouritesTab(
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
            )
        }

        LibraryTab.TRACKS -> {
            TracksTab(
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                tracksListState,
                onPickAudioFile,
            )
        }

        LibraryTab.PLAYLISTS -> {
            PlaylistsTab(
                navigation,
                userData,
                library,
            )
        }

        LibraryTab.ARTISTS -> {
            ArtistsTab(
                navigation,
                library,
                transport,
            )
        }
    }
}

@Composable
private fun AlbumsTab(
    navigation: NavigationState,
    library: LibraryState,
    transport: TransportControls,
) {
    val albums by library.albums.collectAsStateWithLifecycle()
    val isScanning by library.isScanning.collectAsStateWithLifecycle()
    AlbumsList(
        albums = remember(albums) { (albums).toImmutableList() },
        onAlbumClick = { album -> navigation.overlays.openLibraryDetail(LibraryDetail.Album(album.name, album.key)) },
        onShuffleClick = { transport.playRandomAndShuffle(library.allTracks.value) },
        emptyMessage = if (isScanning) SCANNING_MESSAGE else "No albums found",
    )
}

@Composable
private fun GenresTab(
    navigation: NavigationState,
    library: LibraryState,
    transport: TransportControls,
) {
    val genres by library.genres.collectAsStateWithLifecycle()
    val isScanning by library.isScanning.collectAsStateWithLifecycle()
    GenresList(
        genres = remember(genres) { (genres).toImmutableList() },
        onGenreClick = { name -> navigation.overlays.openLibraryDetail(LibraryDetail.Genre(name)) },
        onShuffleClick = { transport.playRandomAndShuffle(library.allTracks.value) },
        emptyMessage = if (isScanning) SCANNING_MESSAGE else "No genres found",
    )
}

@Composable
private fun ArtistsTab(
    navigation: NavigationState,
    library: LibraryState,
    transport: TransportControls,
) {
    val artists by library.artists.collectAsStateWithLifecycle()
    val isScanning by library.isScanning.collectAsStateWithLifecycle()
    ArtistsList(
        artists = remember(artists) { (artists).toImmutableList() },
        onArtistClick = { name -> navigation.overlays.openLibraryDetail(LibraryDetail.Artist(name)) },
        onShuffleClick = { transport.playRandomAndShuffle(library.allTracks.value) },
        emptyMessage = if (isScanning) SCANNING_MESSAGE else "No artists found",
    )
}

@Composable
private fun FavouritesTab(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
) {
    val context = LocalContext.current
    val favouriteTracks by library.favouriteTracks.collectAsStateWithLifecycle()
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    TracksList(
        tracks = remember(favouriteTracks) { (favouriteTracks).toImmutableList() },
        currentTrack = currentTrack,
        searchQuery = "",
        onTrackClick = { track, shownOrder -> playbackQueue.playTrack(track, shownOrder) },
        onShufflePlay = { pool -> transport.playRandomAndShuffle(pool) },
        onAddToQueue = { track ->
            playbackQueue.addToQueue(track)
            context.showAddedToQueueToast()
        },
        onAddToPlaylist = { track -> userData.openPlaylistPicker(track) },
        onShare = { track -> shareTrack(context, track) },
        onOpenTrackDetails = { track -> navigation.overlays.openTrackDetails(track) },
        emptyIcon = Icons.Default.Favorite,
        emptyMessage = "No favourites yet.\nTap the heart on Now Playing to add one.",
        showDuration = true,
    )
}

@Composable
private fun TracksTab(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    listState: LazyListState,
    onPickAudioFile: () -> Unit,
) {
    val context = LocalContext.current
    val tracks by library.filteredTracks.collectAsStateWithLifecycle()
    val searchQuery by navigation.searchQuery.collectAsStateWithLifecycle()
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    val audioGranted = rememberAudioPermissionGranted()
    TracksList(
        tracks = remember(tracks) { (tracks).toImmutableList() },
        currentTrack = currentTrack,
        searchQuery = searchQuery,
        emptyMessage = if (audioGranted) null else "Vaporwave needs permission to read your audio files.",
        onOpenSettingsClick = if (audioGranted) null else ({ context.openAppSettings() }),
        onTrackClick = { track, shownOrder -> playbackQueue.playTrack(track, shownOrder) },
        onShufflePlay = { pool -> transport.playRandomAndShuffle(pool) },
        onOpenFileClick = onPickAudioFile,
        onAddToQueue = { track ->
            playbackQueue.addToQueue(track)
            context.showAddedToQueueToast()
        },
        onAddToPlaylist = { track -> userData.openPlaylistPicker(track) },
        onShare = { track -> shareTrack(context, track) },
        onOpenTrackDetails = { track -> navigation.overlays.openTrackDetails(track) },
        listState = listState,
    )
}

@Composable
private fun PlaylistsTab(
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
) {
    val playlists by userData.playlists.collectAsStateWithLifecycle()
    val allTracks by library.allTracks.collectAsStateWithLifecycle()
    val latestAdded by library.latestAddedTrack.collectAsStateWithLifecycle()
    val topPlayed by library.topPlayedTrack.collectAsStateWithLifecycle()
    val lastPlayed by library.lastPlayedTrack.collectAsStateWithLifecycle()
    PlaylistsList(
        playlists = remember(playlists) { (playlists).toImmutableList() },
        allTracks = remember(allTracks) { (allTracks).toImmutableList() },
        onPlaylistClick = { navigation.overlays.openLibraryDetail(LibraryDetail.PlaylistDetail(it.id)) },
        recentlyAddedTrack = latestAdded,
        mostPlayedTrack = topPlayed,
        recentlyPlayedTrack = lastPlayed,
        onCategoryClick = { category -> navigation.overlays.openLibraryDetail(LibraryDetail.Spotlight(category)) },
        onRenamePlaylist = { playlist, name -> userData.playlistActions.renamePlaylist(playlist.id, name) },
        onDeletePlaylist = { playlist -> userData.playlistActions.deletePlaylist(playlist.id) },
    )
}
