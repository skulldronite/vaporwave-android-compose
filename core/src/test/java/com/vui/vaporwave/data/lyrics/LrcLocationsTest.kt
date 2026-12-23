package com.vui.vaporwave.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LrcLocationsTest {
    @Test
    fun lrcPath_replacesTheExtension() {
        assertEquals("/music/a/song.lrc", LrcLocations.lrcPathFor("/music/a/song.mp3"))
    }

    @Test
    fun lrcPath_ignoresADotInAFolderName() {
        assertEquals("/music/vol.1/song.lrc", LrcLocations.lrcPathFor("/music/vol.1/song"))
    }

    @Test
    fun safDocumentId_addressesTheFileByItsPath() {
        val id =
            LrcLocations.safDocumentId(
                "primary:Music",
                "/storage/emulated/0",
                "/storage/emulated/0/Music/Artist/Album/01 - Intro.lrc",
            )
        assertEquals("primary:Music/Artist/Album/01 - Intro.lrc", id)
    }

    @Test
    fun safDocumentId_keepsTwoSameNamedFilesApart() {
        val first =
            LrcLocations.safDocumentId(
                "primary:Music",
                "/storage/emulated/0",
                "/storage/emulated/0/Music/One/01 - Intro.lrc",
            )
        val second =
            LrcLocations.safDocumentId(
                "primary:Music",
                "/storage/emulated/0",
                "/storage/emulated/0/Music/Two/01 - Intro.lrc",
            )
        assertEquals(false, first == second)
    }

    @Test
    fun safDocumentId_isNullOutsideTheGrantedFolder() {
        assertNull(
            LrcLocations.safDocumentId("primary:Music", "/storage/emulated/0", "/storage/emulated/0/Podcasts/x.lrc"),
        )
        assertNull(
            LrcLocations.safDocumentId("primary:Music", "/storage/emulated/0", "/storage/emulated/0/MusicVideos/x.lrc"),
        )
    }

    @Test
    fun safDocumentId_handlesAWholeVolumeGrantOnAnSdCard() {
        val id = LrcLocations.safDocumentId("1234-5678:", "/storage/emulated/0", "/storage/1234-5678/Music/x.lrc")
        assertEquals("1234-5678:Music/x.lrc", id)
    }

    @Test
    fun safDocumentId_isNullForAFileOnAnotherVolume() {
        assertNull(LrcLocations.safDocumentId("primary:Music", "/storage/emulated/0", "/storage/1234-5678/Music/x.lrc"))
    }
}
