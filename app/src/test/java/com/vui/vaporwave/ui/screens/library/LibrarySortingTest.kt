package com.vui.vaporwave.ui.screens.library

import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.AudioTrack
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortingTest {
    private fun track(
        id: Long,
        title: String = "t$id",
        artist: String = "a",
        durationMs: Long = 1_000,
        dateAddedMs: Long = 0,
        trackNumber: Int = 0,
        discNumber: Int = 0,
    ) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = "album",
        durationMs = durationMs,
        dateAddedMs = dateAddedMs,
        trackNumber = trackNumber,
        discNumber = discNumber,
    )

    private fun ids(tracks: List<AudioTrack>) = tracks.map { it.id }

    @Test
    fun sortTracks_byNameIgnoresCase() {
        val tracks = listOf(track(1, title = "banana"), track(2, title = "Apple"), track(3, title = "cherry"))
        assertEquals(listOf(2L, 1L, 3L), ids(sortTracks(tracks, LibrarySortOption.NAME)))
    }

    @Test
    fun sortTracks_byArtistIgnoresCase() {
        val tracks = listOf(track(1, artist = "zed"), track(2, artist = "Abe"))
        assertEquals(listOf(2L, 1L), ids(sortTracks(tracks, LibrarySortOption.ARTIST)))
    }

    @Test
    fun sortTracks_dateAddedIsNewestFirst() {
        val tracks = listOf(track(1, dateAddedMs = 5), track(2, dateAddedMs = 9), track(3, dateAddedMs = 1))
        assertEquals(listOf(2L, 1L, 3L), ids(sortTracks(tracks, LibrarySortOption.DATE_ADDED)))
    }

    @Test
    fun sortTracks_durationOrders() {
        val tracks = listOf(track(1, durationMs = 300), track(2, durationMs = 100), track(3, durationMs = 200))
        assertEquals(listOf(2L, 3L, 1L), ids(sortTracks(tracks, LibrarySortOption.SHORTEST)))
        assertEquals(listOf(1L, 3L, 2L), ids(sortTracks(tracks, LibrarySortOption.LONGEST)))
    }

    @Test
    fun sortTracks_untaggedTrackNumbersGoLast() {
        val tracks = listOf(track(1, trackNumber = 0), track(2, trackNumber = 2), track(3, trackNumber = 1))
        assertEquals(listOf(3L, 2L, 1L), ids(sortTracks(tracks, LibrarySortOption.TRACK_NUMBER)))
    }

    @Test
    fun sortSummaries_byTrackCountAndName() {
        val albums =
            listOf(
                AlbumSummary("b", "x", null, trackCount = 2),
                AlbumSummary("A", "x", null, trackCount = 9),
                AlbumSummary("c", "x", null, trackCount = 5),
            )
        assertEquals(
            listOf("A", "c", "b"),
            sortSummaries(albums, LibrarySortOption.MOST_TRACKS, {
                it.name
            }, { it.trackCount }).map { it.name },
        )
        assertEquals(
            listOf("b", "c", "A"),
            sortSummaries(albums, LibrarySortOption.LEAST_TRACKS, {
                it.name
            }, { it.trackCount }).map { it.name },
        )
        assertEquals(
            listOf("A", "b", "c"),
            sortSummaries(albums, LibrarySortOption.NAME, {
                it.name
            }, { it.trackCount }).map { it.name },
        )
    }

    @Test
    fun stableTrackNumbers_usesTagsAndFillsGapsPerDisc() {
        val tracks =
            listOf(
                track(1, title = "b", trackNumber = 7, discNumber = 1),
                track(2, title = "a", trackNumber = 0, discNumber = 1),
                track(3, title = "c", trackNumber = 0, discNumber = 1),
                track(4, title = "z", trackNumber = 0, discNumber = 2),
            )
        val numbers = stableTrackNumbers(tracks)
        assertEquals(7, numbers[1L]) // tagged number is kept
        assertEquals(1, numbers[2L]) // untagged: sequential, in name order within the disc
        assertEquals(2, numbers[3L])
        assertEquals(1, numbers[4L]) // each disc restarts its fallback numbering
    }

    @Test
    fun sortTracks_trackNumberGoesByDiscThenNumberThenTitle() {
        val tracks =
            listOf(
                track(1, trackNumber = 1, discNumber = 2),
                track(2, trackNumber = 2, discNumber = 1),
                track(3, trackNumber = 1, discNumber = 1),
                track(4, trackNumber = 0, discNumber = 1),
            )
        assertEquals(listOf(3L, 2L, 4L, 1L), ids(sortTracks(tracks, LibrarySortOption.TRACK_NUMBER)))
    }

    @Test
    fun sortTracks_equalTrackNumbersFallBackToTitle() {
        val tracks = listOf(track(1, title = "b", trackNumber = 1), track(2, title = "A", trackNumber = 1))
        assertEquals(listOf(2L, 1L), ids(sortTracks(tracks, LibrarySortOption.TRACK_NUMBER)))
    }

    @Test
    fun sortTracks_aSummaryOnlyOptionFallsBackToName() {
        val tracks = listOf(track(1, title = "b"), track(2, title = "A"))
        assertEquals(listOf(2L, 1L), ids(sortTracks(tracks, LibrarySortOption.MOST_TRACKS)))
        assertEquals(listOf(2L, 1L), ids(sortTracks(tracks, LibrarySortOption.LEAST_TRACKS)))
    }

    @Test
    fun sortTracks_anAccentedTitleSitsWithItsLetter() {
        val tracks = listOf(track(1, title = "Zebra"), track(2, title = "\u00c9clair"), track(3, title = "apple"))
        assertEquals(listOf(3L, 2L, 1L), ids(sortTracks(tracks, LibrarySortOption.NAME)))
    }

    @Test
    fun stableTrackNumbers_fallbackNumbersSkipTaggedOnes() {
        val tracks =
            listOf(
                track(1, title = "x", trackNumber = 2, discNumber = 1),
                track(2, title = "a", trackNumber = 0, discNumber = 1),
                track(3, title = "b", trackNumber = 0, discNumber = 1),
            )
        val numbers = stableTrackNumbers(tracks)
        assertEquals(2, numbers[1L])
        assertEquals(1, numbers[2L])
        assertEquals(3, numbers[3L])
    }

    @Test
    fun stableTrackNumbers_aTaggedOneIsNeverShownTwice() {
        val tracks =
            listOf(
                track(1, title = "b", trackNumber = 1, discNumber = 1),
                track(2, title = "a", trackNumber = 0, discNumber = 1),
            )
        val numbers = stableTrackNumbers(tracks)
        assertEquals(1, numbers[1L])
        assertEquals(2, numbers[2L])
    }

    @Test
    fun stableTrackNumbers_anUntaggedDiscSharesDiscOneWithTaggedOnes() {
        val tracks =
            listOf(
                track(1, title = "A", trackNumber = 1, discNumber = 1),
                track(2, title = "B", trackNumber = 0, discNumber = 0),
            )

        val numbers = stableTrackNumbers(tracks)

        assertEquals(1, numbers[1L])
        assertEquals(2, numbers[2L])
    }
}
