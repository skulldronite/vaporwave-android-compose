package com.vui.vaporwave.ui.screens.artist

import com.vui.vaporwave.model.AudioTrack
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistModelsTest {

    private fun track(id: Long, album: String, year: Int = 0, durationMs: Long = 1_000, disc: Int = 0, number: Int = 0) = AudioTrack(
        id = id,
        title = "t$id",
        artist = "artist",
        album = album,
        durationMs = durationMs,
        year = year,
        discNumber = disc,
        trackNumber = number
    )

    private fun group(name: String, year: Int, vararg durations: Long) = ArtistAlbumGroup(
        name = name,
        year = year,
        artworkUri = null,
        tracks = durations.mapIndexed { i, d -> track(i.toLong(), name, durationMs = d) }
    )

    @Test
    fun groupArtistTracksByAlbum_sortsByDiscThenTrackAndTakesFirstYear() {
        val tracks = listOf(
            track(1, "A", year = 0, disc = 2, number = 1),
            track(2, "A", year = 1999, disc = 1, number = 2),
            track(3, "A", year = 2005, disc = 1, number = 1),
            track(4, "B")
        )
        val groups = groupArtistTracksByAlbum(tracks)
        val a = groups.single { it.name == "A" }
        assertEquals(listOf(3L, 2L, 1L), a.tracks.map { it.id })
        assertEquals(1999, a.year)
        assertEquals(0, groups.single { it.name == "B" }.year)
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
            sortAlbumGroups(groups, ArtistAlbumSortOption.RELEASE_ORDER).map { it.name }
        )
    }
}
