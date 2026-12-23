package com.vui.vaporwave.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * The overflow button at the end of a track row. A null action leaves its entry out. The menu
 * itself is only composed while open, so rows that are merely scrolling past don't pay for it.
 */
@Composable
internal fun TrackOptionsMenu(
    onAddToQueue: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onTrackDetails: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** Playlist pages only: takes the track out of the playlist (not off the device). */
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    var isExpanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { isExpanded = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Track options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isExpanded) {
            DropdownMenu(expanded = true, onDismissRequest = { isExpanded = false }) {
                val close = { isExpanded = false }
                onAddToQueue?.let { AppMenuItem("Add to Queue", Icons.AutoMirrored.Filled.QueueMusic, close, it) }
                onAddToPlaylist?.let {
                    AppMenuItem("Add to Playlist", Icons.AutoMirrored.Filled.PlaylistAdd, close, it)
                }
                onShare?.let { AppMenuItem("Share", Icons.Default.Share, close, it) }
                onTrackDetails?.let { AppMenuItem("Track Details", Icons.Default.Info, close, it) }
                onRemoveFromPlaylist?.let {
                    AppMenuItem("Remove from Playlist", Icons.Default.RemoveCircleOutline, close, it)
                }
            }
        }
    }
}
