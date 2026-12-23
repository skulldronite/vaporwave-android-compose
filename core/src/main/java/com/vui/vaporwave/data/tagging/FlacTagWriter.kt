package com.vui.vaporwave.data.tagging

import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/**
 * Rewrites a FLAC file's VORBIS_COMMENT block (and, if new artwork is provided, its PICTURE
 * block). STREAMINFO and any other metadata blocks are preserved byte-for-byte, and the audio
 * frames after the metadata block chain are copied through untouched -- FLAC's block structure is
 * fully self-delimited, so this never needs to know anything about the audio data itself.
 * Comments this editor has no field for (comment, composer, lyrics, ReplayGain, ...) and the
 * existing cover art are kept; the art is only replaced when new artwork is supplied.
 */
object FlacTagWriter {
    private const val MAGIC = "fLaC"
    private const val BLOCK_HEADER_SIZE = 4
    private const val LAST_BLOCK_FLAG = 0x80
    private const val BLOCK_TYPE_MASK = 0x7F
    private const val MAX_BLOCK_SIZE = 0xFF_FFFF
    private const val PICTURE_OVERHEAD_ALLOWANCE = 64
    private const val FRONT_COVER_TYPE = 3
    private const val RGB_COLOR_DEPTH = 24

    private class Blocks(
        val audioStart: Int,
        val streamInfo: ByteArray,
        val comment: ByteArray?,
        val pictures: List<ByteArray>,
        val kept: List<ByteArray>,
    )

    private const val TYPE_VORBIS_COMMENT = 4
    private const val TYPE_PICTURE = 6

    fun rewrite(
        original: ByteArray,
        fields: MetadataFields,
    ): ByteArray {
        // Some taggers put an ID3v2 tag in front of the FLAC stream; it is kept and the stream edited after it.
        val prefixLength = Id3Reader.tagLength(original) ?: 0
        require(
            original.size >= prefixLength + MAGIC.length &&
                String(original, prefixLength, MAGIC.length, Charsets.US_ASCII) == MAGIC,
        ) {
            "Not a FLAC file"
        }

        val blocks = readBlocks(original, prefixLength)
        val vorbisBody = VorbisComments.build(fields, blocks.comment)
        val newVorbisComment = blockHeader(TYPE_VORBIS_COMMENT, vorbisBody.size) + vorbisBody
        // New art replaces every existing picture; without it the old ones stay.
        val pictures = fields.artworkJpeg?.let { listOf(buildPictureBlock(it)) } ?: blocks.pictures

        val allBlocks = mutableListOf(blocks.streamInfo)
        allBlocks.addAll(blocks.kept)
        allBlocks.add(newVorbisComment)
        allBlocks.addAll(pictures)
        // Only the true last block carries the "last" flag.
        allBlocks.forEachIndexed { index, block ->
            // All blocks own their byte arrays; changing the flag does not mutate the source file.
            val lastFlag = if (index == allBlocks.lastIndex) LAST_BLOCK_FLAG else 0
            block[0] = ((block[0].toInt() and BLOCK_TYPE_MASK) or lastFlag).toByte()
        }

        val resultSize =
            prefixLength.toLong() + MAGIC.length + allBlocks.sumOf { it.size.toLong() } +
                (original.size - blocks.audioStart)
        require(resultSize <= Int.MAX_VALUE) { "Edited FLAC file is too large" }
        val result = ByteArray(resultSize.toInt())
        original.copyInto(result, 0, 0, prefixLength)
        MAGIC.toByteArray(Charsets.US_ASCII).copyInto(result, prefixLength)
        var position = prefixLength + MAGIC.length
        for (block in allBlocks) {
            block.copyInto(result, position)
            position += block.size
        }
        original.copyInto(result, position, blocks.audioStart, original.size)
        return result
    }

    private fun readBlocks(
        original: ByteArray,
        prefixLength: Int,
    ): Blocks {
        var offset = prefixLength + MAGIC.length
        // Full blocks (header + data), excluding Vorbis comments and pictures.
        val keptBlocks = mutableListOf<ByteArray>()
        val existingPictures = mutableListOf<ByteArray>()
        var existingComment: ByteArray? = null // the block's data, without its header
        var streamInfoBlock: ByteArray? = null

        while (true) {
            require(offset <= original.size - BLOCK_HEADER_SIZE) { "Truncated FLAC metadata header" }
            val headerByte = original[offset].toInt()
            val isLast = (headerByte and LAST_BLOCK_FLAG) != 0
            val type = headerByte and BLOCK_TYPE_MASK
            val length = ByteIo.readBe24(original, offset + 1)
            val blockStart = offset
            val dataStart = offset + BLOCK_HEADER_SIZE
            require(length <= original.size - dataStart) { "Corrupt FLAC metadata block" }
            val blockEnd = dataStart + length

            val fullBlock = original.copyOfRange(blockStart, blockEnd)
            when (type) {
                // STREAMINFO, always kept, always first
                0 -> streamInfoBlock = fullBlock

                // PADDING -- dropped, no need to preserve wasted space
                1 -> Unit

                TYPE_VORBIS_COMMENT -> existingComment = original.copyOfRange(dataStart, blockEnd)

                TYPE_PICTURE -> existingPictures.add(fullBlock)

                else -> keptBlocks.add(fullBlock)
            }

            offset = blockEnd
            if (isLast) {
                return Blocks(
                    offset,
                    checkNotNull(streamInfoBlock) { "Missing STREAMINFO block" },
                    existingComment,
                    existingPictures,
                    keptBlocks,
                )
            }
        }
    }

    private fun buildPictureBlock(jpeg: ByteArray): ByteArray {
        // A block's length field is 3 bytes (about 16 MB): refuse rather than write a file that cannot be framed.
        require(jpeg.size <= MAX_BLOCK_SIZE - PICTURE_OVERHEAD_ALLOWANCE) {
            "Artwork is too large to embed in a FLAC file"
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
        val width = bounds.outWidth.coerceAtLeast(0)
        val height = bounds.outHeight.coerceAtLeast(0)

        val mime = "image/jpeg".toByteArray(Charsets.US_ASCII)
        val body = ByteArrayOutputStream()
        ByteIo.writeBe32(body, FRONT_COVER_TYPE) // picture type: front cover
        ByteIo.writeBe32(body, mime.size)
        body.write(mime)
        ByteIo.writeBe32(body, 0) // description length
        ByteIo.writeBe32(body, width)
        ByteIo.writeBe32(body, height)
        ByteIo.writeBe32(body, RGB_COLOR_DEPTH) // color depth
        ByteIo.writeBe32(body, 0) // colors used (non-indexed)
        ByteIo.writeBe32(body, jpeg.size)
        body.write(jpeg)
        val bodyBytes = body.toByteArray()
        return blockHeader(TYPE_PICTURE, bodyBytes.size) + bodyBytes
    }

    private fun blockHeader(
        type: Int,
        length: Int,
    ): ByteArray {
        require(length in 0..MAX_BLOCK_SIZE) { "Metadata is too large for a FLAC block" }
        return byteArrayOf((type and BLOCK_TYPE_MASK).toByte()) + ByteIo.encodeBe24(length)
    }
}
