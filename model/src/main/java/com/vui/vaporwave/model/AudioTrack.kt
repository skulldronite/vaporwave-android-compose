package com.vui.vaporwave.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Represents a playable audio track with metadata, artwork, and format specifications.
 * Supports any audio format compatible with AndroidX Media3 (MP3, FLAC, WAV, AAC, OGG, OPUS, M4A, etc.)
 *
 * Marked [Immutable] because every field is a val and never mutated after construction. Without it
 * the Compose compiler infers this class as unstable (android.net.Uri carries no stability info),
 * which costs skippability on every composable that takes a track.
 */
@Immutable
data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri? = null,
    val artworkUri: Uri? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    /** In hertz; 0 when unknown (the library scan does not read it). */
    val sampleRateHz: Int = 0,
    /** In bits; 0 when unknown (nothing reads it from the files yet). */
    val bitDepth: Int = 0,
    val bitrateKbps: Int = 0,
    val dateAddedMs: Long = 0L,
    /** 1-based position within its album, from file metadata. 0 means the tag was absent. */
    val trackNumber: Int = 0,
    /** Disc number for multi-disc albums, from file metadata. 0 for single-disc/untagged. */
    val discNumber: Int = 0,
    /** Release year from file metadata, straight from MediaStore's own YEAR column. 0 if untagged. */
    val year: Int = 0,
    /**
     * Genres this track belongs to, already cleaned/split (see [parseGenres]) -- never empty: an
     * untagged track carries just [UNKNOWN_GENRE]. A multi-genre tag like "Rock; Metal" yields
     * each part plus the combined string itself.
     */
    val genres: ImmutableList<String> = persistentListOf(UNKNOWN_GENRE),
    /** MediaStore's id for this track's album; 0 when it has none (a file opened from outside the library). */
    val albumId: Long = 0L,
    /** The album artist tag where MediaStore exposes it (Android 11+); blank otherwise. */
    val albumArtist: String = "",
) {
    /**
     * Which album this track belongs to. The title alone isn't enough ("Greatest Hits", "Live" and
     * "Unplugged" exist by many artists), so it is paired with the album artist when the file has
     * one -- which keeps a compilation tagged "Various Artists" together -- and otherwise with
     * MediaStore's own album id, which already separates same-titled albums it knows to be different.
     */
    val albumKey: String = if (albumArtist.isNotBlank()) "$album\u0000$albumArtist" else "$album\u0000#$albumId"

    /** The disc this track is on: an untagged track counts as disc 1. */
    val disc: Int get() = maxOf(discNumber, 1)

    /** Human readable format identifier (e.g. FLAC, MP3, WAV, OPUS, AAC, OGG). */
    val formatBadge: String = formatBadgeFor(mimeType, contentUri?.toString())

    /** Title, artist, album and format as [searchKey]s, so a search compares against one ready-made string. */
    val searchText: String =
        searchKey(
            """$title
$artist
$album
$formatBadge""",
        )

    /**
     * Technical audio quality string (e.g. "FLAC · 24-bit · 96 kHz" or "MP3 · 320 kbps"); unknown parts are left out.
     */
    val technicalDetails: String
        get() {
            val parts = mutableListOf(formatBadge)
            if (bitDepth > 16) parts.add("$bitDepth-bit")
            if (sampleRateHz > 0) parts.add(formatSampleRate(sampleRateHz))
            if (bitrateKbps > 0) {
                parts.add("$bitrateKbps kbps")
            } else if (formatBadge == BADGE_FLAC || formatBadge == BADGE_WAV) {
                parts.add("Lossless")
            }
            return parts.joinToString(" · ")
        }

    /** Duration in mm:ss or h:mm:ss. */
    val formattedDuration: String
        get() = formatDuration(durationMs)
}
