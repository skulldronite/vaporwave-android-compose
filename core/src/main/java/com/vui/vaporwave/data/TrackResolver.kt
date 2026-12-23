package com.vui.vaporwave.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.vui.vaporwave.mediaAccess
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Resolves a single file (picked or opened via Intent) into a track, and reads the tags MediaStore doesn't expose. */
class TrackResolver(
    private val context: Context,
) {
    /**
     * Resolves an AudioTrack from any content or file URI selected via SAF / document picker.
     */
    suspend fun resolveTrackFromUri(uri: Uri): AudioTrack? =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            var title: String? = null
            var artist: String? = null
            var album: String? = null
            var durationMs: Long = 0L
            var mimeType: String? = null
            var sampleRate = 0
            var bitrate: Int = 0
            var trackNumber = 0
            var resolvedOk = false
            var embeddedArt: ByteArray? = null

            try {
                mediaAccess("Read external audio metadata") {
                    retriever.setDataSource(context, uri)
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    durationMs = durStr?.toLongOrNull() ?: 0L
                    mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                    sampleRate = readSampleRate(context, uri, retriever)
                    val brStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    bitrate = (brStr?.toIntOrNull() ?: 0) / BITS_PER_KILOBIT
                    // Tag value is often "track/total" (e.g. "3/12"); only the part before the slash is
                    // the actual track number.
                    val trackStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    trackNumber = trackStr?.substringBefore('/')?.toIntOrNull() ?: 0
                    // SAF/"Open with" files have no MediaStore album-art row (that lookup is scoped to
                    // the scanned library only, see scanLocalTracks below) -- their tags' own embedded
                    // cover, if any, is the only artwork source available for them.
                    embeddedArt = retriever.embeddedPicture
                    resolvedOk = true
                }
            } finally {
                val _ = runCatching { retriever.release() }
            }

            // Genuinely failed to read this URI as audio -- surface null rather than a bogus entry.
            if (!resolvedOk) return@withContext null

            val openable = queryOpenableInfo(uri)
            val resolvedTitle =
                title?.takeIf { it.isNotBlank() }
                    ?: openable.displayName ?: uri.lastPathSegment ?: "Audio File"

            val id = stableIdFor(uri)

            AudioTrack(
                id = id,
                title = resolvedTitle,
                artist = artist ?: "External File",
                album = album ?: "Local Storage",
                durationMs = durationMs,
                contentUri = uri,
                artworkUri = embeddedArt?.let { cacheEmbeddedArtwork(id, it) },
                mimeType = mimeType ?: context.contentResolver.getType(uri) ?: "audio/*",
                sampleRateHz = sampleRate,
                bitrateKbps = bitrate,
                trackNumber = trackNumber,
                sizeBytes = openable.sizeBytes ?: 0L,
            )
        }

    /**
     * Caches an externally opened file's embedded cover art to this app's own cache dir so it can
     * be handed to Coil as a plain file Uri, same as every other artworkUri in the app. Named by
     * the track's own stable id, so re-opening the same file overwrites rather than accumulates a
     * duplicate on disk.
     */
    private fun cacheEmbeddedArtwork(
        trackId: Long,
        bytes: ByteArray,
    ): Uri? =
        mediaAccess("Cache embedded artwork") {
            val dir = File(context.cacheDir, "external_artwork").apply { mkdirs() }
            val file = File(dir, "$trackId.jpg")
            file.outputStream().use { it.write(bytes) }
            pruneArtworkCache(dir)
            Uri.fromFile(file)
        }.getOrNull()

    /** Keeps only the most recently written covers, so opening many files over time can't fill the cache. */
    private fun pruneArtworkCache(dir: File) {
        dir
            .listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_CACHED_COVERS)
            ?.forEach { it.delete() }
    }

    /**
     * Reads the handful of extra fields Track Details shows but the full-library scan doesn't
     * bother with (see [ExtendedTrackMetadata]). Opens the file with MediaMetadataRetriever, so
     * this is only ever called for one track at a time when its details screen is opened, never
     * across the whole library.
     */
    suspend fun fetchExtendedMetadata(track: AudioTrack): ExtendedTrackMetadata =
        withContext(Dispatchers.IO) {
            var genre: String? = null
            var recordingDate: String? = null
            var filePath: String? = null
            var albumArtist: String? = null
            var bitrateKbps = 0
            var sampleRateHz = 0

            val uri = track.contentUri
            if (uri != null) {
                val retriever = MediaMetadataRetriever()
                try {
                    mediaAccess("Read extended audio metadata") {
                        retriever.setDataSource(context, uri)
                        genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                        recordingDate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                        albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                        val brStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        bitrateKbps = (brStr?.toIntOrNull() ?: 0) / BITS_PER_KILOBIT
                        sampleRateHz = readSampleRate(context, uri, retriever)
                    }
                } finally {
                    val _ = runCatching { retriever.release() }
                }

                filePath = context.resolveFilePath(uri)
            }

            ExtendedTrackMetadata(
                genre = genre,
                recordingDate = recordingDate,
                filePath = filePath,
                albumArtist = albumArtist,
                bitrateKbps = bitrateKbps,
                sampleRateHz = sampleRateHz,
            )
        }

    /**
     * Derives a stable 64-bit id for an externally opened file from its URI.
     * Uses FNV-1a over the full URI string (far larger id space than Uri.hashCode's
     * 32 bits) and steers clear of the reserved -101..-103 range used by demo tracks.
     */
    private fun stableIdFor(uri: Uri): Long {
        var hash = FNV_OFFSET_BASIS
        for (b in uri.toString().toByteArray(Charsets.UTF_8)) {
            hash = hash xor (b.toLong() and UNSIGNED_BYTE_MASK)
            hash *= FNV_PRIME
        }
        return if (hash in DEMO_TRACK_ID_RANGE) hash - RESERVED_ID_SHIFT else hash
    }

    private class OpenableInfo(
        val displayName: String?,
        val sizeBytes: Long?,
    )

    /** The provider's display name and size for [uri], from a single query. Best effort: either may be unknown. */
    private fun queryOpenableInfo(uri: Uri): OpenableInfo {
        mediaAccess("Read external file display name and size") {
            context.contentResolver
                .query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        return OpenableInfo(
                            displayName = if (nameIndex != -1) cursor.getString(nameIndex) else null,
                            sizeBytes =
                                if (sizeIndex != -1 &&
                                    !cursor.isNull(sizeIndex)
                                ) {
                                    cursor.getLong(sizeIndex)
                                } else {
                                    null
                                },
                        )
                    }
                }
        }
        return OpenableInfo(null, null)
    }
}

private const val MAX_CACHED_COVERS = 50
private const val BITS_PER_KILOBIT = 1_000
private const val FNV_OFFSET_BASIS = -3750763034362895579L
private const val FNV_PRIME = 1099511628211L
private const val UNSIGNED_BYTE_MASK = 0xFFL
private val DEMO_TRACK_ID_RANGE = -103L..-101L
private const val RESERVED_ID_SHIFT = 1_000L
