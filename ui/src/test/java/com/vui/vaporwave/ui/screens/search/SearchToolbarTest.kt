package com.vui.vaporwave.ui.screens.search

import com.vui.vaporwave.model.track
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchToolbarTest {
    private fun ids(
        option: SearchSortOption,
        direction: SearchSortDirection,
        vararg tracks: com.vui.vaporwave.model.AudioTrack,
    ) = sortSearchResults(tracks.toList(), option, direction).map { it.id }

    @Test
    fun namesSortIgnoringCaseAndAccents() {
        val result =
            ids(
                SearchSortOption.TRACK_NAME,
                SearchSortDirection.ASCENDING,
                track(1, title = "Zebra"),
                track(2, title = "\u00c9clair"),
                track(3, title = "apple"),
            )

        assertEquals(listOf(3L, 2L, 1L), result)
    }

    @Test
    fun descendingReversesTheOrder() {
        val result =
            ids(
                SearchSortOption.TRACK_NAME,
                SearchSortDirection.DESCENDING,
                track(1, title = "A"),
                track(2, title = "B"),
            )

        assertEquals(listOf(2L, 1L), result)
    }

    @Test
    fun anArtistsSongsComeOutByTitle() {
        val result =
            ids(
                SearchSortOption.ARTIST,
                SearchSortDirection.ASCENDING,
                track(1, title = "B", artist = "Y"),
                track(2, title = "C", artist = "X"),
                track(3, title = "A", artist = "Y"),
                track(4, title = "A", artist = "X"),
            )

        assertEquals(listOf(4L, 2L, 3L, 1L), result)
    }

    @Test
    fun anAlbumsSongsComeOutByDiscAndTrack() {
        val result =
            ids(
                SearchSortOption.ALBUM,
                SearchSortDirection.ASCENDING,
                track(1, title = "Z", album = "Rec", trackNumber = 2),
                track(2, title = "A", album = "Rec", trackNumber = 1),
                track(3, title = "M", album = "Rec", trackNumber = 1, discNumber = 2),
                track(4, title = "Q", album = "Rec"),
            )

        assertEquals(listOf(2L, 1L, 4L, 3L), result)
    }
}
