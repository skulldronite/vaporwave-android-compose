package com.vui.vaporwave.ui.components.nowplaying

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack

/** Dismiss button and the volume / effects / overflow actions along the top of the sheet. */
@Composable
internal fun NowPlayingHeader(
    isLandscape: Boolean,
    isPlaying: Boolean,
    playbackSpeed: Float,
    isSlowedAndReverb: Boolean,
    onDismiss: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenGenre: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrackDetails: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val volumeState = rememberVolumeState()
    val audioManager = LocalContext.current.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    var isOverflowMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = if (isLandscape) 4.dp else 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Collapse",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp)
            )
        }

        // Shifted right of where the row's own edge naturally lands (bleeding a bit into
        // the sheet's 24dp side margin), closer to the true edge of the screen.
        Row(modifier = Modifier.offset(x = 12.dp)) {
            // Hands volume off to Android's own volume panel (same one the hardware rocker shows)
            // rather than a custom slider of our own; ADJUST_SAME changes nothing, it just
            // makes the panel appear.
            IconButton(onClick = {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_SAME,
                    AudioManager.FLAG_SHOW_UI
                )
            }) {
                VolumeLevelIcon(
                    level = when {
                        volumeState.volumePercent <= 0 -> 0
                        volumeState.volumePercent <= 30 -> 1
                        volumeState.volumePercent <= 70 -> 2
                        else -> 3
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onOpenEffects) {
                PlaybackVisualizerIcon(
                    isPlaying = isPlaying,
                    playbackSpeed = playbackSpeed,
                    tint = if (isSlowedAndReverb || isNightcoreSpeed(playbackSpeed)) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Box {
                IconButton(onClick = { isOverflowMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = isOverflowMenuExpanded,
                    onDismissRequest = { isOverflowMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Album") },
                        leadingIcon = { Icon(Icons.Default.Album, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onOpenAlbum()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Artist") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onOpenArtist()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onRequestDelete()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Genres") },
                        leadingIcon = { Icon(Icons.Default.Category, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onOpenGenre()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onOpenSettings()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Track Details") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            isOverflowMenuExpanded = false
                            onOpenTrackDetails()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun NowPlayingDeleteDialog(trackTitle: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete this track?") },
        text = { Text("\"$trackTitle\" will be permanently deleted from your device.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun NowPlayingTitle(track: AudioTrack, isLandscape: Boolean) {
    // Track Title & Artist
    Text(
        text = track.title,
        // Landscape drops a size so the whole right half fits without scrolling.
        style = if (isLandscape) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .basicMarquee()
    )

    Spacer(modifier = Modifier.height(if (isLandscape) 2.dp else 6.dp))

    Text(
        text = "${track.artist} • ${track.album}",
        style = if (isLandscape) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .basicMarquee()
    )
}
