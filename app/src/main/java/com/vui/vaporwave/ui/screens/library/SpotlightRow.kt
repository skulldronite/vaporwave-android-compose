package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.SpotlightCategory

/**
 * Three at-a-glance category tiles above the playlist list: Recently Added, Most Played and
 * Recently Played, each showing the matching track's artwork. Tapping a tile opens that
 * category's full list (Recently Added: up to 200 tracks; the other two: up to 125).
 */
@Composable
internal fun SpotlightRow(
    recentlyAddedTrack: AudioTrack?,
    mostPlayedTrack: AudioTrack?,
    recentlyPlayedTrack: AudioTrack?,
    onCategoryClick: (SpotlightCategory) -> Unit,
    modifier: Modifier = Modifier,
    tileSize: Dp? = null
) {
    // Portrait: three equal-width squares filling the row. Landscape ([tileSize] set): equal
    // thirds of the very wide screen would be too tall to fit, so the caller passes the largest
    // square that still fits on screen with its labels, spread evenly across the row.
    Row(
        modifier = modifier,
        horizontalArrangement = if (tileSize != null) Arrangement.SpaceEvenly else Arrangement.spacedBy(10.dp)
    ) {
        val tileModifier = if (tileSize != null) Modifier.width(tileSize) else Modifier.weight(1f)
        SpotlightTile(
            label = SpotlightCategory.RECENTLY_ADDED.label,
            track = recentlyAddedTrack,
            onClick = { onCategoryClick(SpotlightCategory.RECENTLY_ADDED) },
            modifier = tileModifier
        )
        SpotlightTile(
            label = SpotlightCategory.MOST_PLAYED.label,
            track = mostPlayedTrack,
            onClick = { onCategoryClick(SpotlightCategory.MOST_PLAYED) },
            modifier = tileModifier
        )
        SpotlightTile(
            label = SpotlightCategory.RECENTLY_PLAYED.label,
            track = recentlyPlayedTrack,
            onClick = { onCategoryClick(SpotlightCategory.RECENTLY_PLAYED) },
            modifier = tileModifier
        )
    }
}

@Composable
private fun SpotlightTile(
    label: String,
    track: AudioTrack?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(28.dp)
            )
            if (track?.artworkUri != null) {
                val context = LocalContext.current
                AsyncImage(
                    model = remember(track.artworkUri) {
                        ImageRequest.Builder(context)
                            .data(track.artworkUri)
                            .size(Size(200, 200))
                            .build()
                    },
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = track?.title ?: "No data yet",
            style = MaterialTheme.typography.labelSmall,
            color = if (track != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            maxLines = 1
        )
    }
}

@Composable
internal fun EmptyLibrarySection(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
