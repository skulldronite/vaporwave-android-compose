package com.vui.vaporwave.ui.screens.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackOptionsMenu

/**
 * A single track row for album detail's disc-grouped layout: track number, title, and duration --
 * no artwork (already shown once in the hero above) and no artist/album line (both are already
 * known from the album context), unlike the general-purpose TrackItem used elsewhere.
 */
@Composable
internal fun DiscTrackRow(
    track: AudioTrack,
    isPlayingThisTrack: Boolean,
    onClick: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onTrackDetails: () -> Unit,
    modifier: Modifier = Modifier,
    // A stable display number -- see [stableTrackNumbers]. Callers pass one in explicitly so that
    // an untagged track still gets a number instead of leaving this blank.
    leadingNumber: Int = track.trackNumber,
) {
    val backgroundColor by animateColorAsState(
        targetValue =
            if (isPlayingThisTrack) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        label = "disc_track_bg",
    )

    // Surface(onClick) rather than a clickable modifier, so the ripple is clipped to the rounded
    // corners and the row is announced as a button.
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = backgroundColor,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiscTrackNumber(leadingNumber, isPlayingThisTrack)
            Spacer(modifier = Modifier.width(12.dp))
            // Wraps instead of ellipsizing -- a long title used to get cut off with "..." here.
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isPlayingThisTrack) FontWeight.Bold else FontWeight.Medium,
                color =
                    if (isPlayingThisTrack) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = track.formattedDuration,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(4.dp))
            TrackOptionsMenu(
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onShare = onShare,
                onTrackDetails = onTrackDetails,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
private fun DiscTrackNumber(
    leadingNumber: Int,
    isPlayingThisTrack: Boolean,
) {
    Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
        // Blank rather than "0" when the tag was absent, same convention as TrackItem's
        // own track-number slot.
        if (leadingNumber > 0) {
            Text(
                text = leadingNumber.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isPlayingThisTrack) FontWeight.Bold else FontWeight.Normal,
                color =
                    if (isPlayingThisTrack) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }
}
