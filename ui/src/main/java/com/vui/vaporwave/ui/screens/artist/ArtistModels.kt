package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.sortedByName
import com.vui.vaporwave.ui.screens.library.discThenTrackOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Which of the artist screen's two layouts is showing. Always starts on Tracks when reopened. */
enum class ArtistViewMode { TRACKS, ALBUMS }

/** Sort order for the Albums grid -- distinct from LibrarySortOption, since these sort whole
 *  albums (by their combined duration or release year) rather than individual tracks. */
enum class ArtistAlbumSortOption(
    val label: String,
) {
    NAME("Name"),
    LONGEST("Longest First"),
    SHORTEST("Shortest First"),
    RELEASE_ORDER("Newest First"),
}

/** One of an artist's albums, with everything the Tracks/Albums views need already resolved. */
@Immutable
data class ArtistAlbumGroup(
    val name: String,
    val year: Int,
    val artworkUri: Uri?,
    val tracks: ImmutableList<AudioTrack>,
    /** [AudioTrack.albumKey] of the album's tracks. */
    val key: String = name,
)

/**
 * Groups an artist's tracks by album, sorted within each album by disc, then track number (untagged last), then title.
 */
fun groupArtistTracksByAlbum(tracks: List<AudioTrack>): List<ArtistAlbumGroup> =
    tracks
        .groupBy { it.albumKey }
        .map { (key, albumTracks) ->
            ArtistAlbumGroup(
                name = albumTracks.first().album,
                key = key,
                year = albumTracks.firstOrNull { it.year > 0 }?.year ?: 0,
                artworkUri = albumTracks.firstOrNull { it.artworkUri != null }?.artworkUri,
                tracks = albumTracks.sortedWith(discThenTrackOrder).toImmutableList(),
            )
        }

/**
 * The albums in Albums mode, ordered by [sort]. Albums that tie (the same length or year) come out by
 * name rather than in the order the library happened to be scanned.
 */
internal fun sortAlbumGroups(
    groups: List<ArtistAlbumGroup>,
    sort: ArtistAlbumSortOption,
): List<ArtistAlbumGroup> =
    when (sort) {
        ArtistAlbumSortOption.NAME -> {
            groups.sortedByName { it.name }
        }

        ArtistAlbumSortOption.LONGEST -> {
            byLength(groups, longestFirst = true)
        }

        ArtistAlbumSortOption.SHORTEST -> {
            byLength(groups, longestFirst = false)
        }

        // Untagged (year == 0) albums sink to the bottom regardless of direction -- there's no
        // sane place to put "unknown" in a chronological order.
        ArtistAlbumSortOption.RELEASE_ORDER -> {
            groups.sortedByName { it.name }.sortedWith(
                compareByDescending<ArtistAlbumGroup> { it.year > 0 }.thenByDescending { it.year },
            )
        }
    }

// Each album's length is added up once, not once per comparison.
private fun byLength(
    groups: List<ArtistAlbumGroup>,
    longestFirst: Boolean,
): List<ArtistAlbumGroup> {
    val withLength = groups.sortedByName { it.name }.map { group -> group to group.tracks.sumOf { it.durationMs } }
    val ordered = if (longestFirst) withLength.sortedByDescending { it.second } else withLength.sortedBy { it.second }
    return ordered.map { it.first }
}
