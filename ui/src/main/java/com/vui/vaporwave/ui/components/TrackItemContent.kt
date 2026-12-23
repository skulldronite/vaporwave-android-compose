package com.vui.vaporwave.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporPink

private val ArtworkSize = 52.dp

/** The row's thumbnail, or a decorative icon until (or instead of) the artwork. */
@Composable
private fun TrackArtwork(
    track: AudioTrack,
    isPlayingThisTrack: Boolean,
) {
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val artworkBrush =
        remember(isPlayingThisTrack, surfaceVariant, primaryContainer) {
            Brush.linearGradient(
                listOf(
                    if (isPlayingThisTrack) VaporPink else surfaceVariant,
                    if (isPlayingThisTrack) VaporCyan else primaryContainer,
                ),
            )
        }
    Box(
        modifier =
            Modifier
                .size(ArtworkSize)
                .clip(RoundedCornerShape(8.dp))
                .background(artworkBrush),
        contentAlignment = Alignment.Center,
    ) {
        // The icon sits underneath and the artwork paints over it once loaded, rather than using
        // SubcomposeAsyncImage's loading/error slots -- subcomposition runs a nested composition
        // pass per row during layout, which is measurable while scrolling.
        Icon(
            imageVector = if (isPlayingThisTrack) Icons.Default.GraphicEq else Icons.Default.MusicNote,
            contentDescription = null,
            tint =
                if (isPlayingThisTrack) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
            modifier = Modifier.size(24.dp),
        )
        val artworkUri = track.artworkUri
        if (artworkUri != null) {
            AsyncImage(
                model = rememberArtworkRequest(artworkUri, ArtworkSize),
                // Decorative: the title right beside it already names the track.
                contentDescription = null,
                modifier = Modifier.size(ArtworkSize),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
internal fun RowScope.TrackLeading(
    track: AudioTrack,
    isPlayingThisTrack: Boolean,
    showArtwork: Boolean,
    trackNumber: Int?,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    // Skipped inside an album detail, where every row would just repeat the hero image
    // already shown above the list.
    if (showArtwork) {
        TrackArtwork(track, isPlayingThisTrack)
        Spacer(modifier = Modifier.width(14.dp))
    } else if (trackNumber != null && trackNumber > 0) {
        // The freed slot carries this track's position from its own file metadata.
        Box(
            modifier = Modifier.size(width = 28.dp, height = ArtworkSize),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = trackNumber.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isPlayingThisTrack) FontWeight.Bold else FontWeight.Normal,
                color = if (isPlayingThisTrack) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
    }
}

@Composable
internal fun TrackLabels(
    track: AudioTrack,
    isPlayingThisTrack: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    Column(modifier = modifier) {
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isPlayingThisTrack) FontWeight.Bold else FontWeight.Medium,
            color = if (isPlayingThisTrack) primaryColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = remember(track.artist, track.album) { "${track.artist} • ${track.album}" }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RowScope.TrackTrailing(
    track: AudioTrack,
    showDuration: Boolean,
    onAdd: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onTrackDetails: (() -> Unit)?,
    onRemoveFromPlaylist: (() -> Unit)?,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    if (showDuration) {
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = track.formattedDuration,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (onAdd != null) {
        IconButton(onClick = onAdd) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add to playlist or queue",
                tint = primaryColor,
            )
        }
    }

    if (hasTrackOptions(onAddToQueue, onAddToPlaylist, onShare, onTrackDetails)) {
        TrackOptionsMenu(
            onAddToQueue,
            onAddToPlaylist,
            onShare,
            onTrackDetails,
            onRemoveFromPlaylist = onRemoveFromPlaylist,
        )
    }
}

private fun hasTrackOptions(
    queue: (() -> Unit)?,
    playlist: (() -> Unit)?,
    share: (() -> Unit)?,
    details: (() -> Unit)?,
): Boolean = queue != null || playlist != null || share != null || details != null
