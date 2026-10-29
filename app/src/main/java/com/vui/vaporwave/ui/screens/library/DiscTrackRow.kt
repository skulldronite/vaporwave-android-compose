package com.vui.vaporwave.ui.screens.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.Playlist

/**
 * A single track row for album detail's disc-grouped layout: track number, title, and duration --
 * no artwork (already shown once in the hero above) and no artist/album line (both are already
 * known from the album context), unlike the general-purpose TrackItem used elsewhere.
 */
@Composable
fun DiscTrackRow(
    track: AudioTrack,
    isPlayingThisTrack: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAddToQueue: () -> Unit = {},
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onTrackDetails: () -> Unit,
    // A stable display number -- see [stableTrackNumbers]. Both callers (album detail and
    // artist detail's Tracks view) pass one in explicitly rather than relying on this default,
    // so that an untagged track still gets a number instead of leaving this blank.
    leadingNumber: Int = track.trackNumber
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isPlayingThisTrack) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "disc_track_bg"
    )
    var isMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = backgroundColor,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                // Blank rather than "0" when the tag was absent, same convention as TrackItem's
                // own track-number slot.
                if (leadingNumber > 0) {
                    Text(
                        text = leadingNumber.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isPlayingThisTrack) FontWeight.Bold else FontWeight.Normal,
                        color = if (isPlayingThisTrack) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            // Wraps instead of ellipsizing -- a long title used to get cut off with "..." here.
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isPlayingThisTrack) FontWeight.Bold else FontWeight.Medium,
                color = if (isPlayingThisTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = track.formattedDuration,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Small gap before the overflow button so it doesn't crowd right up against the
            // duration it's now sitting next to.
            Spacer(modifier = Modifier.width(4.dp))
            Box {
                IconButton(onClick = { isMenuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Track options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = { isMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        onClick = {
                            isMenuExpanded = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            isMenuExpanded = false
                            onAddToPlaylist()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            isMenuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Track Details") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            isMenuExpanded = false
                            onTrackDetails()
                        }
                    )
                }
            }
        }
    }
}
