package com.vui.vaporwave.ui.screens.artist

import com.vui.vaporwave.model.track
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistModelsTest {
    private fun group(
        name: String,
        year: Int,
        vararg durations: Long,
    ) = ArtistAlbumGroup(
        name = name,
        year = year,
        artworkUri = null,
        tracks = durations.mapIndexed { i, d -> track(i.toLong(), album = name, durationMs = d) }.toImmutableList(),
    )

    @Test
    fun groupArtistTracksByAlbum_sortsByDiscThenTrackAndTakesFirstYear() {
        val tracks =
            listOf(
                track(1, album = "A", discNumber = 2, trackNumber = 1),
                track(2, album = "A", year = 1999, discNumber = 1, trackNumber = 2),
                track(3, album = "A", year = 2005, discNumber = 1, trackNumber = 1),
                track(4, album = "B"),
            )
        val groups = groupArtistTracksByAlbum(tracks)
        val a = groups.single { it.name == "A" }
        assertEquals(listOf(3L, 2L, 1L), a.tracks.map { it.id })
        assertEquals(1999, a.year)
        assertEquals(0, groups.single { it.name == "B" }.year)
    }

    @Test
    fun groupArtistTracksByAlbum_putsAnUntaggedDiscWithDiscOneInTrackOrder() {
        val tracks =
            listOf(
                track(1, album = "A", discNumber = 1, trackNumber = 2),
                track(2, album = "A", discNumber = 0, trackNumber = 1),
            )

        assertEquals(listOf(2L, 1L), groupArtistTracksByAlbum(tracks).single().tracks.map { it.id })
    }

    @Test
    fun groupArtistTracksByAlbum_putsUntaggedTrackNumbersLastThenByTitle() {
        val tracks =
            listOf(
                track(1, title = "Zed", album = "A"),
                track(2, title = "Amp", album = "A"),
                track(3, title = "Mid", album = "A", trackNumber = 5),
            )

        assertEquals(listOf(3L, 2L, 1L), groupArtistTracksByAlbum(tracks).single().tracks.map { it.id })
    }

    @Test
    fun groupArtistTracksByAlbum_keepsSameNamedAlbumsApartWithDistinctKeys() {
        val tracks =
            listOf(
                track(1, album = "Greatest Hits", albumArtist = "Various"),
                track(2, album = "Greatest Hits", albumArtist = "Artist"),
            )

        val groups = groupArtistTracksByAlbum(tracks)

        assertEquals(2, groups.size)
        assertEquals(2, groups.map { it.key }.distinct().size)
    }

    @Test
    fun sortAlbumGroups_byNameIgnoresCase() {
        val groups = listOf(group("beta", 0, 1), group("Alpha", 0, 1))
        assertEquals(listOf("Alpha", "beta"), sortAlbumGroups(groups, ArtistAlbumSortOption.NAME).map { it.name })
    }

    @Test
    fun sortAlbumGroups_byDurationUsesCombinedTrackLength() {
        val groups = listOf(group("short", 0, 100), group("long", 0, 200, 300))
        assertEquals(listOf("long", "short"), sortAlbumGroups(groups, ArtistAlbumSortOption.LONGEST).map { it.name })
        assertEquals(listOf("short", "long"), sortAlbumGroups(groups, ArtistAlbumSortOption.SHORTEST).map { it.name })
    }

    @Test
    fun sortAlbumGroups_releaseOrderIsNewestFirstWithUntaggedLast() {
        val groups = listOf(group("none", 0, 1), group("old", 1990, 1), group("new", 2020, 1))
        assertEquals(
            listOf("new", "old", "none"),
            sortAlbumGroups(groups, ArtistAlbumSortOption.RELEASE_ORDER).map { it.name },
        )
    }

    @Test
    fun sortAlbumGroups_tiesComeOutByName() {
        val sameLength = listOf(group("Zed", 0, 100), group("Amp", 0, 100))
        val sameYear = listOf(group("Zed", 2000, 1), group("Amp", 2000, 1), group("None", 0, 1))

        assertEquals(listOf("Amp", "Zed"), sortAlbumGroups(sameLength, ArtistAlbumSortOption.LONGEST).map { it.name })
        assertEquals(listOf("Amp", "Zed"), sortAlbumGroups(sameLength, ArtistAlbumSortOption.SHORTEST).map { it.name })
        assertEquals(
            listOf("Amp", "Zed", "None"),
            sortAlbumGroups(sameYear, ArtistAlbumSortOption.RELEASE_ORDER).map {
                it.name
            },
        )
    }
}
