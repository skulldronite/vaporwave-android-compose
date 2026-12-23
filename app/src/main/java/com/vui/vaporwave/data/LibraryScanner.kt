package com.vui.vaporwave.data

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.vui.vaporwave.mediaAccess
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Scans local audio storage via MediaStore. */
class LibraryScanner(
    private val context: Context,
) {
    /**
     * Scans local audio storage via MediaStore.
     * Compatible with Android 10 (API 29) through Android 16 (API 36).
     */
    suspend fun scanLocalTracks(): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            val tracks = mutableListOf<AudioTrack>()

            val projection =
                arrayOf(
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
                    MediaStore.Audio.Media.YEAR,
                ) +
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        // The GENRE column on the audio table only exists from Android 11 (API 30).
                        arrayOf(MediaStore.Audio.AudioColumns.GENRE, MediaStore.Audio.AudioColumns.ALBUM_ARTIST)
                    } else {
                        emptyArray()
                    }
            // Android 10 has no such column, so genres come from MediaStore's separate genres table.
            val legacyGenresByTrackId =
                if (Build.VERSION.SDK_INT <
                    Build.VERSION_CODES.R
                ) {
                    queryLegacyGenres()
                } else {
                    emptyMap()
                }

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
            val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

            mediaAccess("Scan local audio tracks") {
                val cursor =
                    context.contentResolver.query(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        projection,
                        selection,
                        null,
                        sortOrder,
                    )

                cursor?.use { tracks.addAll(it.readAudioTracks(legacyGenresByTrackId)) }
            }.onFailure { tracks.clear() }

            tracks
        }

    /**
     * Android 10 only: track id -> genre, built from MediaStore's genres table and each genre's
     * members. Several genres on one track are joined with ';' so parseGenres splits them again.
     */
    private fun queryLegacyGenres(): Map<Long, String> {
        val result = HashMap<Long, String>()
        mediaAccess("Read legacy MediaStore genres") {
            context.contentResolver
                .query(
                    MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                    null,
                    null,
                    null,
                )?.use { genres ->
                    while (genres.moveToNext()) {
                        val genreId = genres.getLong(0)
                        val genreName = genres.getString(1) ?: continue
                        addGenreMembers(result, genreId, genreName)
                    }
                }
        }.onFailure { result.clear() }
        return result
    }

    private fun addGenreMembers(
        result: MutableMap<Long, String>,
        genreId: Long,
        genreName: String,
    ) {
        context.contentResolver
            .query(
                MediaStore.Audio.Genres.Members
                    .getContentUri("external", genreId),
                arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                null,
                null,
                null,
            )?.use { members ->
                while (members.moveToNext()) {
                    val trackId = members.getLong(0)
                    result[trackId] = result[trackId]?.let { existing -> "$existing;$genreName" } ?: genreName
                }
            }
    }
}
