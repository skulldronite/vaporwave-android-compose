package com.vui.vaporwave.ui.screens.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.ui.graphics.vector.ImageVector
import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.ArtistSummary
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.GenreSummary

enum class LibrarySortOption(val label: String, val icon: ImageVector) {
    NAME("Name", Icons.Default.SortByAlpha),
    DATE_ADDED("Date Added", Icons.Default.Schedule),
    ARTIST("Artist", Icons.Default.Person),
    TRACK_NUMBER("Track Number", Icons.Default.FormatListNumbered),
    SHORTEST("Shortest First", Icons.Default.ArrowUpward),
    LONGEST("Longest First", Icons.Default.ArrowDownward),
    MOST_TRACKS("Most Tracks", Icons.Default.ArrowDownward),
    LEAST_TRACKS("Least Tracks", Icons.Default.ArrowUpward)
}

// Allocated once rather than inline at each call site: a fresh list on every recomposition is a
// new instance for the toolbar to compare, so it could never be skipped.

/** Sort options for the Albums, Genres and Artists lists. */
internal val SUMMARY_SORT_OPTIONS = listOf(
    LibrarySortOption.NAME,
    LibrarySortOption.MOST_TRACKS,
    LibrarySortOption.LEAST_TRACKS
)

/** Sort options for plain track lists (Tracks and Favourites). */
internal val TRACK_LIST_SORT_OPTIONS = listOf(LibrarySortOption.NAME, LibrarySortOption.ARTIST)

/** Default sort options for artist, playlist and spotlight detail pages. */
internal val DETAIL_SORT_OPTIONS = listOf(
    LibrarySortOption.NAME,
    LibrarySortOption.DATE_ADDED,
    LibrarySortOption.ARTIST
)

// CASE_INSENSITIVE_ORDER rather than sortedBy { it.lowercase() }: the selector in sortedBy runs
// on every comparison, so lowercasing there allocates O(n log n) throwaway strings for a sort
// that is otherwise allocation-free.
internal fun sortTracks(tracks: List<AudioTrack>, sortOption: LibrarySortOption): List<AudioTrack> = when (sortOption) {
    LibrarySortOption.NAME -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

    LibrarySortOption.DATE_ADDED -> tracks.sortedByDescending { it.dateAddedMs }

    LibrarySortOption.ARTIST -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist })

    // Untagged tracks (trackNumber == 0) sort after every numbered one rather than jumping
    // to the front.
    LibrarySortOption.TRACK_NUMBER -> tracks.sortedBy { if (it.trackNumber == 0) Int.MAX_VALUE else it.trackNumber }

    LibrarySortOption.SHORTEST -> tracks.sortedBy { it.durationMs }

    LibrarySortOption.LONGEST -> tracks.sortedByDescending { it.durationMs }

    // Album/artist-only options; a bare track list has no "track count" of its own.
    LibrarySortOption.MOST_TRACKS, LibrarySortOption.LEAST_TRACKS ->
        tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
}

/**
 * The number to show on each track's left edge in [DiscTrackRow]'s disc-grouped layouts (album
 * detail, and artist detail's Tracks view): a track's own trackNumber tag where present, or a
 * sequential fallback where it's missing (0) -- so a row is never left blank just because the
 * file wasn't tagged. Computed once from [tracks] in its own name-sorted order and grouped by
 * disc (never from whatever sort the caller currently has applied), so a track's displayed number
 * stays fixed no matter how the visible list is currently sorted -- re-sorting shortest-to-longest
 * moves a track's row, not its number. [tracks] should already be scoped to one album's tracks;
 * for an artist's tracks (spanning several albums, each with its own "disc 1"), call this per
 * album and merge the resulting maps, not on the flattened list.
 */
internal fun stableTrackNumbers(tracks: List<AudioTrack>): Map<Long, Int> {
    val numbers = mutableMapOf<Long, Int>()
    tracks.groupBy { it.discNumber }.forEach { (_, discTracks) ->
        val canonicalOrder = discTracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        var nextFallback = 1
        canonicalOrder.forEach { track ->
            numbers[track.id] = if (track.trackNumber > 0) track.trackNumber else nextFallback++
        }
    }
    return numbers
}

internal fun sortAlbums(albums: List<AlbumSummary>, sortOption: LibrarySortOption): List<AlbumSummary> = when (sortOption) {
    LibrarySortOption.MOST_TRACKS -> albums.sortedByDescending { it.trackCount }
    LibrarySortOption.LEAST_TRACKS -> albums.sortedBy { it.trackCount }
    else -> albums.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

internal fun sortGenres(genres: List<GenreSummary>, sortOption: LibrarySortOption): List<GenreSummary> = when (sortOption) {
    LibrarySortOption.MOST_TRACKS -> genres.sortedByDescending { it.trackCount }
    LibrarySortOption.LEAST_TRACKS -> genres.sortedBy { it.trackCount }
    else -> genres.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

internal fun sortArtists(artists: List<ArtistSummary>, sortOption: LibrarySortOption): List<ArtistSummary> = when (sortOption) {
    LibrarySortOption.MOST_TRACKS -> artists.sortedByDescending { it.trackCount }
    LibrarySortOption.LEAST_TRACKS -> artists.sortedBy { it.trackCount }
    else -> artists.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}
