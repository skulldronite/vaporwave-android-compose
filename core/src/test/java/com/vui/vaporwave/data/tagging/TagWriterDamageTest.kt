package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TagWriterDamageTest {
    private fun be32(n: Int) = byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())

    private fun box(
        type: String,
        content: ByteArray,
    ) = Mp4Boxes.build(type, content)

    private fun stco(
        entries: Int,
        offset: Int,
    ) = box("stco", be32(0) + be32(entries) + be32(offset))

    private fun sampleTable(stco: ByteArray) = box("trak", box("mdia", box("minf", box("stbl", stco))))

    /** A moov written with the 64-bit header form, followed by the media data its one chunk offset points at. */
    private fun longMoovFile(chunkOffset: Int): ByteArray {
        val content = sampleTable(stco(1, chunkOffset))
        val size = Mp4Boxes.EXTENDED_HEADER_BYTES + content.size
        val moov = be32(1) + "moov".toByteArray() + be32(0) + be32(size) + content
        return moov + box("mdat", ByteArray(10))
    }

    @Test
    fun `chunk offsets follow the media when moov had a long header`() {
        val mdatContent = longMoovFile(0).size - 10
        val result = Mp4TagWriter.rewrite(longMoovFile(mdatContent), testFields())

        val mdat = Mp4Boxes.parse(result, 0, result.size).first { it.type == "mdat" }
        val offsetAt = String(result, Charsets.ISO_8859_1).indexOf("stco") + 12
        assertEquals(mdat.contentStart, ByteIo.readBe32(result, offsetAt))
    }

    @Test
    fun `a sample table claiming more entries than it holds is refused`() {
        val file = box("moov", sampleTable(stco(1_000, 0))) + box("mdat", ByteArray(10))

        assertThrows(IllegalStateException::class.java) { Mp4TagWriter.rewrite(file, testFields()) }
    }

    @Test
    fun `tags that cannot all be read are not rebuilt`() {
        val broken = be32(500) + "xxxx".toByteArray() + ByteArray(4)
        val file = box("moov", box("udta", broken))

        assertThrows(IllegalStateException::class.java) { Mp4TagWriter.rewrite(file, testFields()) }
    }

    @Test
    fun `an ID3 tag of an unknown version is not overwritten`() {
        val file = "ID3".toByteArray() + byteArrayOf(9, 0, 0, 0, 0, 0, 4) + ByteArray(32)

        assertThrows(IllegalArgumentException::class.java) { Mp3TagWriter.rewrite(file, testFields()) }
    }
}
