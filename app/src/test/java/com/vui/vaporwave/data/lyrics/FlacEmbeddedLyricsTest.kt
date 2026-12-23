package com.vui.vaporwave.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlacEmbeddedLyricsTest {
    private fun le32(n: Int) = byteArrayOf(n.toByte(), (n ushr 8).toByte(), (n ushr 16).toByte(), (n ushr 24).toByte())

    private fun flacBlock(
        type: Int,
        isLast: Boolean,
        data: ByteArray,
    ) = byteArrayOf(
        (type or if (isLast) 0x80 else 0).toByte(),
        (data.size ushr 16).toByte(),
        (data.size ushr 8).toByte(),
        data.size.toByte(),
    ) + data

    private fun vorbisComment(vararg entries: String): ByteArray {
        val vendor = "vendor".toByteArray()
        return entries.fold(le32(vendor.size) + vendor + le32(entries.size)) { all, entry ->
            all + le32(entry.toByteArray().size) + entry.toByteArray()
        }
    }

    private fun flac(vararg blocks: ByteArray) =
        "fLaC".toByteArray() + blocks.fold(ByteArray(0)) { all, block -> all + block } + ByteArray(32)

    @Test
    fun flac_findsTheLyricsFieldPastOtherBlocks() {
        val file =
            flac(
                flacBlock(0, false, ByteArray(34)),
                flacBlock(6, false, ByteArray(100)),
                flacBlock(4, true, vorbisComment("TITLE=x", "lyrics=sing along")),
            )
        assertEquals("sing along", readLyrics(file, "FLAC"))
    }

    @Test
    fun flac_findsLyricsInAFileWithAnId3TagInFront() {
        val id3 = "ID3".toByteArray() + byteArrayOf(3, 0, 0) + synchsafe(10) + ByteArray(10)
        val file =
            id3 +
                flac(
                    flacBlock(0, false, ByteArray(34)),
                    flacBlock(4, true, vorbisComment("LYRICS=with a prefix")),
                )
        assertEquals("with a prefix", readLyrics(file, "FLAC"))
    }

    @Test
    fun flac_aCorruptVendorLengthReadsAsNoLyricsInsteadOfThrowing() {
        val corrupt = le32(Int.MAX_VALUE) + ByteArray(20)
        val file = flac(flacBlock(0, false, ByteArray(34)), flacBlock(4, true, corrupt))
        assertNull(readLyrics(file, "FLAC"))
    }

    @Test
    fun flac_aCommentLongerThanTheBlockReadsAsNoLyrics() {
        val body = le32(0) + le32(1) + le32(5_000) + "LYRICS=short".toByteArray()
        val file = flac(flacBlock(0, false, ByteArray(34)), flacBlock(4, true, body))
        assertNull(readLyrics(file, "FLAC"))
    }

    @Test
    fun flac_aFileWithAbsurdlyManyMetadataBlocksReadsAsNoLyrics() {
        val padding = (1..1_100).map { flacBlock(1, false, ByteArray(0)) }.toTypedArray()
        val file =
            flac(flacBlock(0, false, ByteArray(34)), *padding, flacBlock(4, true, vorbisComment("lyrics=too far in")))

        assertNull(readLyrics(file, "FLAC"))
    }
}
