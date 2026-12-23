package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream
import java.util.Locale

/**
 * Builds the body of a FLAC VORBIS_COMMENT block: the fields this editor owns, written from the
 * form, plus every other comment of the existing block (comment, composer, lyrics, ReplayGain...)
 * carried over untouched. An owned field the user left as it was keeps its existing entries as they
 * are, so multi-value tags and "n/N" track totals survive an edit that did not touch them.
 */
internal object VorbisComments {
    private const val DEFAULT_VENDOR = "Vaporwave"

    // Other spellings of a field the editor owns; they count as that field.
    private val ALIASES = mapOf("ALBUM ARTIST" to "ALBUMARTIST", "YEAR" to "DATE")
    private val OWNED_KEYS =
        listOf("TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "GENRE", "DATE", "TRACKNUMBER", "DISCNUMBER")
    private val NUMBERED_KEYS = setOf("TRACKNUMBER", "DISCNUMBER")

    private class Entry(
        val key: String,
        val value: String,
        val raw: ByteArray,
    )

    private class Existing(
        val vendor: ByteArray,
        val entries: List<Entry>,
    )

    fun build(
        fields: MetadataFields,
        existingBody: ByteArray?,
    ): ByteArray {
        val existing = read(existingBody)
        val newValues =
            mapOf(
                "TITLE" to fields.title,
                "ARTIST" to fields.artist,
                "ALBUM" to fields.album,
                "ALBUMARTIST" to fields.albumArtist,
                "GENRE" to fields.genre,
                "DATE" to fields.recordingDate,
                "TRACKNUMBER" to
                    fields.trackNumber
                        .takeIf { it > 0 }
                        ?.toString()
                        .orEmpty(),
                "DISCNUMBER" to
                    fields.discNumber
                        .takeIf { it > 0 }
                        ?.toString()
                        .orEmpty(),
            )

        val comments = mutableListOf<ByteArray>()
        for (key in OWNED_KEYS) {
            val value = newValues.getValue(key)
            val current = existing.entries.filter { it.key == key }
            if (value.isBlank()) {
                // A number with nothing to write keeps the file's own unless it was removed.
                val keep =
                    (key == "TRACKNUMBER" && !fields.clearTrackNumber) ||
                        (key == "DISCNUMBER" && !fields.clearDiscNumber)
                if (keep) current.forEach { comments.add(it.raw) }
                continue
            }
            if (current.isNotEmpty() && sameValue(key, current.first().value, value)) {
                current.forEach { comments.add(it.raw) }
            } else {
                comments.add("$key=$value".toByteArray(Charsets.UTF_8))
            }
        }
        existing.entries.filter { it.key !in OWNED_KEYS }.forEach { comments.add(it.raw) }

        val body = ByteArrayOutputStream()
        ByteIo.writeLe32(body, existing.vendor.size)
        body.write(existing.vendor)
        ByteIo.writeLe32(body, comments.size)
        for (comment in comments) {
            ByteIo.writeLe32(body, comment.size)
            body.write(comment)
        }
        return body.toByteArray()
    }

    private fun sameValue(
        key: String,
        existing: String,
        new: String,
    ): Boolean =
        if (key in
            NUMBERED_KEYS
        ) {
            existing.substringBefore('/').trim() == new
        } else {
            existing == new
        }

    /**
     * The vendor string and entries of an existing body; a malformed body yields what was readable before the damage.
     */
    private fun read(body: ByteArray?): Existing {
        val vendorLength = body?.takeIf { it.size >= 2 * Int.SIZE_BYTES }?.let { ByteIo.readLe32(it, 0) }
        return if (body != null && vendorLength != null && vendorLength in 0..body.size - 2 * Int.SIZE_BYTES) {
            parse(body, vendorLength)
        } else {
            Existing(DEFAULT_VENDOR.toByteArray(Charsets.UTF_8), emptyList())
        }
    }

    private fun parse(
        body: ByteArray,
        vendorLength: Int,
    ): Existing {
        val vendor = body.copyOfRange(Int.SIZE_BYTES, Int.SIZE_BYTES + vendorLength)
        var pos = Int.SIZE_BYTES + vendorLength
        val count = ByteIo.readLe32(body, pos)
        pos += Int.SIZE_BYTES
        val entries = mutableListOf<Entry>()
        while (entries.size < count && body.size - pos >= Int.SIZE_BYTES) {
            val length = ByteIo.readLe32(body, pos)
            pos += Int.SIZE_BYTES
            if (length < 0 || length > body.size - pos) break
            val raw = body.copyOfRange(pos, pos + length)
            pos += length
            val separator = raw.indexOf('='.code.toByte())
            val rawKey = if (separator > 0) String(raw, 0, separator, Charsets.US_ASCII).uppercase(Locale.ROOT) else ""
            val value = if (separator >= 0) String(raw, separator + 1, raw.size - separator - 1, Charsets.UTF_8) else ""
            entries.add(Entry(ALIASES[rawKey] ?: rawKey, value, raw))
        }
        return Existing(vendor, entries)
    }
}
