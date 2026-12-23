package com.vui.vaporwave.data

import android.database.Cursor
import android.net.Uri
import com.vui.vaporwave.model.AudioTrack
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaStoreTracksTest {
    @Test
    fun aLegacyRowKeepsPackedDiscNumbersDatesAndGenreFallback() {
        val cursor = mockk<Cursor>()
        val columns =
            listOf(
                "_id",
                "title",
                "artist",
                "album",
                "duration",
                "album_id",
                "mime_type",
                "_size",
                "date_added",
                "track",
                "year",
            )
        every { cursor.getColumnIndexOrThrow(any()) } answers { columns.indexOf(firstArg<String>()) }
        every { cursor.moveToNext() } returnsMany listOf(true, false)
        every { cursor.getLong(any()) } answers {
            when (columns[firstArg<Int>()]) {
                "_id" -> 1L
                "album_id" -> 2L
                "duration" -> 10_000L
                "date_added" -> 7L
                else -> 64L
            }
        }
        every { cursor.getInt(any()) } answers { if (columns[firstArg<Int>()] == "track") 2003 else 2024 }
        every { cursor.getString(any()) } answers {
            when (columns[firstArg<Int>()]) {
                "artist" -> "<unknown>"
                "album" -> "Album"
                "mime_type" -> "audio/flac"
                else -> null
            }
        }
        mockkStatic(Uri::class)
        every { Uri.withAppendedPath(any(), any()) } returns mockk(relaxed = true)
        try {
            val track: AudioTrack = cursor.readAudioTracks(mapOf(1L to "Jazz")).single()
            assertEquals("Unknown Title", track.title)
            assertEquals("Unknown Artist", track.artist)
            assertEquals("Album", track.album)
            assertEquals(3, track.trackNumber)
            assertEquals(2, track.discNumber)
            assertEquals(7_000L, track.dateAddedMs)
            assertEquals(listOf("Jazz"), track.genres)
        } finally {
            unmockkStatic(Uri::class)
        }
    }
}
