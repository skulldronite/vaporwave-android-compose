package com.vui.vaporwave.ui.app

import android.widget.Toast
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.isInGenre
import com.vui.vaporwave.ui.LibraryDetail
import com.vui.vaporwave.ui.MetadataEditTarget
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.SpotlightCategory
import com.vui.vaporwave.ui.formatTotalDuration
import com.vui.vaporwave.ui.screens.artist.ArtistDetailScreen
import com.vui.vaporwave.ui.screens.artist.groupArtistTracksByAlbum
import com.vui.vaporwave.ui.screens.library.DETAIL_SORT_OPTIONS
import com.vui.vaporwave.ui.screens.library.DetailTrackList
import com.vui.vaporwave.ui.screens.library.HeroArtwork
import com.vui.vaporwave.ui.screens.library.LibrarySortOption

/**
 * The contents of one level of the library-detail overlay: an artist page, or a track list for an
 * album, playlist, spotlight category or genre.
 */
@Composable
fun LibraryDetailPage(
    detail: LibraryDetail,
    viewModel: MusicViewModel,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val allTracks by viewModel.library.allTracks.collectAsStateWithLifecycle()
    val artists by viewModel.library.artists.collectAsStateWithLifecycle()
    val albums by viewModel.library.albums.collectAsStateWithLifecycle()
    val genres by viewModel.library.genres.collectAsStateWithLifecycle()
    val playlists by viewModel.userData.playlists.collectAsStateWithLifecycle()
    val recentlyAddedTracks by viewModel.library.recentlyAddedTracks.collectAsStateWithLifecycle()
    val mostPlayedTracks by viewModel.library.mostPlayedTracks.collectAsStateWithLifecycle()
    val recentlyPlayedTracks by viewModel.library.recentlyPlayedTracks.collectAsStateWithLifecycle()

    if (detail is LibraryDetail.Artist) {
        val artistTracks = remember(allTracks, detail.name) { allTracks.filter { it.artist == detail.name } }
        val artworkUri = artists.find { it.name == detail.name }?.artworkUri
        val totalMs = artistTracks.sumOf { it.durationMs }
        val albumGroups = remember(artistTracks) { groupArtistTracksByAlbum(artistTracks) }
        ArtistDetailScreen(
            title = detail.name,
            subtitle = "${artistTracks.size} songs • ${formatTotalDuration(totalMs)}",
            heroArtworkUri = artworkUri,
            albumGroups = albumGroups,
            currentTrack = currentTrack,
            onBack = { viewModel.navigation.closeLibraryDetail() },
            onTrackClick = { track -> viewModel.playbackQueue.playTrack(track, artistTracks) },
            onOpenAlbum = { albumName -> viewModel.navigation.openLibraryDetail(LibraryDetail.Album(albumName)) },
            onShufflePlay = { pool -> viewModel.transport.playRandomAndShuffle(pool) },
            onAddToQueue = { track ->
                viewModel.playbackQueue.addToQueue(track)
                Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
            },
            onAddToPlaylist = { track -> viewModel.userData.openPlaylistPicker(track) },
            onOpenTrackDetails = { track -> viewModel.navigation.openTrackDetails(track) },
            bottomContentPadding = bottomContentPadding,
            // Landscape punch-hole/notch sits on a side edge -- keep the page clear of it.
            modifier = Modifier
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        )
    } else {
        // Building the payload filters the whole library, so it is remembered: this page
        // recomposes on every track change (the playing-track highlight), and re-filtering
        // thousands of tracks each time would land on the main thread for no reason.
        val payload = remember(
            detail, viewModel, allTracks, albums, genres, playlists,
            recentlyAddedTracks, mostPlayedTracks, recentlyPlayedTracks
        ) {
            when (detail) {
                is LibraryDetail.Album -> {
                    val albumTracks = allTracks.filter { it.album == detail.name }
                    val artworkUri = albums.find { it.name == detail.name }?.artworkUri
                    val totalMs = albumTracks.sumOf { it.durationMs }
                    LibraryDetailPayload(
                        title = detail.name,
                        subtitle = "${albumTracks.size} songs • ${formatTotalDuration(totalMs)}",
                        tracks = albumTracks,
                        showToolbar = true,
                        heroArtwork = HeroArtwork(artworkUri, Icons.Default.Album),
                        // Every row would otherwise repeat the same artwork
                        // already shown in the hero image above the list.
                        showTrackArtwork = false,
                        // NAME first so it's the default (DetailTrackList
                        // starts on availableSortOptions.first()) -- alphabetical
                        // is the expected default order for an album's tracks.
                        availableSortOptions = listOf(
                            LibrarySortOption.NAME,
                            LibrarySortOption.SHORTEST,
                            LibrarySortOption.LONGEST
                        ),
                        groupByDisc = true,
                        splitInLandscape = true,
                        onEditMetadata = {
                            viewModel.metadata.openMetadataEditor(
                                MetadataEditTarget.Album(
                                    name = detail.name,
                                    artist = albumTracks.firstOrNull()?.artist ?: "",
                                    artworkUri = artworkUri,
                                    tracks = albumTracks
                                )
                            )
                        }
                    )
                }

                is LibraryDetail.PlaylistDetail -> {
                    val playlist = playlists.find { it.id == detail.playlistId }
                    val playlistTracks = playlist?.trackIds.orEmpty().mapNotNull { id -> allTracks.find { it.id == id } }
                    val artworkUri = playlist?.artworkTrackId
                        ?.let { id -> allTracks.find { it.id == id }?.artworkUri }
                        ?: playlistTracks.firstOrNull()?.artworkUri
                    val totalMs = playlistTracks.sumOf { it.durationMs }
                    LibraryDetailPayload(
                        title = playlist?.name ?: "Playlist",
                        subtitle = "${playlistTracks.size} songs • ${formatTotalDuration(totalMs)}",
                        tracks = playlistTracks,
                        showToolbar = true,
                        heroArtwork = HeroArtwork(artworkUri, Icons.AutoMirrored.Filled.QueueMusic),
                        showTrackDuration = true,
                        splitInLandscape = true,
                        onEditPlaylistArtwork = {
                            viewModel.userData.openArtworkPicker(detail.playlistId)
                        }
                    )
                }

                is LibraryDetail.Spotlight -> {
                    val categoryTracks = when (detail.category) {
                        SpotlightCategory.RECENTLY_ADDED -> recentlyAddedTracks
                        SpotlightCategory.MOST_PLAYED -> mostPlayedTracks
                        SpotlightCategory.RECENTLY_PLAYED -> recentlyPlayedTracks
                    }
                    LibraryDetailPayload(
                        title = detail.category.label,
                        subtitle = "${categoryTracks.size} songs",
                        tracks = categoryTracks,
                        showToolbar = false,
                        favouriteTracks = if (detail.category == SpotlightCategory.MOST_PLAYED) {
                            categoryTracks.take(2)
                        } else {
                            null
                        }
                    )
                }

                is LibraryDetail.Genre -> {
                    val genreTracks = allTracks.filter { it.isInGenre(detail.name) }
                    val artworkUri = genres.find { it.name.equals(detail.name, ignoreCase = true) }?.artworkUri
                    val totalMs = genreTracks.sumOf { it.durationMs }
                    LibraryDetailPayload(
                        title = detail.name,
                        subtitle = "${genreTracks.size} songs • ${formatTotalDuration(totalMs)}",
                        tracks = genreTracks,
                        showToolbar = true,
                        heroArtwork = HeroArtwork(artworkUri, Icons.Default.Category),
                        splitInLandscape = true,
                        // An A-Z scrollbar once the genre's tracks start with more than 10 letters.
                        alphabetScrollbarOverLetters = 10
                    )
                }

                is LibraryDetail.Artist -> error("handled above")
            }
        }
        DetailTrackList(
            title = payload.title,
            subtitle = payload.subtitle,
            tracks = payload.tracks,
            currentTrack = currentTrack,
            onBack = { viewModel.navigation.closeLibraryDetail() },
            onTrackClick = { track -> viewModel.playbackQueue.playTrack(track, payload.tracks) },
            onShufflePlay = { pool -> viewModel.transport.playRandomAndShuffle(pool) },
            showToolbar = payload.showToolbar,
            heroArtwork = payload.heroArtwork,
            showTrackArtwork = payload.showTrackArtwork,
            availableSortOptions = payload.availableSortOptions,
            groupByDisc = payload.groupByDisc,
            splitInLandscape = payload.splitInLandscape,
            alphabetScrollbarOverLetters = payload.alphabetScrollbarOverLetters,
            onAddToQueue = { track ->
                viewModel.playbackQueue.addToQueue(track)
                Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
            },
            onAddToPlaylist = { track -> viewModel.userData.openPlaylistPicker(track) },
            onOpenTrackDetails = { track -> viewModel.navigation.openTrackDetails(track) },
            onEditMetadata = payload.onEditMetadata,
            onEditPlaylistArtwork = payload.onEditPlaylistArtwork,
            favouriteTracks = payload.favouriteTracks,
            showTrackDuration = payload.showTrackDuration,
            bottomContentPadding = bottomContentPadding,
            // Landscape punch-hole/notch sits on a side edge -- keep the page clear of it.
            modifier = Modifier
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        )
    }
}

private data class LibraryDetailPayload(
    val title: String,
    val subtitle: String,
    val tracks: List<AudioTrack>,
    val showToolbar: Boolean,
    val heroArtwork: HeroArtwork? = null,
    val showTrackArtwork: Boolean = true,
    val availableSortOptions: List<LibrarySortOption> = DETAIL_SORT_OPTIONS,
    val groupByDisc: Boolean = false,
    val splitInLandscape: Boolean = false,
    val alphabetScrollbarOverLetters: Int? = null,
    val onEditMetadata: (() -> Unit)? = null,
    val onEditPlaylistArtwork: (() -> Unit)? = null,
    val favouriteTracks: List<AudioTrack>? = null,
    val showTrackDuration: Boolean = false
)
