package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp3TagWriterTest {
    private val audio = ByteArray(32) { (0xE0 + it % 16).toByte() }

    private fun synchsafe(size: Int) =
        byteArrayOf(
            ((size ushr 21) and 0x7F).toByte(),
            ((size ushr 14) and 0x7F).toByte(),
            ((size ushr 7) and 0x7F).toByte(),
            (size and 0x7F).toByte(),
        )

    private fun frame(
        id: String,
        body: ByteArray,
    ) = id.toByteArray() +
        byteArrayOf(
            (body.size ushr 24).toByte(),
            (body.size ushr 16).toByte(),
            (body.size ushr 8).toByte(),
            body.size.toByte(),
            0,
            0,
        ) +
        body

    private fun latin1(text: String) = byteArrayOf(0) + text.toByteArray(Charsets.ISO_8859_1)

    private fun sampleFile(): ByteArray {
        val frames =
            frame("TIT2", latin1("Old")) +
                frame("TRCK", latin1("3/12")) +
                frame("TCOM", latin1("A Composer")) +
                frame("USLT", latin1("eng\u0000\u0000la la la")) +
                frame("APIC", byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0, 1, 2, 3))
        return "ID3".toByteArray() + byteArrayOf(3, 0, 0) + synchsafe(frames.size) + frames + audio
    }

    private fun fields(artwork: ByteArray? = null) = testFields(trackNumber = 3, artwork = artwork)

    /** Frame id to body, read back out of the ID3v2.3 tag at the start of [bytes]. */
    private fun frames(bytes: ByteArray): List<Pair<String, ByteArray>> {
        val tagEnd =
            10 +
                (
                    ((bytes[6].toInt() and 0x7F) shl 21) or ((bytes[7].toInt() and 0x7F) shl 14) or
                        ((bytes[8].toInt() and 0x7F) shl 7) or
                        (bytes[9].toInt() and 0x7F)
                )
        val result = mutableListOf<Pair<String, ByteArray>>()
        var pos = 10
        while (pos + 10 <= tagEnd) {
            val id = String(bytes, pos, 4)
            val size = ByteIo.readBe32(bytes, pos + 4)
            result.add(id to bytes.copyOfRange(pos + 10, pos + 10 + size))
            pos += 10 + size
        }
        return result
    }

    @Test
    fun `keeps frames it has no field for and the existing artwork`() {
        val result = Mp3TagWriter.rewrite(sampleFile(), fields())
        val ids = frames(result).map { it.first }

        assertTrue("TCOM" in ids)
        assertTrue("USLT" in ids)
        assertEquals(1, ids.count { it == "APIC" })
    }

    @Test
    fun `replaces the artwork when new artwork is given`() {
        val result = Mp3TagWriter.rewrite(sampleFile(), fields(artwork = byteArrayOf(7, 7, 7)))
        val apics = frames(result).filter { it.first == "APIC" }

        assertEquals(1, apics.size)
        assertArrayEquals(
            byteArrayOf(7, 7, 7),
            apics
                .single()
                .second
                .takeLast(3)
                .toByteArray(),
        )
    }

    @Test
    fun `rewrites the fields it owns and keeps the track total`() {
        val result = Mp3TagWriter.rewrite(sampleFile(), fields())
        val byId = frames(result).toMap()

        // UTF-16 with a BOM: encoding byte, FF FE, then little-endian text.
        assertEquals("New title", String(byId.getValue("TIT2"), 3, byId.getValue("TIT2").size - 3, Charsets.UTF_16LE))
        assertEquals("3/12", String(byId.getValue("TRCK"), 3, byId.getValue("TRCK").size - 3, Charsets.UTF_16LE))
        assertFalse(frames(result).count { it.first == "TIT2" } > 1)
    }

    @Test
    fun `copies the audio through untouched`() {
        val result = Mp3TagWriter.rewrite(sampleFile(), fields())

        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }

    private fun withNumbers(): ByteArray {
        val frames = frame("TRCK", latin1("3/12")) + frame("TPOS", latin1("1/2")) + frame("TIT2", latin1("Old"))
        return "ID3".toByteArray() + byteArrayOf(3, 0, 0) + synchsafe(frames.size) + frames + audio
    }

    private fun text(body: ByteArray) = String(body, 3, body.size - 3, Charsets.UTF_16LE)

    @Test
    fun `writes the disc number and keeps its total`() {
        val byId = frames(Mp3TagWriter.rewrite(withNumbers(), testFields(trackNumber = 3, discNumber = 1))).toMap()

        assertEquals("3/12", text(byId.getValue("TRCK")))
        assertEquals("1/2", text(byId.getValue("TPOS")))
    }

    @Test
    fun `keeps the file's own numbers when there is no number to write`() {
        val result = Mp3TagWriter.rewrite(withNumbers(), testFields())

        assertEquals(1, frames(result).count { it.first == "TRCK" })
        assertEquals(1, frames(result).count { it.first == "TPOS" })
    }

    @Test
    fun `removes a number only when the person cleared it`() {
        val result = Mp3TagWriter.rewrite(withNumbers(), testFields(clearTrackNumber = true))

        assertEquals(0, frames(result).count { it.first == "TRCK" })
        assertEquals(1, frames(result).count { it.first == "TPOS" })
    }

    @Test
    fun `a blank field clears its frame`() {
        val result = Mp3TagWriter.rewrite(withNumbers(), testFields(title = ""))

        assertEquals(0, frames(result).count { it.first == "TIT2" })
    }

    @Test
    fun `a file with no tag gets one in front of its audio`() {
        val result = Mp3TagWriter.rewrite(audio, testFields())

        assertEquals("New title", text(frames(result).toMap().getValue("TIT2")))
        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }
}
