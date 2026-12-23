package com.vui.vaporwave.ui.screens.artist

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.screens.library.DiscTrackRow
import com.vui.vaporwave.ui.screens.library.TrackRowActions
import com.vui.vaporwave.ui.screens.library.leadingNumberFor

private const val MODE_FADE_MS = 220
internal const val ALBUMS_PER_ROW = 3

/**
 * The Tracks / Albums content, added to the list it is called from -- the portrait list below its
 * header, or the landscape split's right-hand list. Tracks mode groups every track under its
 * album's header; Albums mode is a 3-wide grid of the artist's albums.
 *
 * These are real lazy items, so only the rows on screen are composed however many tracks the
 * artist has. Switching modes swaps the items, which fade out and in; [animateSwitch] is false for
 * a restored mode (coming back from an album opened from the Albums tab) so that doesn't replay
 * as if the user had just switched tabs.
 */
internal fun LazyListScope.artistModeItems(
    viewMode: ArtistViewMode,
    animateSwitch: Boolean,
    tracksModeGroups: List<ArtistAlbumGroup>,
    albumRows: List<List<ArtistAlbumGroup>>,
    trackNumbers: Map<Long, Int>,
    currentTrack: AudioTrack?,
    onTrackClick: (AudioTrack) -> Unit,
    onOpenAlbum: (ArtistAlbumGroup) -> Unit,
    actions: TrackRowActions,
) {
    // Items fade in and out in place as the mode changes, without sliding around the list.
    val fade = if (animateSwitch) tween<Float>(MODE_FADE_MS) else null
    when (viewMode) {
        ArtistViewMode.TRACKS -> {
            tracksModeGroups.forEachIndexed { index, group ->
                if (index > 0) {
                    item(key = "gap-$index") {
                        Spacer(
                            modifier =
                                Modifier
                                    .animateItem(
                                        fadeInSpec = fade,
                                        placementSpec = null,
                                        fadeOutSpec = fade,
                                    ).height(20.dp),
                        )
                    }
                }
                item(key = "header-${group.key}") {
                    AlbumGroupHeader(
                        group,
                        modifier =
                            Modifier
                                .animateItem(
                                    fadeInSpec = fade,
                                    placementSpec = null,
                                    fadeOutSpec = fade,
                                ).padding(horizontal = 8.dp),
                    )
                }
                items(group.tracks, key = { "track-${it.id}" }) { track ->
                    DiscTrackRow(
                        track = track,
                        isPlayingThisTrack = currentTrack?.id == track.id,
                        onClick = { onTrackClick(track) },
                        onAddToQueue = { actions.onAddToQueue(track) },
                        onAddToPlaylist = { actions.onAddToPlaylist(track) },
                        onShare = { actions.onShare(track) },
                        onTrackDetails = { actions.onOpenTrackDetails(track) },
                        leadingNumber = leadingNumberFor(track, trackNumbers),
                        modifier =
                            Modifier
                                .animateItem(
                                    fadeInSpec = fade,
                                    placementSpec = null,
                                    fadeOutSpec = fade,
                                ).padding(horizontal = 8.dp),
                    )
                }
            }
        }

        ArtistViewMode.ALBUMS -> {
            albumModeItems(albumRows, onOpenAlbum, fade)
        }
    }
}

private fun LazyListScope.albumModeItems(
    albumRows: List<List<ArtistAlbumGroup>>,
    onOpenAlbum: (ArtistAlbumGroup) -> Unit,
    fade: FiniteAnimationSpec<Float>?,
) {
    items(albumRows, key = { "albums-${it.first().key}" }) { row ->
        Row(
            modifier =
                Modifier
                    .animateItem(
                        fadeInSpec = fade,
                        placementSpec = null,
                        fadeOutSpec = fade,
                    ).fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            row.forEach { group ->
                AlbumSquare(
                    group = group,
                    onClick = { onOpenAlbum(group) },
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(ALBUMS_PER_ROW - row.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
