package com.vui.vaporwave.data.lyrics

import com.vui.vaporwave.data.tagging.Mp4Box
import com.vui.vaporwave.data.tagging.Mp4Boxes

/**
 * Reads the `moov/udta/meta/ilst/©lyr` atom from an M4A/MP4 `moov` box -- the iTunes-style unsynced
 * lyrics tag. [bytes] starts at the `moov` box itself; [EmbeddedLyricsReader] seeks to it. A
 * read-only walk (unlike [com.vui.vaporwave.data.tagging.Mp4TagWriter], nothing here has to patch
 * sample-table offsets), sharing the writer's box parser so the two agree on box types.
 */
object Mp4LyricsReader {
    private const val LYRICS_BOX = "©lyr"

    // 'meta' is a FullBox: 4 bytes of version/flags precede its children.
    private const val FULL_BOX_BYTES = 4

    // 'data' item: 4 bytes type, 4 bytes locale, then the payload.
    private const val DATA_PREFIX_BYTES = 8

    fun read(bytes: ByteArray): String? = lyricsData(bytes)?.let { payload(bytes, it) }

    private fun lyricsData(bytes: ByteArray): Mp4Box? =
        child(bytes, 0, bytes.size, "moov")
            ?.let { inside(bytes, it, "udta") }
            ?.let { inside(bytes, it, "meta") }
            ?.let { meta ->
                val childrenStart = (meta.contentStart + FULL_BOX_BYTES).coerceAtMost(meta.contentEnd)
                child(bytes, childrenStart, meta.contentEnd, "ilst")
            }?.let { inside(bytes, it, LYRICS_BOX) }
            ?.let { inside(bytes, it, "data") }

    private fun payload(
        bytes: ByteArray,
        data: Mp4Box,
    ): String? {
        val start = data.contentStart + DATA_PREFIX_BYTES
        return if (start > data.contentEnd) {
            null
        } else {
            String(bytes, start, data.contentEnd - start, Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun inside(
        bytes: ByteArray,
        parent: Mp4Box,
        type: String,
    ): Mp4Box? = child(bytes, parent.contentStart, parent.contentEnd, type)

    private fun child(
        bytes: ByteArray,
        start: Int,
        end: Int,
        type: String,
    ): Mp4Box? = Mp4Boxes.parse(bytes, start, end).firstOrNull { it.type == type }
}
