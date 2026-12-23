package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackItem

/**
 * The track rows themselves, shared by the portrait list (under its collapsing header item) and
 * the landscape split's right-hand list. With [discGroups] set (album detail) the rows are
 * grouped under "Disc N" headers; otherwise [sortedTracks] is shown as a flat list.
 */
internal fun LazyListScope.detailTrackRows(
    sortedTracks: List<AudioTrack>,
    discGroups: Map<Int, List<AudioTrack>>?,
    showDiscHeaders: Boolean,
    trackNumbers: Map<Long, Int>,
    currentTrack: AudioTrack?,
    sortOption: LibrarySortOption,
    highlightedTrackId: Long?,
    showTrackArtwork: Boolean,
    showTrackDuration: Boolean,
    onTrackClick: (AudioTrack) -> Unit,
    actions: TrackRowActions,
    onRemoveTrack: ((AudioTrack) -> Unit)? = null,
) {
    if (discGroups != null) {
        // Grouping (not sorting) by disc -- within each disc's own sub-list, the
        // relative order from the already-sorted sortedTracks is preserved, so the
        // active Shortest/Longest sort still applies per disc rather than
        // interleaving tracks from different discs by duration.
        discGroups.forEach { (discNumber, discTracks) ->
            if (showDiscHeaders) {
                item(key = "disc_$discNumber") {
                    Text(
                        text = "Disc $discNumber",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
            }
            items(items = discTracks, key = { it.id }) { track ->
                DiscTrackRow(
                    track = track,
                    isPlayingThisTrack = currentTrack?.id == track.id,
                    onClick = { onTrackClick(track) },
                    onAddToQueue = { actions.onAddToQueue(track) },
                    onAddToPlaylist = { actions.onAddToPlaylist(track) },
                    onShare = { actions.onShare(track) },
                    onTrackDetails = { actions.onOpenTrackDetails(track) },
                    leadingNumber = leadingNumberFor(track, trackNumbers),
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    } else {
        items(items = sortedTracks, key = { it.id }) { track ->
            val isPlayingThis = currentTrack?.id == track.id
            TrackItem(
                track = track,
                isPlayingThisTrack = isPlayingThis,
                onClick = { onTrackClick(track) },
                modifier = Modifier.padding(horizontal = 8.dp),
                showArtwork = showTrackArtwork,
                // Only meaningful once the list is actually ordered by it -- shown
                // under Name sort too it'd read as index-like clutter unrelated to
                // the alphabetical order on screen.
                trackNumber = if (sortOption == LibrarySortOption.TRACK_NUMBER) track.trackNumber else null,
                isHighlighted = track.id == highlightedTrackId,
                showDuration = showTrackDuration,
                onAddToQueue = { actions.onAddToQueue(track) },
                onAddToPlaylist = { actions.onAddToPlaylist(track) },
                onShare = { actions.onShare(track) },
                onTrackDetails = { actions.onOpenTrackDetails(track) },
                onRemoveFromPlaylist = onRemoveTrack?.let { remove -> { remove(track) } },
            )
        }
    }
}
