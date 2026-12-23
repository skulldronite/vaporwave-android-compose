package com.vui.vaporwave.data

import android.content.ContentUris
import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.parseGenres

private const val MILLIS_PER_SECOND = 1_000L
private const val TRACKS_PER_DISC = 1_000

/** Reads each required column once, then maps a MediaStore cursor to tracks. */
internal fun Cursor.readAudioTracks(legacyGenresByTrackId: Map<Long, String>): List<AudioTrack> {
    val columns = AudioColumns(this)
    return buildList {
        while (moveToNext()) add(columns.read(this@readAudioTracks, legacyGenresByTrackId))
    }
}

private class AudioColumns(
    cursor: Cursor,
) {
    private val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
    private val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
    private val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
    private val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
    private val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
    private val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
    private val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
    private val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
    private val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
    private val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
    private val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
    private val genreCol =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getColumnIndex(MediaStore.Audio.AudioColumns.GENRE)
        } else {
            -1
        }
    private val albumArtistCol =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getColumnIndex(MediaStore.Audio.AudioColumns.ALBUM_ARTIST)
        } else {
            -1
        }

    fun read(
        cursor: Cursor,
        legacyGenres: Map<Long, String>,
    ): AudioTrack {
        val id = cursor.getLong(idCol)
        val albumId = cursor.getLong(albumIdCol)
        val packedTrack = cursor.getInt(trackCol)
        val genre = if (genreCol >= 0) cursor.getString(genreCol) else legacyGenres[id]
        return AudioTrack(
            id = id,
            title = cursor.getString(titleCol) ?: "Unknown Title",
            artist = knownName(cursor.getString(artistCol), "Unknown Artist"),
            album = knownName(cursor.getString(albumCol), "Unknown Album"),
            durationMs = cursor.getLong(durationCol),
            contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
            // Album rows are eligible for MediaProvider's thumbnail API; track rows are not.
            artworkUri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId),
            mimeType = cursor.getString(mimeCol),
            sizeBytes = cursor.getLong(sizeCol),
            dateAddedMs = cursor.getLong(dateAddedCol) * MILLIS_PER_SECOND,
            trackNumber = packedTrack % TRACKS_PER_DISC,
            discNumber = packedTrack / TRACKS_PER_DISC,
            year = cursor.getInt(yearCol),
            genres = parseGenres(genre),
            albumId = albumId,
            albumArtist = knownName(if (albumArtistCol >= 0) cursor.getString(albumArtistCol) else null, ""),
        )
    }

    private fun knownName(
        value: String?,
        fallback: String,
    ): String = value?.takeUnless { it == "<unknown>" } ?: fallback
}
