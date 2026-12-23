package com.vui.vaporwave.data.lyrics

import com.vui.vaporwave.data.tagging.ByteIo
import com.vui.vaporwave.data.tagging.Id3Reader
import com.vui.vaporwave.data.tagging.Mp4Boxes
import com.vui.vaporwave.model.BADGE_FLAC
import com.vui.vaporwave.model.BADGE_M4A
import com.vui.vaporwave.model.BADGE_MP3

/**
 * Reads unsynced lyrics embedded in a track's own tags, dispatching by format the same way
 * [com.vui.vaporwave.data.tagging.AudioTagWriter] dispatches its writers. WAV and other formats
 * that essentially never carry lyrics in practice are left unhandled (return null) rather than
 * given a reader nothing would ever populate.
 *
 * Each format finds its tag by walking headers with seeks, so only the tag itself is ever read --
 * not the audio, and not a fixed-size prefix of the file. This runs on every track change.
 */
object EmbeddedLyricsReader {
    // No real lyrics tag is bigger than this; a larger length in a header means a corrupt file.
    internal const val MAX_TAG_BYTES = 16 * 1024 * 1024
    private const val ID3_HEADER_BYTES = 10
    private const val FLAC_VORBIS_COMMENT = 4
    private const val FLAC_HEADER_BYTES = 4
    private const val FLAC_LAST_BLOCK = 0x80
    private const val FLAC_TYPE_MASK = 0x7F

    // A real file has a handful of metadata blocks; a corrupt one could chain thousands of empty ones.
    private const val MAX_FLAC_BLOCKS = 1_000

    internal fun read(
        source: LyricsSource,
        formatBadge: String,
    ): String? =
        when (formatBadge) {
            BADGE_MP3 -> Mp3LyricsReader.read(source)
            BADGE_FLAC -> readFlac(source)
            BADGE_M4A -> readMp4(source)
            else -> null
        }

    private class FlacBlock(
        val type: Int,
        val isLast: Boolean,
        val length: Int,
        val bodyStart: Long,
    )

    private class TopBox(
        val type: String,
        val start: Long,
        val size: Long,
    )

    private fun LyricsSource.readExact(
        position: Long,
        length: Int,
    ): ByteArray? = read(position, length)?.takeIf { it.size == length }

    private fun readFlac(source: LyricsSource): String? {
        // Some taggers put an ID3v2 tag in front of the FLAC stream; the stream starts after it.
        val start = (source.read(0, ID3_HEADER_BYTES)?.let { Id3Reader.tagLength(it) } ?: 0).toLong()
        val magic = source.readExact(start, FLAC_HEADER_BYTES)
        val comment =
            magic
                ?.takeIf { String(it, Charsets.US_ASCII) == "fLaC" }
                ?.let { findVorbisComment(source, start + FLAC_HEADER_BYTES) }
        return comment?.let { FlacLyricsReader.readVorbisComment(it) }
    }

    private fun findVorbisComment(
        source: LyricsSource,
        first: Long,
    ): ByteArray? =
        generateSequence(readFlacBlock(source, first)) { block ->
            if (block.isLast) null else readFlacBlock(source, block.bodyStart + block.length)
        }.take(MAX_FLAC_BLOCKS)
            .firstOrNull { it.type == FLAC_VORBIS_COMMENT }
            ?.let { source.readExact(it.bodyStart, it.length) }

    private fun readFlacBlock(
        source: LyricsSource,
        position: Long,
    ): FlacBlock? =
        source.readExact(position, FLAC_HEADER_BYTES)?.let { header ->
            val headerByte = header[0].toInt()
            FlacBlock(
                type = headerByte and FLAC_TYPE_MASK,
                isLast = (headerByte and FLAC_LAST_BLOCK) != 0,
                length = ByteIo.readBe24(header, 1),
                bodyStart = position + FLAC_HEADER_BYTES,
            )
        }

    private fun readMp4(source: LyricsSource): String? =
        generateSequence(readTopBox(source, 0L)) { readTopBox(source, it.start + it.size) }
            .firstOrNull { it.type == "moov" }
            ?.takeIf { it.size <= MAX_TAG_BYTES }
            ?.let { source.read(it.start, it.size.toInt()) }
            ?.let { Mp4LyricsReader.read(it) }

    /** The box starting at [position], or null if there is none that fits inside the file. */
    private fun readTopBox(
        source: LyricsSource,
        position: Long,
    ): TopBox? {
        val remaining = source.size - position
        val header =
            if (remaining >= Mp4Boxes.HEADER_BYTES) {
                source.read(position, Mp4Boxes.EXTENDED_HEADER_BYTES)?.takeIf { it.size >= Mp4Boxes.HEADER_BYTES }
            } else {
                null
            }
        return header?.let { bytes ->
            boxSize(bytes, remaining)
                ?.takeIf { it >= Mp4Boxes.HEADER_BYTES && it <= remaining }
                ?.let {
                    TopBox(String(bytes, Mp4Boxes.TYPE_BYTES, Mp4Boxes.TYPE_BYTES, Charsets.ISO_8859_1), position, it)
                }
        }
    }

    private fun boxSize(
        header: ByteArray,
        remaining: Long,
    ): Long? =
        when (val declared = ByteIo.readBe32(header, 0).toLong() and Mp4Boxes.UNSIGNED_INT_MASK) {
            1L -> {
                header
                    .takeIf { it.size >= Mp4Boxes.EXTENDED_HEADER_BYTES }
                    ?.let { ByteIo.readBe64(it, Mp4Boxes.HEADER_BYTES) }
            }

            0L -> {
                remaining
            }

            else -> {
                declared
            }
        }
}
