package com.vui.vaporwave.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryDerivationsTest {

    @Test
    fun filterTracks_blankQueryReturnsEverythingUnchanged() {
        val tracks = listOf(track(1), track(2))
        assertSame(tracks, filterTracks(tracks, ""))
        assertSame(tracks, filterTracks(tracks, "   "))
    }

    @Test
    fun filterTracks_matchesTitleArtistAlbumAndFormatIgnoringCase() {
        val tracks = listOf(
            track(1, title = "Midnight City"),
            track(2, artist = "Midnight Oil"),
            track(3, album = "Midnight Sun"),
            track(4, title = "Other", mimeType = "audio/flac"),
            track(5, title = "Nothing")
        )
        assertEquals(listOf(1L, 2L, 3L), filterTracks(tracks, "midnight").map { it.id })
        assertEquals(listOf(4L), filterTracks(tracks, "flac").map { it.id })
        assertTrue(filterTracks(tracks, "zzz").isEmpty())
    }

    @Test
    fun buildAlbumSummaries_groupsByAlbumAndSortsIgnoringCase() {
        val tracks = listOf(
            track(1, album = "beta", artist = "A", dateAddedMs = 10),
            track(2, album = "Alpha", artist = "B", dateAddedMs = 5),
            track(3, album = "beta", artist = "C", dateAddedMs = 30)
        )
        val albums = buildAlbumSummaries(tracks)
        assertEquals(listOf("Alpha", "beta"), albums.map { it.name })
        val beta = albums.last()
        assertEquals(2, beta.trackCount)
        assertEquals("A", beta.artist) // artist of the first track in the group
        assertEquals(30L, beta.latestDateAddedMs)
    }

    @Test
    fun buildArtistSummaries_groupsByArtistAndSortsIgnoringCase() {
        val tracks = listOf(
            track(1, artist = "zed", dateAddedMs = 1),
            track(2, artist = "Abe", dateAddedMs = 9),
            track(3, artist = "zed", dateAddedMs = 4)
        )
        val artists = buildArtistSummaries(tracks)
        assertEquals(listOf("Abe", "zed"), artists.map { it.name })
        assertEquals(2, artists.last().trackCount)
        assertEquals(4L, artists.last().latestDateAddedMs)
    }

    @Test
    fun selectRecentlyAdded_dropsUndatedTracksAndSortsNewestFirst() {
        val tracks = listOf(
            track(1, dateAddedMs = 5),
            track(2, dateAddedMs = 0),
            track(3, dateAddedMs = 9)
        )
        assertEquals(listOf(3L, 1L), selectRecentlyAdded(tracks).map { it.id })
    }

    @Test
    fun selectRecentlyAdded_isCappedAtTwoHundred() {
        val tracks = (1L..250L).map { track(it, dateAddedMs = it) }
        val result = selectRecentlyAdded(tracks)
        assertEquals(200, result.size)
        assertEquals(250L, result.first().id)
    }

    @Test
    fun rankPlayHistory_ranksMostPlayedByCountTimesDuration() {
        val shortOften = track(1, durationMs = 1_000)
        val longRarely = track(2, durationMs = 100_000)
        val unplayed = track(3)
        val stats = mapOf(
            1L to PlayStat(1, playCount = 10, lastPlayedAt = 50),
            2L to PlayStat(2, playCount = 2, lastPlayedAt = 80)
        )
        val (mostPlayed, recentlyPlayed) = rankPlayHistory(listOf(shortOften, longRarely, unplayed), stats)
        assertEquals(listOf(2L, 1L), mostPlayed.map { it.id }) // 200_000 beats 10_000
        assertEquals(listOf(2L, 1L), recentlyPlayed.map { it.id }) // 80 is newer than 50
    }

    @Test
    fun rankPlayHistory_ignoresTracksWithoutStatsAndCapsAtOneTwentyFive() {
        val tracks = (1L..200L).map { track(it) }
        val stats = (1L..200L).associateWith { PlayStat(it, playCount = 1, lastPlayedAt = it) }
        val (mostPlayed, recentlyPlayed) = rankPlayHistory(tracks, stats)
        assertEquals(125, mostPlayed.size)
        assertEquals(125, recentlyPlayed.size)
        assertEquals(200L, recentlyPlayed.first().id)
        val (none, alsoNone) = rankPlayHistory(tracks, emptyMap())
        assertTrue(none.isEmpty() && alsoNone.isEmpty())
    }
}
