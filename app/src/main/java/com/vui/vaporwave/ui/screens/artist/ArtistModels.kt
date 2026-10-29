package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
import com.vui.vaporwave.model.AudioTrack

/** Which of the artist screen's two layouts is showing. Always starts on Tracks when reopened. */
enum class ArtistViewMode { TRACKS, ALBUMS }

/** Sort order for the Albums grid -- distinct from LibrarySortOption, since these sort whole
 *  albums (by their combined duration or release year) rather than individual tracks. */
enum class ArtistAlbumSortOption(val label: String) {
    NAME("Name"),
    LONGEST("Longest First"),
    SHORTEST("Shortest First"),
    RELEASE_ORDER("Release Order")
}

/** One of an artist's albums, with everything the Tracks/Albums views need already resolved. */
data class ArtistAlbumGroup(
    val name: String,
    val year: Int,
    val artworkUri: Uri?,
    val tracks: List<AudioTrack>
)

/** Groups an artist's tracks by album, sorted within each album by disc then track number. */
fun groupArtistTracksByAlbum(tracks: List<AudioTrack>): List<ArtistAlbumGroup> = tracks.groupBy { it.album }
    .map { (albumName, albumTracks) ->
        ArtistAlbumGroup(
            name = albumName,
            year = albumTracks.firstOrNull { it.year > 0 }?.year ?: 0,
            artworkUri = albumTracks.firstOrNull { it.artworkUri != null }?.artworkUri,
            tracks = albumTracks.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }))
        )
    }

/** The albums in Albums mode, ordered by [sort]. */
internal fun sortAlbumGroups(groups: List<ArtistAlbumGroup>, sort: ArtistAlbumSortOption): List<ArtistAlbumGroup> = when (sort) {
    ArtistAlbumSortOption.NAME -> groups.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    ArtistAlbumSortOption.LONGEST -> groups.sortedByDescending { g -> g.tracks.sumOf { it.durationMs } }

    ArtistAlbumSortOption.SHORTEST -> groups.sortedBy { g -> g.tracks.sumOf { it.durationMs } }

    // Untagged (year == 0) albums sink to the bottom regardless of direction -- there's no
    // sane place to put "unknown" in a chronological order.
    ArtistAlbumSortOption.RELEASE_ORDER -> groups.sortedWith(
        compareByDescending<ArtistAlbumGroup> { it.year > 0 }.thenByDescending { it.year }
    )
}
