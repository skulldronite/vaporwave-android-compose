package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.ui.SpotlightCategory
import com.vui.vaporwave.ui.rememberIsLandscape
import java.util.Locale

@Composable
internal fun PlaylistsList(
    playlists: List<Playlist>,
    allTracks: List<AudioTrack>,
    onPlaylistClick: (Playlist) -> Unit,
    recentlyAddedTrack: AudioTrack?,
    mostPlayedTrack: AudioTrack?,
    recentlyPlayedTrack: AudioTrack?,
    onCategoryClick: (SpotlightCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    // Missing/deleted tracks are simply skipped -- a playlist's trackIds can outlive the files
    // they point at.
    val tracksById = remember(allTracks) { allTracks.associateBy { it.id } }
    val sortedPlaylists = remember(playlists) {
        playlists.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    val listState = rememberLazyListState()
    val isLandscape = rememberIsLandscape()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Landscape: the largest square that still leaves room for the row's own padding and the two
        // label lines under it, capped by a third of the width so the three always fit side by side.
        val landscapeTileSize = if (isLandscape) {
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
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                SpotlightRow(
                    recentlyAddedTrack = recentlyAddedTrack,
                    mostPlayedTrack = mostPlayedTrack,
                    recentlyPlayedTrack = recentlyPlayedTrack,
                    onCategoryClick = onCategoryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    tileSize = landscapeTileSize
                )
            }

            if (sortedPlaylists.isEmpty()) {
                item {
                    EmptyLibrarySection(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        message = "No playlists yet.\nTap the + on Now Playing to create one.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 32.dp)
                    )
                }
            } else {
                items(sortedPlaylists, key = { it.id }) { playlist ->
                    val playlistTracks = remember(playlist.trackIds, tracksById) {
                        playlist.trackIds.mapNotNull { tracksById[it] }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlaylistClick(playlist) }
                            .padding(start = 8.dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(24.dp)
                            )
                            val artworkUri = playlist.artworkTrackId
                                ?.let { id -> tracksById[id]?.artworkUri }
                                ?: playlistTracks.firstOrNull()?.artworkUri
                            if (artworkUri != null) {
                                val context = LocalContext.current
                                AsyncImage(
                                    model = remember(artworkUri) {
                                        ImageRequest.Builder(context)
                                            .data(artworkUri)
                                            .size(Size(128, 128))
                                            .build()
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                        Spacer(modifier = Modifier.size(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${playlist.trackIds.size} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = formatTotalDuration(playlistTracks.sumOf { it.durationMs }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** e.g. 3661000ms -> "1:01:01"; under an hour -> "12:34". */
internal fun formatTotalDuration(totalMs: Long): String {
    val totalSeconds = totalMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
