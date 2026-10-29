package com.vui.vaporwave.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Resolves a single file (picked or opened via Intent) into a track, and reads the tags MediaStore doesn't expose. */
class TrackResolver(private val context: Context) {

    /**
     * Resolves an AudioTrack from any content or file URI selected via SAF / document picker.
     */
    suspend fun resolveTrackFromUri(uri: Uri): AudioTrack? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs: Long = 0L
        var mimeType: String? = null
        var sampleRate: Int = 44100
        var bitrate: Int = 0
        var trackNumber = 0
        var resolvedOk = false
        var embeddedArt: ByteArray? = null

        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationMs = durStr?.toLongOrNull() ?: 0L
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            // The sample-rate key was added in API 31; older versions have no value to read.
            val srStr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
            } else {
                null
            }
            sampleRate = srStr?.toIntOrNull() ?: 44100
            val brStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            bitrate = (brStr?.toIntOrNull() ?: 0) / 1000
            // Tag value is often "track/total" (e.g. "3/12"); only the part before the slash is
            // the actual track number.
            val trackStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            trackNumber = trackStr?.substringBefore('/')?.toIntOrNull() ?: 0
            // SAF/"Open with" files have no MediaStore album-art row (that lookup is scoped to
            // the scanned library only, see scanLocalTracks below) -- their tags' own embedded
            // cover, if any, is the only artwork source available for them.
            embeddedArt = retriever.embeddedPicture
            resolvedOk = true
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try {
                retriever.release()
            } catch (ignored: Exception) {}
        }

        // Genuinely failed to read this URI as audio -- surface null rather than a bogus entry.
        if (!resolvedOk) return@withContext null

        // Fallback title from OpenableColumns
        if (title.isNullOrBlank()) {
            title = getDisplayName(uri) ?: "Audio File"
        }

        val id = stableIdFor(uri)

        AudioTrack(
            id = id,
            title = title,
            artist = artist ?: "External File",
            album = album ?: "Local Storage",
            durationMs = durationMs,
            contentUri = uri,
            artworkUri = embeddedArt?.let { cacheEmbeddedArtwork(id, it) },
            mimeType = mimeType ?: context.contentResolver.getType(uri) ?: "audio/*",
            sampleRateHz = sampleRate,
            bitrateKbps = bitrate,
            isDemoTrack = false,
            trackNumber = trackNumber,
            sizeBytes = getFileSize(uri) ?: 0L
        )
    }

    /**
     * Caches an externally opened file's embedded cover art to this app's own cache dir so it can
     * be handed to Coil as a plain file Uri, same as every other artworkUri in the app. Named by
     * the track's own stable id, so re-opening the same file overwrites rather than accumulates a
     * duplicate on disk.
     */
    private fun cacheEmbeddedArtwork(trackId: Long, bytes: ByteArray): Uri? = try {
        val dir = File(context.cacheDir, "external_artwork").apply { mkdirs() }
        val file = File(dir, "$trackId.jpg")
        file.outputStream().use { it.write(bytes) }
        Uri.fromFile(file)
    } catch (e: Exception) {
        null
    }

    /**
     * Reads the handful of extra fields Track Details shows but the full-library scan doesn't
     * bother with (see [ExtendedTrackMetadata]). Opens the file with MediaMetadataRetriever, so
     * this is only ever called for one track at a time when its details screen is opened, never
     * across the whole library.
     */
    suspend fun fetchExtendedMetadata(track: AudioTrack): ExtendedTrackMetadata = withContext(Dispatchers.IO) {
        var genre: String? = null
        var recordingDate: String? = null
        var filePath: String? = null
        var albumArtist: String? = null
        var bitrateKbps = 0

        val uri = track.contentUri
        if (uri != null) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                recordingDate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                val brStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                bitrateKbps = (brStr?.toIntOrNull() ?: 0) / 1000
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try {
                    retriever.release()
                } catch (ignored: Exception) {}
            }

            filePath = context.resolveFilePath(uri)
        }

        ExtendedTrackMetadata(
            genre = genre,
            recordingDate = recordingDate,
            filePath = filePath,
            albumArtist = albumArtist,
            bitrateKbps = bitrateKbps
        )
    }

    /**
     * Derives a stable 64-bit id for an externally opened file from its URI.
     * Uses FNV-1a over the full URI string (far larger id space than Uri.hashCode's
     * 32 bits) and steers clear of the reserved -101..-103 range used by demo tracks.
     */
    private fun stableIdFor(uri: Uri): Long {
        var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
        for (b in uri.toString().toByteArray(Charsets.UTF_8)) {
            hash = hash xor (b.toLong() and 0xFF)
            hash *= 1099511628211L // FNV-1a 64-bit prime
        }
        return if (hash in -103L..-101L) hash - 1000L else hash
    }

    private fun getDisplayName(uri: Uri): String? {
        var name: String? = null
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return name ?: uri.lastPathSegment
    }

    private fun getFileSize(uri: Uri): Long? {
        var size: Long? = null
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return size
    }
}
