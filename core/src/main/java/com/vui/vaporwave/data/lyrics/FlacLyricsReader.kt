package com.vui.vaporwave.data.lyrics

import com.vui.vaporwave.data.tagging.ByteIo

/**
 * Reads the `LYRICS` (or `UNSYNCEDLYRICS`) Vorbis comment field from the body of a FLAC file's
 * VORBIS_COMMENT metadata block. Locating that block in the file is [EmbeddedLyricsReader]'s job.
 * Every length in the block is checked against the block's own size, so a corrupt file yields
 * null rather than an out-of-bounds read.
 */
object FlacLyricsReader {
    fun readVorbisComment(body: ByteArray): String? {
        val vendorLength = body.takeIf { it.size >= 2 * Int.SIZE_BYTES }?.let { ByteIo.readLe32(it, 0) }
        return vendorLength
            ?.takeIf { it >= 0 && it <= body.size - 2 * Int.SIZE_BYTES }
            ?.let { firstLyrics(body, Int.SIZE_BYTES + it) }
    }

    private fun firstLyrics(
        body: ByteArray,
        countPosition: Int,
    ): String? {
        val count = ByteIo.readLe32(body, countPosition)
        var pos = countPosition + Int.SIZE_BYTES
        var index = 0
        var lyrics: String? = null
        while (index < count && lyrics == null && body.size - pos >= Int.SIZE_BYTES) {
            val length = ByteIo.readLe32(body, pos)
            pos += Int.SIZE_BYTES
            if (length < 0 || length > body.size - pos) break
            lyrics = lyricValue(String(body, pos, length, Charsets.UTF_8))
            pos += length
            index++
        }
        return lyrics
    }

    private fun lyricValue(comment: String): String? {
        val separator = comment.indexOf('=')
        if (separator <= 0) return null
        val key = comment.substring(0, separator)
        return if (key.equals("LYRICS", ignoreCase = true) || key.equals("UNSYNCEDLYRICS", ignoreCase = true)) {
            comment.substring(separator + 1).trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }
}
