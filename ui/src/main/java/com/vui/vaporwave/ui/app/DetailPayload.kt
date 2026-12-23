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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal fun albumPayload(
    detail: LibraryDetail.Album,
    allTracks: List<AudioTrack>,
    albums: List<AlbumSummary>,
    metadata: MetadataEditing,
): DetailPayload {
    val albumTracks = allTracks.filter { it.albumKey == detail.key }
    val artworkUri = albums.find { it.key == detail.key }?.artworkUri
    return DetailPayload(
        title = detail.name,
        subtitle = "${songCountLabel(albumTracks.size)} • ${formatDuration(albumTracks.sumOf { it.durationMs })}",
        tracks = albumTracks.toImmutableList(),
        showToolbar = true,
        heroArtwork = HeroArtwork(artworkUri, Icons.Default.Album),
        // Every row would otherwise repeat the artwork already shown in the hero image above the list.
        showTrackArtwork = false,
        // NAME first so it's the default (DetailTrackList starts on availableSortOptions.first()).
        availableSortOptions =
            persistentListOf(
                LibrarySortOption.NAME,
                LibrarySortOption.SHORTEST,
                LibrarySortOption.LONGEST,
            ),
        groupByDisc = true,
        splitInLandscape = true,
        onEditMetadata = {
            metadata.openMetadataEditor(
                MetadataEditTarget.Album(
                    name = detail.name,
                    artist = albumTracks.firstOrNull()?.let { it.albumArtist.ifBlank { it.artist } } ?: "",
                    artworkUri = artworkUri,
                    tracks = albumTracks.toImmutableList(),
                ),
            )
        },
    )
}

internal fun playlistPayload(
    detail: LibraryDetail.PlaylistDetail,
    allTracks: List<AudioTrack>,
    playlists: List<Playlist>,
    userData: UserData,
): DetailPayload {
    val playlist = playlists.find { it.id == detail.playlistId }
    // One pass over the library instead of one scan per playlist entry.
    val tracksById = allTracks.associateBy { it.id }
    val playlistTracks = playlist?.trackIds.orEmpty().mapNotNull { id -> tracksById[id] }
    val artworkUri =
        playlist?.artworkTrackId?.let { id -> tracksById[id]?.artworkUri }
            ?: playlistTracks.firstOrNull()?.artworkUri
    return DetailPayload(
        title = playlist?.name ?: "Playlist",
        subtitle = "${songCountLabel(playlistTracks.size)} • ${formatDuration(playlistTracks.sumOf { it.durationMs })}",
        tracks = playlistTracks.toImmutableList(),
        showToolbar = true,
        heroArtwork = HeroArtwork(artworkUri, Icons.AutoMirrored.Filled.QueueMusic),
        showTrackDuration = true,
        splitInLandscape = true,
        onEditPlaylistArtwork = { userData.openArtworkPicker(detail.playlistId) },
        onRemoveTrack = { track -> userData.playlistActions.removeTrackFromPlaylist(detail.playlistId, track.id) },
    )
}

internal fun genrePayload(
    detail: LibraryDetail.Genre,
    allTracks: List<AudioTrack>,
    genres: List<GenreSummary>,
): DetailPayload {
    val genreTracks = allTracks.filter { it.isInGenre(detail.name) }
    val artworkUri = genres.find { it.name.equals(detail.name, ignoreCase = true) }?.artworkUri
    return DetailPayload(
        title = detail.name,
        subtitle = "${songCountLabel(genreTracks.size)} • ${formatDuration(genreTracks.sumOf { it.durationMs })}",
        tracks = genreTracks.toImmutableList(),
        showToolbar = true,
        heroArtwork = HeroArtwork(artworkUri, Icons.Default.Category),
        splitInLandscape = true,
        // An A-Z scrollbar once the genre's tracks start with more than 10 letters.
        alphabetScrollbarOverLetters = 10,
    )
}

internal data class DetailPayload(
    val title: String,
    val subtitle: String,
    val tracks: ImmutableList<AudioTrack>,
    val showToolbar: Boolean,
    val heroArtwork: HeroArtwork? = null,
    val showTrackArtwork: Boolean = true,
    val availableSortOptions: ImmutableList<LibrarySortOption> = DETAIL_SORT_OPTIONS,
    val groupByDisc: Boolean = false,
    val splitInLandscape: Boolean = false,
    val alphabetScrollbarOverLetters: Int? = null,
    val onEditMetadata: (() -> Unit)? = null,
    val onEditPlaylistArtwork: (() -> Unit)? = null,
    val onRemoveTrack: ((AudioTrack) -> Unit)? = null,
    val topTracks: ImmutableList<AudioTrack>? = null,
    val showTrackDuration: Boolean = false,
)
