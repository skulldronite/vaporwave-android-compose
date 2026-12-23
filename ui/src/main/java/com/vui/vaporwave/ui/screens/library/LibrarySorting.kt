package com.vui.vaporwave.ui.screens.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.ui.graphics.vector.ImageVector
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.sortedByName
import kotlinx.collections.immutable.persistentListOf

// Allocated once rather than inline at each call site: a fresh list on every recomposition is a
// new instance for the toolbar to compare, so it could never be skipped.

/** Sort options for the Albums, Genres and Artists lists. */
internal val SUMMARY_SORT_OPTIONS =
    listOf(
        LibrarySortOption.NAME,
        LibrarySortOption.MOST_TRACKS,
        LibrarySortOption.LEAST_TRACKS,
    )

/** Sort options for plain track lists (Tracks and Favourites). */
internal val TRACK_LIST_SORT_OPTIONS = listOf(LibrarySortOption.NAME, LibrarySortOption.ARTIST)

/** Default sort options for artist, playlist and spotlight detail pages. */
internal val DETAIL_SORT_OPTIONS =
    persistentListOf(
        LibrarySortOption.NAME,
        LibrarySortOption.DATE_ADDED,
        LibrarySortOption.ARTIST,
    )

/** By disc, then number, then title. Untagged tracks (trackNumber == 0) sort after every numbered one. */
internal val discThenTrackOrder: Comparator<AudioTrack> =
    compareBy<AudioTrack>({ it.disc }, {
        if (it.trackNumber ==
            0
        ) {
            Int.MAX_VALUE
        } else {
            it.trackNumber
        }
    })
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }

// Names sort the way the device's language expects, ignoring case and accents (see sortedByName).
internal fun sortTracks(
    tracks: List<AudioTrack>,
    sortOption: LibrarySortOption,
): List<AudioTrack> =
    when (sortOption) {
        LibrarySortOption.NAME -> tracks.sortedByName { it.title }

        LibrarySortOption.DATE_ADDED -> tracks.sortedByDescending { it.dateAddedMs }

        LibrarySortOption.ARTIST -> tracks.sortedByName { it.artist }

        LibrarySortOption.TRACK_NUMBER -> tracks.sortedWith(discThenTrackOrder)

        LibrarySortOption.SHORTEST -> tracks.sortedBy { it.durationMs }

        LibrarySortOption.LONGEST -> tracks.sortedByDescending { it.durationMs }

        // Album/artist-only options; a bare track list has no "track count" of its own.
        LibrarySortOption.MOST_TRACKS, LibrarySortOption.LEAST_TRACKS -> tracks.sortedByName { it.title }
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
    tracks.groupBy { it.disc }.forEach { (_, discTracks) ->
        // Fallback numbers skip the ones the disc's tagged tracks already use, so no number shows twice.
        val taken = discTracks.mapNotNullTo(HashSet()) { it.trackNumber.takeIf { number -> number > 0 } }
        var nextFallback = 1
        discTracks.sortedByName { it.title }.forEach { track ->
            numbers[track.id] =
                if (track.trackNumber > 0) {
                    track.trackNumber
                } else {
                    while (nextFallback in taken) nextFallback++
                    nextFallback++
                }
        }
    }
    return numbers
}

/**
 * Album / genre / artist rows: ordered by track count for the "most / least tracks" options, and
 * by name otherwise.
 */
internal fun <T> sortSummaries(
    items: List<T>,
    sortOption: LibrarySortOption,
    name: (T) -> String,
    trackCount: (T) -> Int,
): List<T> =
    when (sortOption) {
        LibrarySortOption.MOST_TRACKS -> items.sortedByDescending(trackCount)
        LibrarySortOption.LEAST_TRACKS -> items.sortedBy(trackCount)
        else -> items.sortedByName(name = name)
    }
