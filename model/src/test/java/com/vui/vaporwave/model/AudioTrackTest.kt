package com.vui.vaporwave.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AudioTrackTest {
    @Test
    fun theBadgeFollowsTheMimeType() {
        assertEquals("FLAC", track(1, mimeType = "audio/flac").formatBadge)
        assertEquals("MP3", track(2).formatBadge)
    }

    @Test
    fun durationsShowHoursOnlyWhenThereAreSome() {
        assertEquals("01:15", track(1, durationMs = 75_000L).formattedDuration)
        assertEquals("1:01:05", track(2, durationMs = 3_665_000L).formattedDuration)
    }

    @Test
    fun technicalDetailsListEverythingKnown() {
        val hiRes = track(1, mimeType = "audio/flac", sampleRateHz = 96_000, bitDepth = 24)

        assertEquals("FLAC \u00b7 24-bit \u00b7 96 kHz \u00b7 Lossless", hiRes.technicalDetails)
        assertEquals("MP3 \u00b7 320 kbps", track(2, bitrateKbps = 320).technicalDetails)
    }

    @Test
    fun technicalDetailsLeaveOutWhatIsNotKnown() {
        val scanned = track(1, mimeType = "audio/flac")

        assertEquals(0, scanned.sampleRateHz)
        assertEquals("FLAC \u00b7 Lossless", scanned.technicalDetails)
    }

    @Test
    fun anOddSampleRateKeepsItsDecimals() {
        assertEquals(
            "MP3 \u00b7 22.05 kHz \u00b7 128 kbps",
            track(1, sampleRateHz = 22_050, bitrateKbps = 128).technicalDetails,
        )
    }

    @Test
    fun sameTitledAlbumsByDifferentAlbumArtistsAreDifferentAlbums() {
        val one = track(1, album = "Live", albumArtist = "One")
        val two = track(2, album = "Live", albumArtist = "Two")

        assertNotEquals(one.albumKey, two.albumKey)
        assertEquals(one.albumKey, track(3, album = "Live", albumArtist = "One", artist = "Guest").albumKey)
    }

    @Test
    fun withoutAnAlbumArtistTheMediaStoreAlbumSeparatesThem() {
        val first = track(1, album = "Live", albumId = 5)

        assertNotEquals(first.albumKey, track(2, album = "Live", albumId = 6).albumKey)
        assertEquals(first.albumKey, track(3, album = "Live", albumId = 5).albumKey)
    }

    @Test
    fun anUntaggedTrackCarriesJustTheUnknownGenre() {
        assertEquals(listOf(UNKNOWN_GENRE), track(1).genres)
    }

    @Test
    fun anUntaggedDiscCountsAsDiscOne() {
        assertEquals(1, track(1, discNumber = 0).disc)
        assertEquals(1, track(2, discNumber = 1).disc)
        assertEquals(3, track(3, discNumber = 3).disc)
    }

    @Test
    fun searchTextHoldsTheSearchableFieldsWithoutCaseOrAccents() {
        val text = track(1, title = "\u00c9clair", artist = "ARTIST", album = "Al").searchText

        assertEquals(
            """eclair
artist
al
mp3""",
            text,
        )
    }
}
