package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Locale

class MetadataBoundsTest {
    @Test
    fun anOverflowingId3FrameLengthIsRejected() {
        val frame =
            "TIT2".toByteArray(Charsets.US_ASCII) +
                byteArrayOf(0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0, 0)
        val tag = "ID3".toByteArray(Charsets.US_ASCII) + byteArrayOf(3, 0, 0, 0, 0, 0, 10) + frame

        assertTrue(Id3Reader.read(tag).frames.isEmpty())
    }

    @Test
    fun anOverflowingVorbisVendorLengthUsesTheDefaultVendor() {
        val malformed = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x7F, 0, 0, 0, 0)

        assertArrayEquals(VorbisComments.build(testFields(), null), VorbisComments.build(testFields(), malformed))
    }

    @Test
    fun anOverflowingVorbisEntryLengthKeepsPreviouslyReadableComments() {
        val body =
            ByteArrayOutputStream()
                .apply {
                    ByteIo.writeLe32(this, 0)
                    ByteIo.writeLe32(this, 1)
                    ByteIo.writeLe32(this, Int.MAX_VALUE)
                }.toByteArray()
        val empty =
            ByteArrayOutputStream()
                .apply {
                    ByteIo.writeLe32(this, 0)
                    ByteIo.writeLe32(this, 0)
                }.toByteArray()

        assertArrayEquals(VorbisComments.build(testFields(), empty), VorbisComments.build(testFields(), body))
    }

    @Test
    fun vorbisKeysAreCaseInsensitiveInTurkishLocales() {
        val original = Locale.getDefault()
        val body =
            ByteArrayOutputStream()
                .apply {
                    ByteIo.writeLe32(this, 0)
                    ByteIo.writeLe32(this, 1)
                    val entry = "title=Old".toByteArray(Charsets.UTF_8)
                    ByteIo.writeLe32(this, entry.size)
                    write(entry)
                }.toByteArray()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val result = VorbisComments.build(testFields(title = "New"), body)

            assertTrue(!String(result, Charsets.UTF_8).contains("title=Old"))
        } finally {
            Locale.setDefault(original)
        }
    }
}
