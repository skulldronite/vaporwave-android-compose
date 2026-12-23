package com.vui.vaporwave.ui.app

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.model.artistKey
import com.vui.vaporwave.model.formatDuration
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.screens.artist.ArtistDetailScreen
import com.vui.vaporwave.ui.screens.artist.groupArtistTracksByAlbum
import com.vui.vaporwave.ui.showAddedToQueueToast
import com.vui.vaporwave.ui.songCountLabel
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun ArtistDetailPage(
    detail: LibraryDetail.Artist,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    val context = LocalContext.current
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    val allTracks by library.allTracks.collectAsStateWithLifecycle()
    val artists by library.artists.collectAsStateWithLifecycle()

    val artistTracks =
        remember(allTracks, detail.name) {
            val key = artistKey(detail.name)
            allTracks.filter { artistKey(it.artist) == key }
        }
    val artworkUri =
        remember(artists, detail.name) {
            val key = artistKey(detail.name)
            artists.find { artistKey(it.name) == key }?.artworkUri
        }
    val subtitle =
        remember(artistTracks) {
            "${songCountLabel(artistTracks.size)} • ${formatDuration(artistTracks.sumOf { it.durationMs })}"
        }
    val albumGroups = remember(artistTracks) { groupArtistTracksByAlbum(artistTracks) }
    ArtistDetailScreen(
        title = detail.name,
        subtitle = subtitle,
        heroArtworkUri = artworkUri,
        albumGroups = remember(albumGroups) { (albumGroups).toImmutableList() },
        currentTrack = currentTrack,
        onBack = { navigation.overlays.closeLibraryDetail() },
        onTrackClick = { track, shownOrder -> playbackQueue.playTrack(track, shownOrder) },
        onOpenAlbum = { album -> navigation.overlays.openLibraryDetail(LibraryDetail.Album(album.name, album.key)) },
        onShufflePlay = { pool -> transport.playRandomAndShuffle(pool) },
        onAddToQueue = { track ->
            playbackQueue.addToQueue(track)
            context.showAddedToQueueToast()
        },
        onAddToPlaylist = { track -> userData.openPlaylistPicker(track) },
        onOpenTrackDetails = { track -> navigation.overlays.openTrackDetails(track) },
        bottomContentPadding = bottomContentPadding,
        modifier = Modifier.windowInsetsPadding(detailPageInsets()),
    )
}
