package com.vui.vaporwave.data.tagging

import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumEditFieldsTest {
    private val baseline =
        MetadataFields(
            title = "",
            artist = "First",
            album = "Album",
            albumArtist = "",
            genre = "Rock",
            recordingDate = "2001",
            trackNumber = 0,
            discNumber = 0,
        )
    private val second = track(2, title = "Two", artist = "Second")
    private val secondOwn = ExtendedTrackMetadata(genre = "Jazz", recordingDate = "1999", albumArtist = "Various")

    @Test
    fun `fields the user did not change stay the track's own`() {
        val result = baseline.copy(album = "Renamed").forAlbumTrack(baseline, second, secondOwn)

        assertEquals("Second", result.artist)
        assertEquals("Jazz", result.genre)
        assertEquals("1999", result.recordingDate)
        assertEquals("Various", result.albumArtist)
        assertEquals("Renamed", result.album)
    }

    @Test
    fun `fields the user changed apply to every track`() {
        val result = baseline.copy(genre = "Pop", artist = "Everyone").forAlbumTrack(baseline, second, secondOwn)

        assertEquals("Pop", result.genre)
        assertEquals("Everyone", result.artist)
        assertEquals("1999", result.recordingDate)
    }

    @Test
    fun `title and numbers always come from the track`() {
        val result = baseline.copy(title = "Ignored", trackNumber = 9).forAlbumTrack(baseline, second, secondOwn)

        assertEquals("Two", result.title)
        assertEquals(second.trackNumber, result.trackNumber)
        assertEquals(second.discNumber, result.discNumber)
    }

    @Test
    fun `a number that went from a value to empty is marked for removal`() {
        val base = baseline.copy(trackNumber = 4, discNumber = 0)

        val cleared = base.copy(trackNumber = 0).forTrackEdit(base)
        val untouched = base.forTrackEdit(base)

        assertTrue(cleared.clearTrackNumber)
        assertTrue(!cleared.clearDiscNumber)
        assertTrue(!untouched.clearTrackNumber)
    }
}
