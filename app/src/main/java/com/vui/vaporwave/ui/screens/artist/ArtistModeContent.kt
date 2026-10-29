package com.vui.vaporwave.ui.screens.artist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.screens.library.DiscTrackRow
import com.vui.vaporwave.ui.screens.library.shareTrack

/**
 * The Tracks / Albums content, shared by the portrait list (as one lazy item) and the landscape
 * split's right-hand list. Tracks mode groups every track under its album's header; Albums mode is
 * a 3-wide grid of the artist's albums.
 */
@Composable
internal fun ArtistModeContent(
    viewMode: ArtistViewMode,
    viewModeChangedByUser: Boolean,
    tracksModeGroups: List<ArtistAlbumGroup>,
    albumsModeGroups: List<ArtistAlbumGroup>,
    trackNumbers: Map<Long, Int>,
    currentTrack: AudioTrack?,
    onTrackClick: (AudioTrack) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenTrackDetails: (AudioTrack) -> Unit
) {
    val context = LocalContext.current
    AnimatedContent(
        targetState = viewMode,
        // `using null`, same reasoning as the library-detail stack transition in
        // LibraryDetailOverlay: Tracks and Albums content are rarely the same height, and
        // AnimatedContent's default SizeTransform would clip/zoom across that
        // difference instead of just letting the crossfade play out in place.
        transitionSpec = {
            if (!viewModeChangedByUser) {
                // Skips animating a restored value -- e.g. leaving an album that
                // was opened from the Albums tab recomposes this screen fresh, and
                // without this guard it visibly played the Tracks-to-Albums wipe
                // below as if the user had just switched tabs, instead of it
                // simply already having been on Albums.
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                // A directional wipe rather than a plain crossfade -- new content
                // slides in from the side matching whichever tab it's coming from,
                // old content slides out the opposite way, matching the swipe
                // gesture's own left/right sense.
                val direction = if (targetState == ArtistViewMode.ALBUMS) 1 else -1
                (slideInHorizontally(initialOffsetX = { width -> direction * width }) + fadeIn()) togetherWith
                    (slideOutHorizontally(targetOffsetX = { width -> -direction * width }) + fadeOut()) using null
            }
        },
        label = "artistViewMode",
        modifier = Modifier.fillMaxWidth()
    ) { mode ->
        Column(modifier = Modifier.fillMaxWidth()) {
            when (mode) {
                ArtistViewMode.TRACKS -> {
                    tracksModeGroups.forEachIndexed { index, group ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                        AlbumGroupHeader(group, modifier = Modifier.padding(horizontal = 8.dp))
                        group.tracks.forEach { track ->
                            DiscTrackRow(
                                track = track,
                                isPlayingThisTrack = currentTrack?.id == track.id,
                                onClick = { onTrackClick(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onShare = { shareTrack(context, track) },
                                onTrackDetails = { onOpenTrackDetails(track) },
                                leadingNumber = trackNumbers[track.id] ?: track.trackNumber,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }

                ArtistViewMode.ALBUMS -> {
                    albumsModeGroups.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { group ->
                                AlbumSquare(
                                    group = group,
                                    onClick = { onOpenAlbum(group.name) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - row.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
