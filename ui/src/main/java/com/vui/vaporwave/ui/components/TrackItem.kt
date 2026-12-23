package com.vui.vaporwave.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack

@Composable
fun TrackItem(
    track: AudioTrack,
    isPlayingThisTrack: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArtwork: Boolean = true,
    /** Shown in artwork's place (from the file's own metadata) when [showArtwork] is false. */
    trackNumber: Int? = null,
    /** Briefly true to flash this row -- e.g. an alphabet-scrollbar jump on a list too short to
     *  actually scroll to it. Caller is responsible for clearing it back to false after a beat. */
    isHighlighted: Boolean = false,
    /** Shows the track's formatted duration just before the overflow menu (e.g. Favourites). */
    showDuration: Boolean = false,
    /** Null hides the trailing overflow menu entirely (e.g. rows that don't support it yet). */
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onTrackDetails: (() -> Unit)? = null,
    /** Non-null shows a plus button at the end of the row (search results use it for add-to-playlist/queue). */
    onAdd: (() -> Unit)? = null,
    /** Playlist pages only: adds "Remove from Playlist" to the overflow menu. */
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    val backgroundColor by animateColorAsState(
        targetValue =
            when {
                isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                isPlayingThisTrack -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                else -> MaterialTheme.colorScheme.surface
            },
        label = "track_bg",
    )

    // Surface(onClick) rather than a clickable modifier on a Surface, so the ripple is clipped to
    // the row's rounded corners.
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
                    .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackLeading(track, isPlayingThisTrack, showArtwork, trackNumber)

            TrackLabels(track, isPlayingThisTrack, modifier = Modifier.weight(1f))

            TrackTrailing(
                track,
                showDuration,
                onAdd,
                onAddToQueue,
                onAddToPlaylist,
                onShare,
                onTrackDetails,
                onRemoveFromPlaylist,
            )
        }
    }
}
