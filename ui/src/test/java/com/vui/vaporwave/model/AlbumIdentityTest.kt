package com.vui.vaporwave.model

import com.vui.vaporwave.ui.screens.artist.groupArtistTracksByAlbum
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumIdentityTest {
    @Test
    fun sameTitledAlbumsByDifferentAlbumArtistsAreSeparate() {
        val tracks =
            listOf(
                track(1, album = "Greatest Hits", albumArtist = "Queen"),
                track(2, album = "Greatest Hits", albumArtist = "Queen"),
                track(3, album = "Greatest Hits", albumArtist = "ABBA"),
            )
        val albums = buildAlbumSummaries(tracks)
        assertEquals(2, albums.size)
        assertEquals(setOf(2, 1), albums.map { it.trackCount }.toSet())
        assertEquals(setOf("Queen", "ABBA"), albums.map { it.artist }.toSet())
    }

    @Test
    fun aCompilationTaggedVariousArtistsStaysOneAlbum() {
        val tracks =
            listOf(
                track(1, artist = "A", album = "Now 99", albumArtist = "Various Artists"),
                track(2, artist = "B", album = "Now 99", albumArtist = "Various Artists"),
                track(3, artist = "C", album = "Now 99", albumArtist = "Various Artists"),
            )
        val album = buildAlbumSummaries(tracks).single()
        assertEquals(3, album.trackCount)
        assertEquals("Various Artists", album.artist)
    }

    @Test
    fun withoutAnAlbumArtistTheMediaStoreAlbumIdSeparatesAlbums() {
        val tracks =
            listOf(
                track(1, album = "Live", albumId = 10),
                track(2, album = "Live", albumId = 10),
                track(3, album = "Live", albumId = 11),
            )
        assertEquals(2, buildAlbumSummaries(tracks).size)
    }

    @Test
    fun theKeyIsWhatDetailPagesFilterBy() {
        val tracks =
            listOf(
                track(1, album = "Live", albumArtist = "One"),
                track(2, album = "Live", albumArtist = "Two"),
            )
        val first = buildAlbumSummaries(tracks).first { it.artist == "One" }
        assertEquals(listOf(1L), tracks.filter { it.albumKey == first.key }.map { it.id })
    }

    @Test
    fun artistPagesGroupTheirTracksByTheSameKey() {
        val tracks =
            listOf(
                track(1, album = "Live", albumArtist = "One"),
                track(2, album = "Live", albumArtist = "Two"),
            )
        val groups = groupArtistTracksByAlbum(tracks)
        assertEquals(2, groups.size)
        assertEquals(tracks.map { it.albumKey }.toSet(), groups.map { it.key }.toSet())
    }
}
