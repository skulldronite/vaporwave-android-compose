package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/** What Mp3TagWriter keeps from tags that are not plain ID3v2.3: unsynchronised, extended, v2.4 and v2.2. */
class Mp3TagCarryOverTest {
    private val audio = ByteArray(16) { (0xE0 + it).toByte() }
    private val cover = byteArrayOf(1, 2, 3)
    private val apicBody = byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) + cover

    private fun synchsafe(size: Int) =
        byteArrayOf(
            ((size ushr 21) and 0x7F).toByte(),
            ((size ushr 14) and 0x7F).toByte(),
            ((size ushr 7) and 0x7F).toByte(),
            (size and 0x7F).toByte(),
        )

    private fun be32(n: Int) = byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())

    private fun frame23(
        id: String,
        body: ByteArray,
    ) = id.toByteArray() + be32(body.size) + byteArrayOf(0, 0) + body

    private fun frame24(
        id: String,
        body: ByteArray,
    ) = id.toByteArray() + synchsafe(body.size) + byteArrayOf(0, 0) + body

    private fun frame22(
        id: String,
        body: ByteArray,
    ) = id.toByteArray() + byteArrayOf((body.size ushr 16).toByte(), (body.size ushr 8).toByte(), body.size.toByte()) +
        body

    private fun tag(
        version: Int,
        flags: Int,
        content: ByteArray,
    ) = "ID3".toByteArray() + byteArrayOf(version.toByte(), 0, flags.toByte()) + synchsafe(content.size) + content +
        audio

    private fun framesOf(bytes: ByteArray): Map<String, ByteArray> {
        val tagEnd =
            10 +
                (
                    ((bytes[6].toInt() and 0x7F) shl 21) or ((bytes[7].toInt() and 0x7F) shl 14) or
                        ((bytes[8].toInt() and 0x7F) shl 7) or
                        (bytes[9].toInt() and 0x7F)
                )
        val result = linkedMapOf<String, ByteArray>()
        var pos = 10
        while (pos + 10 <= tagEnd) {
            val size = ByteIo.readBe32(bytes, pos + 4)
            result[String(bytes, pos, 4, Charsets.US_ASCII)] = bytes.copyOfRange(pos + 10, pos + 10 + size)
            pos += 10 + size
        }
        return result
    }

    private fun unsynchronise(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        bytes.forEachIndexed { i, b ->
            out.write(b.toInt())
            val next = bytes.getOrNull(i + 1)?.toInt()?.and(0xFF)
            val needsEscape = next == null || next == 0 || next >= 0xE0
            if (b == 0xFF.toByte() && needsEscape) out.write(0)
        }
        return out.toByteArray()
    }

    @Test
    fun `an unsynchronised v2_3 tag keeps its cover art`() {
        val withFf =
            byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) +
                byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 9)
        val content =
            unsynchronise(frame23("TCOM", byteArrayOf(0) + "Composer".toByteArray()) + frame23("APIC", withFf))
        val result = Mp3TagWriter.rewrite(tag(3, 0x80, content), testFields())

        assertArrayEquals(withFf, framesOf(result).getValue("APIC"))
        assertTrue("TCOM" in framesOf(result))
    }

    @Test
    fun `a v2_3 tag with an extended header keeps its frames`() {
        val extended = be32(6) + byteArrayOf(0, 0) + be32(0)
        val content = extended + frame23("APIC", apicBody)
        val result = Mp3TagWriter.rewrite(tag(3, 0x40, content), testFields())

        assertArrayEquals(apicBody, framesOf(result).getValue("APIC"))
    }

    @Test
    fun `a v2_2 tag keeps its lyrics and cover art under their v2_3 ids`() {
        val lyrics = byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "la la".toByteArray()
        val picture = byteArrayOf(0) + "JPG".toByteArray() + byteArrayOf(3, 0) + cover
        val content = frame22("USL", lyrics) + frame22("PIC", picture)
        val result = framesOf(Mp3TagWriter.rewrite(tag(2, 0, content), testFields()))

        assertArrayEquals(lyrics, result.getValue("USLT"))
        val apic = result.getValue("APIC")
        assertEquals("image/jpeg", String(apic, 1, 10))
        assertArrayEquals(cover, apic.takeLast(3).toByteArray())
    }

    @Test
    fun `a v2_4 UTF-8 comment is converted to UTF-16 for the v2_3 tag`() {
        val comment = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + "héllo".toByteArray(Charsets.UTF_8)
        val result = framesOf(Mp3TagWriter.rewrite(tag(4, 0, frame24("COMM", comment)), testFields()))
        val body = result.getValue("COMM")

        assertEquals(1, body[0].toInt())
        val text = String(body, body.size - 10, 10, Charsets.UTF_16LE)
        assertEquals("héllo", text)
    }

    @Test
    fun `v2_4 UTF-16BE text with several values is joined with slashes`() {
        val text = ("A".toByteArray(Charsets.UTF_16BE) + byteArrayOf(0, 0) + "B".toByteArray(Charsets.UTF_16BE))
        val result = framesOf(Mp3TagWriter.rewrite(tag(4, 0, frame24("TCOM", byteArrayOf(2) + text)), testFields()))
        val body = result.getValue("TCOM")

        assertEquals("A/B", String(body, 3, body.size - 3, Charsets.UTF_16LE))
    }

    @Test
    fun `a v2_4 frame with the unsynchronisation flag is decoded`() {
        val picture =
            byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) +
                byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 9)
        val synced = unsynchronise(picture)
        val frame = "APIC".toByteArray() + synchsafe(synced.size) + byteArrayOf(0, 0x02) + synced
        val result = Mp3TagWriter.rewrite(tag(4, 0, frame), testFields())

        assertArrayEquals(picture, framesOf(result).getValue("APIC"))
    }

    @Test
    fun `the audio after the tag is copied through unchanged`() {
        val result = Mp3TagWriter.rewrite(tag(3, 0, frame23("APIC", apicBody)), testFields())

        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }

    @Test
    fun a_v2_4_frame_with_a_data_length_indicator_keeps_its_data() {
        val frame =
            "APIC".toByteArray() + synchsafe(4 + apicBody.size) + byteArrayOf(0, 0x01) + synchsafe(apicBody.size) +
                apicBody
        val result = Mp3TagWriter.rewrite(tag(4, 0, frame), testFields())

        assertArrayEquals(apicBody, framesOf(result).getValue("APIC"))
    }

    @Test
    fun a_v2_4_frame_with_both_unsynchronisation_and_a_length_indicator_is_decoded() {
        val picture =
            byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) +
                byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 9)
        val synced = synchsafe(picture.size) + unsynchronise(picture)
        val frame = "APIC".toByteArray() + synchsafe(synced.size) + byteArrayOf(0, 0x03) + synced
        val result = Mp3TagWriter.rewrite(tag(4, 0, frame), testFields())

        assertArrayEquals(picture, framesOf(result).getValue("APIC"))
    }

    @Test
    fun a_compressed_frame_is_left_behind_but_the_others_stay() {
        val compressed = "APIC".toByteArray() + be32(apicBody.size) + byteArrayOf(0, 0x80.toByte()) + apicBody
        val content = frame23("TCOM", byteArrayOf(0) + "Composer".toByteArray()) + compressed
        val result = framesOf(Mp3TagWriter.rewrite(tag(3, 0, content), testFields()))

        assertTrue("TCOM" in result)
        assertTrue("APIC" !in result)
    }

    @Test
    fun a_v2_4_footer_is_not_mistaken_for_audio() {
        val content = frame24("APIC", apicBody)
        val footer = "3DI".toByteArray() + byteArrayOf(4, 0, 0x10) + synchsafe(content.size)
        val source = "ID3".toByteArray() + byteArrayOf(4, 0, 0x10) + synchsafe(content.size) + content + footer + audio
        val result = Mp3TagWriter.rewrite(source, testFields())

        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
        assertArrayEquals(apicBody, framesOf(result).getValue("APIC"))
    }

    @Test
    fun a_v2_4_extended_header_is_skipped() {
        val extended = synchsafe(6) + byteArrayOf(1, 0)
        val result = Mp3TagWriter.rewrite(tag(4, 0x40, extended + frame24("APIC", apicBody)), testFields())

        assertArrayEquals(apicBody, framesOf(result).getValue("APIC"))
    }

    @Test
    fun a_frame_whose_size_runs_past_the_tag_ends_the_reading_without_losing_earlier_frames() {
        val broken = "TPUB".toByteArray() + be32(9999) + byteArrayOf(0, 0) + byteArrayOf(0, 65)
        val content = frame23("TCOM", byteArrayOf(0) + "Composer".toByteArray()) + broken
        val result = Mp3TagWriter.rewrite(tag(3, 0, content), testFields())

        assertTrue("TCOM" in framesOf(result))
        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }
}
