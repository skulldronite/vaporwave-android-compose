package com.vui.vaporwave.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.parseGenres
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Scans local audio storage via MediaStore. */
class LibraryScanner(private val context: Context) {

    /**
     * Scans local audio storage via MediaStore.
     * Compatible with Android 10 (API 29) through Android 16 (API 36).
     */
    suspend fun scanLocalTracks(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR
        ) + if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // The GENRE column on the audio table only exists from Android 11 (API 30).
            arrayOf(MediaStore.Audio.AudioColumns.GENRE)
        } else {
            emptyArray()
        }
        // Android 10 has no such column, so genres come from MediaStore's separate genres table.
        val legacyGenresByTrackId = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) queryLegacyGenres() else emptyMap()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val mimeCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateAddedCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val trackCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    it.getColumnIndex(MediaStore.Audio.AudioColumns.GENRE)
                } else {
                    -1
                }

                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val title = it.getString(titleCol) ?: "Unknown Title"
                    val artist = it.getString(artistCol) ?: "Unknown Artist"
                    val album = it.getString(albumCol) ?: "Unknown Album"
                    val duration = it.getLong(durationCol)
                    val albumId = it.getLong(albumIdCol)
                    val mimeType = it.getString(mimeCol)
                    val size = it.getLong(sizeCol)
                    // DATE_ADDED is stored in seconds since epoch; normalize to milliseconds.
                    val dateAddedMs = it.getLong(dateAddedCol) * 1000L
                    // MediaStore packs disc number into the thousands place (e.g. disc 2 track 3
                    // is stored as 2003), so isolate the actual track number with % 1000 and the
                    // disc number with integer division -- 0 for a plain, un-prefixed track
                    // number, meaning a single-disc (or untagged) release.
                    val trackColValue = it.getInt(trackCol)
                    val trackNumber = trackColValue % 1000
                    val discNumber = trackColValue / 1000
                    val year = it.getInt(yearCol)
                    val rawGenre = if (genreCol >= 0) it.getString(genreCol) else legacyGenresByTrackId[id]

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    // Deliberately the ALBUMS table row URI, not the track's own content URI.
                    // MediaProvider only serves a thumbnail (via ContentResolver.loadThumbnail,
                    // which is the sole API used to open this artworkUri -- see
                    // AudioThumbnailFetcher and ContentUriBitmapLoader) for rows in tables it
                    // considers thumbnail-eligible, which for audio means the album, not the
                    // individual track. openInputStream/getType directly on this same URI does
                    // fail ("Unknown URL") since it's not a generically-openable file -- but that
                    // failure is specific to that different code path, not to loadThumbnail's
                    // openTypedAssetFileDescriptor request, which is what MediaProvider actually
                    // implements album-art serving through.
                    val artworkUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI,
                        albumId
                    )

                    tracks.add(
                        AudioTrack(
                            id = id,
                            title = title,
                            artist = if (artist == "<unknown>") "Unknown Artist" else artist,
                            album = if (album == "<unknown>") "Unknown Album" else album,
                            durationMs = duration,
                            contentUri = contentUri,
                            artworkUri = artworkUri,
                            mimeType = mimeType,
                            sizeBytes = size,
                            isDemoTrack = false,
                            dateAddedMs = dateAddedMs,
                            trackNumber = trackNumber,
                            discNumber = discNumber,
                            year = year,
                            genres = parseGenres(rawGenre)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        tracks
    }

    /**
     * Android 10 only: track id -> genre, built from MediaStore's genres table and each genre's
     * members. Several genres on one track are joined with ';' so parseGenres splits them again.
     */
    private fun queryLegacyGenres(): Map<Long, String> {
        val result = HashMap<Long, String>()
        try {
            context.contentResolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                null,
                null,
                null
            )?.use { genres ->
                while (genres.moveToNext()) {
                    val genreId = genres.getLong(0)
                    val genreName = genres.getString(1) ?: continue
                    context.contentResolver.query(
                        MediaStore.Audio.Genres.Members.getContentUri("external", genreId),
                        arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                        null,
                        null,
                        null
                    )?.use { members ->
                        while (members.moveToNext()) {
                            val trackId = members.getLong(0)
                            result[trackId] = result[trackId]?.let { existing -> "$existing;$genreName" } ?: genreName
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }
}
