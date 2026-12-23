package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The v2.4 text encodings (UTF-8, UTF-16BE) turned into UTF-16 with a byte order mark for a v2.3 tag. */
class Id3TranscodeTest {
    // UTF-16 with a little-endian byte order mark, as the v2.3 tag is written.
    private fun utf16(text: String) = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)

    private val end16 = byteArrayOf(0, 0)

    @Test
    fun utf8TextBecomesUtf16AndSeveralValuesAreJoinedWithSlashes() {
        val body = byteArrayOf(3) + "A\u0000B".toByteArray()

        assertArrayEquals(byteArrayOf(1) + utf16("A/B"), Id3Transcode.toVersion23("TCOM", body))
    }

    @Test
    fun utf16BigEndianTextBecomesUtf16WithABom() {
        val body = byteArrayOf(2) + "h\u00e9llo".toByteArray(Charsets.UTF_16BE)

        assertArrayEquals(byteArrayOf(1) + utf16("h\u00e9llo"), Id3Transcode.toVersion23("TIT2", body))
    }

    @Test
    fun latin1AndPlainUtf16FramesAreLeftAlone() {
        val latin1 = byteArrayOf(0) + "plain".toByteArray()
        val utf16Body = byteArrayOf(1) + utf16("plain")

        assertSame(latin1, Id3Transcode.toVersion23("TIT2", latin1))
        assertSame(utf16Body, Id3Transcode.toVersion23("TIT2", utf16Body))
    }

    @Test
    fun aUserTextFrameKeepsItsDescriptionAndValue() {
        val body = byteArrayOf(3) + "desc\u0000value".toByteArray()

        assertArrayEquals(
            byteArrayOf(1) + utf16("desc") + end16 + utf16("value"),
            Id3Transcode.toVersion23("TXXX", body),
        )
    }

    @Test
    fun aCommentKeepsItsLanguage() {
        val body = byteArrayOf(3) + "eng".toByteArray() + "short\u0000long text".toByteArray()

        assertArrayEquals(
            byteArrayOf(1) + "eng".toByteArray() + utf16("short") + end16 + utf16("long text"),
            Id3Transcode.toVersion23("COMM", body),
        )
    }

    @Test
    fun lyricsInUtf16BigEndianAreConverted() {
        val body =
            byteArrayOf(2) + "eng".toByteArray() + "d".toByteArray(Charsets.UTF_16BE) + end16 +
                "lyrics".toByteArray(Charsets.UTF_16BE)

        assertArrayEquals(
            byteArrayOf(1) + "eng".toByteArray() + utf16("d") + end16 + utf16("lyrics"),
            Id3Transcode.toVersion23("USLT", body),
        )
    }

    @Test
    fun aPictureKeepsItsMimeTypeTypeAndImage() {
        val image = byteArrayOf(9, 8, 7)
        val utf8 =
            byteArrayOf(3) + "image/png".toByteArray() + byteArrayOf(0, 3) + "cover".toByteArray() + byteArrayOf(0) +
                image
        val utf16be =
            byteArrayOf(2) + "image/jpeg".toByteArray() + byteArrayOf(0, 3) + "\u00e9".toByteArray(Charsets.UTF_16BE) +
                end16 +
                image

        assertArrayEquals(
            byteArrayOf(1) + "image/png".toByteArray() + byteArrayOf(0, 3) + utf16("cover") + end16 + image,
            Id3Transcode.toVersion23("APIC", utf8),
        )
        assertArrayEquals(
            byteArrayOf(1) + "image/jpeg".toByteArray() + byteArrayOf(0, 3) + utf16("\u00e9") + end16 + image,
            Id3Transcode.toVersion23("APIC", utf16be),
        )
    }

    @Test
    fun aFrameTooShortToConvertIsDropped() {
        assertNull(Id3Transcode.toVersion23("COMM", byteArrayOf(3, 'e'.code.toByte(), 'n'.code.toByte())))
        assertNull(Id3Transcode.toVersion23("APIC", byteArrayOf(3) + "image".toByteArray()))
    }

    @Test
    fun framesThatAreNotTextAreLeftAloneWhateverTheirFirstByte() {
        val body = byteArrayOf(3, 1, 2, 3)

        assertSame(body, Id3Transcode.toVersion23("PRIV", body))
        val empty = ByteArray(0)
        assertSame(empty, Id3Transcode.toVersion23("TIT2", empty))
    }

    @Test
    fun utf16BigEndianCommentAndUserTextKeepTheirParts() {
        val comm =
            byteArrayOf(2) + "eng".toByteArray() + "s".toByteArray(Charsets.UTF_16BE) + end16 +
                "l".toByteArray(Charsets.UTF_16BE)
        val txxx = byteArrayOf(2) + "d".toByteArray(Charsets.UTF_16BE) + end16 + "v".toByteArray(Charsets.UTF_16BE)

        assertArrayEquals(
            byteArrayOf(1) + "eng".toByteArray() + utf16("s") + end16 + utf16("l"),
            Id3Transcode.toVersion23("COMM", comm),
        )
        assertArrayEquals(byteArrayOf(1) + utf16("d") + end16 + utf16("v"), Id3Transcode.toVersion23("TXXX", txxx))
    }

    @Test
    fun emptyValuesAreDroppedWhenSeveralAreJoined() {
        val body = byteArrayOf(3) + "A\u0000\u0000B\u0000".toByteArray()

        assertArrayEquals(byteArrayOf(1) + utf16("A/B"), Id3Transcode.toVersion23("TPE1", body))
    }

    @Test
    fun aPictureWithoutADescriptionKeepsItsImage() {
        val image = byteArrayOf(5, 6)
        val body = byteArrayOf(3) + "image/png".toByteArray() + byteArrayOf(0, 3, 0) + image

        assertArrayEquals(
            byteArrayOf(1) + "image/png".toByteArray() + byteArrayOf(0, 3) + utf16("") + end16 + image,
            Id3Transcode.toVersion23("APIC", body),
        )
    }

    @Test
    fun anUnknownEncodingByteIsLeftAlone() {
        val body = byteArrayOf(9, 1, 2, 3)

        assertSame(body, Id3Transcode.toVersion23("TIT2", body))
    }
}
