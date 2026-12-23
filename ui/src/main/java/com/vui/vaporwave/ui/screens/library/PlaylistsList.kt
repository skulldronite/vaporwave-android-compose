package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.SpotlightCategory
import com.vui.vaporwave.model.sortedByName
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

@Composable
internal fun PlaylistsList(
    playlists: ImmutableList<Playlist>,
    allTracks: ImmutableList<AudioTrack>,
    onPlaylistClick: (Playlist) -> Unit,
    recentlyAddedTrack: AudioTrack?,
    mostPlayedTrack: AudioTrack?,
    recentlyPlayedTrack: AudioTrack?,
    onCategoryClick: (SpotlightCategory) -> Unit,
    onRenamePlaylist: (Playlist, String) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Missing/deleted tracks are simply skipped -- a playlist's trackIds can outlive the files
    // they point at.
    val tracksById = remember(allTracks) { allTracks.associateBy { it.id }.toImmutableMap() }
    val sortedPlaylists =
        remember(playlists) {
            playlists.sortedByName { it.name }
        }

    val dialogs = rememberPlaylistDialogs(playlists, onRenamePlaylist, onDeletePlaylist)

    val listState = rememberLazyListState()
    val isLandscape = rememberIsLandscape()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Landscape: the largest square that still leaves room for the row's own padding and the two
        // label lines under it, capped by a third of the width so the three always fit side by side.
        val landscapeTileSize =
            if (isLandscape) {
                val fitsHeight = maxHeight - 8.dp - 24.dp - 44.dp
                val fitsWidth = (maxWidth - 16.dp - 8.dp) / 3 - 12.dp
                minOf(fitsHeight, fitsWidth).coerceAtLeast(72.dp)
            } else {
                null
            }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = rememberListBottomPadding(), top = 8.dp, start = 8.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                SpotlightRow(
                    recentlyAddedTrack = recentlyAddedTrack,
                    mostPlayedTrack = mostPlayedTrack,
                    recentlyPlayedTrack = recentlyPlayedTrack,
                    onCategoryClick = onCategoryClick,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                    tileSize = landscapeTileSize,
                )
            }

            if (sortedPlaylists.isEmpty()) {
                item {
                    EmptyLibrarySection(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        message = "No playlists yet.\nTap the + on Now Playing to create one.",
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 32.dp),
                    )
                }
            } else {
                items(sortedPlaylists, key = { it.id }) { playlist ->
                    PlaylistListRow(playlist, tracksById, onPlaylistClick, dialogs)
                }
            }
        }
    }
}

@Composable
private fun PlaylistListRow(
    playlist: Playlist,
    tracksById: ImmutableMap<Long, AudioTrack>,
    onPlaylistClick: (Playlist) -> Unit,
    dialogs: PlaylistDialogActions,
) {
    val playlistTracks =
        remember(playlist.trackIds, tracksById) {
            playlist.trackIds.mapNotNull { tracksById[it] }
        }
    val artworkUri =
        playlist.artworkTrackId
            ?.let { id -> tracksById[id]?.artworkUri }
            ?: playlistTracks.firstOrNull()?.artworkUri
    PlaylistRow(
        playlist = playlist,
        playlistTracks = remember(playlistTracks) { (playlistTracks).toImmutableList() },
        artworkUri = artworkUri,
        onClick = { onPlaylistClick(playlist) },
        onRename = { dialogs.onRename(playlist) },
        onDelete = { dialogs.onDelete(playlist) },
    )
}
