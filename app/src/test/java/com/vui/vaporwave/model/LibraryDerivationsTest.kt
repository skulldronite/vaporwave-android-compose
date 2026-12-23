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
        val tracks =
            listOf(
                track(1, title = "Midnight City"),
                track(2, artist = "Midnight Oil"),
                track(3, album = "Midnight Sun"),
                track(4, title = "Other", mimeType = "audio/flac"),
                track(5, title = "Nothing"),
            )
        assertEquals(listOf(1L, 2L, 3L), filterTracks(tracks, "midnight").map { it.id })
        assertEquals(listOf(4L), filterTracks(tracks, "flac").map { it.id })
        assertTrue(filterTracks(tracks, "zzz").isEmpty())
    }

    @Test
    fun buildAlbumSummaries_groupsByAlbumAndSortsIgnoringCase() {
        val tracks =
            listOf(
                track(1, album = "beta", artist = "A", dateAddedMs = 10),
                track(2, album = "Alpha", artist = "B", dateAddedMs = 5),
                track(3, album = "beta", artist = "C", dateAddedMs = 30),
            )
        val albums = buildAlbumSummaries(tracks)
        assertEquals(listOf("Alpha", "beta"), albums.map { it.name })
        val beta = albums.last()
        assertEquals(2, beta.trackCount)
        assertEquals(VARIOUS_ARTISTS, beta.artist) // two artists and no album-artist tag
        assertEquals(30L, beta.latestDateAddedMs)
    }

    @Test
    fun buildArtistSummaries_groupsByArtistAndSortsIgnoringCase() {
        val tracks =
            listOf(
                track(1, artist = "zed", dateAddedMs = 1),
                track(2, artist = "Abe", dateAddedMs = 9),
                track(3, artist = "zed", dateAddedMs = 4),
            )
        val artists = buildArtistSummaries(tracks)
        assertEquals(listOf("Abe", "zed"), artists.map { it.name })
        assertEquals(2, artists.last().trackCount)
        assertEquals(4L, artists.last().latestDateAddedMs)
    }

    @Test
    fun selectRecentlyAdded_dropsUndatedTracksAndSortsNewestFirst() {
        val tracks =
            listOf(
                track(1, dateAddedMs = 5),
                track(2, dateAddedMs = 0),
                track(3, dateAddedMs = 9),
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
        val stats =
            mapOf(
                1L to PlayStat(1, playCount = 10, lastPlayedAt = 50),
                2L to PlayStat(2, playCount = 2, lastPlayedAt = 80),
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

    @Test
    fun buildArtistSummaries_treatsDifferentLetterCaseAsTheSameArtist() {
        val tracks =
            listOf(
                track(1, artist = "AC/DC"),
                track(2, artist = "Ac/Dc"),
                track(3, artist = " ac/dc "),
                track(4, artist = "AC/DC"),
            )
        val artists = buildArtistSummaries(tracks)
        assertEquals(1, artists.size)
        assertEquals("AC/DC", artists.single().name) // the spelling most tracks use
        assertEquals(4, artists.single().trackCount)
    }

    @Test
    fun buildArtistSummaries_withNoMostCommonSpellingKeepsTheFirst() {
        val artists = buildArtistSummaries(listOf(track(1, artist = "Zed"), track(2, artist = "zed")))
        assertEquals(listOf("Zed"), artists.map { it.name })
    }

    @Test
    fun filterTracks_findsAccentedNamesFromPlainLettersAndTheOtherWayRound() {
        val tracks = listOf(track(1, title = "\u00c9clair"), track(2, title = "Plain"))

        assertEquals(listOf(1L), filterTracks(tracks, "eclair").map { it.id })
        assertEquals(listOf(1L), filterTracks(tracks, "\u00e9CLAIR").map { it.id })
        assertEquals(listOf(2L), filterTracks(tracks, "plain").map { it.id })
    }

    @Test
    fun buildAlbumSummaries_anAccentedAlbumSitsWithItsLetter() {
        val albums =
            buildAlbumSummaries(
                listOf(track(1, album = "Zebra"), track(2, album = "\u00c9clair"), track(3, album = "apple")),
            )
        assertEquals(listOf("apple", "\u00c9clair", "Zebra"), albums.map { it.name })
    }

    @Test
    fun buildAlbumSummaries_aCompilationWithoutAnAlbumArtistIsVariousArtists() {
        val tracks =
            listOf(
                track(1, artist = "A", album = "Hits", albumId = 5),
                track(2, artist = "B", album = "Hits", albumId = 5),
            )

        assertEquals(VARIOUS_ARTISTS, buildAlbumSummaries(tracks).single().artist)
    }

    @Test
    fun buildAlbumSummaries_oneArtistAcrossLetterCasesKeepsTheirName() {
        val tracks =
            listOf(
                track(1, artist = "AC/DC", album = "Live", albumId = 7),
                track(2, artist = "ac/dc", album = "Live", albumId = 7),
            )

        assertEquals("AC/DC", buildAlbumSummaries(tracks).single().artist)
    }

    @Test
    fun buildAlbumSummaries_anAlbumArtistTagWinsOverTheTracksArtists() {
        val tracks =
            listOf(
                track(1, artist = "A", album = "Hits", albumArtist = "Label"),
                track(2, artist = "B", album = "Hits", albumArtist = "Label"),
            )

        assertEquals("Label", buildAlbumSummaries(tracks).single().artist)
    }
}
