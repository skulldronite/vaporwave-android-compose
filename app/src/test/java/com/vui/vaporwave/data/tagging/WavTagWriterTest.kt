package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class WavTagWriterTest {
    private fun le32(n: Long) = byteArrayOf(n.toByte(), (n ushr 8).toByte(), (n ushr 16).toByte(), (n ushr 24).toByte())

    private fun chunk(
        id: String,
        data: ByteArray,
    ) = id.toByteArray() + le32(data.size.toLong()) + data + if (data.size % 2 == 1) byteArrayOf(0) else byteArrayOf()

    private fun sub(
        id: String,
        text: String,
    ) = chunk(id, text.toByteArray() + byteArrayOf(0))

    private fun info(vararg subs: ByteArray) =
        chunk(
            "LIST",
            "INFO".toByteArray() + subs.fold(ByteArray(0)) { all, s -> all + s },
        )

    private fun wav(vararg chunks: ByteArray): ByteArray {
        val body = "WAVE".toByteArray() + chunks.fold(ByteArray(0)) { all, c -> all + c }
        return "RIFF".toByteArray() + le32(body.size.toLong()) + body
    }

    private val fmt = chunk("fmt ", ByteArray(16) { it.toByte() })
    private val audio = chunk("data", ByteArray(20) { (it + 100).toByte() })

    private fun fields(
        title: String = "New",
        trackNumber: Int = 0,
    ) = testFields(title = title, trackNumber = trackNumber)

    /** The chunks of [bytes] as id to total length, in file order. */
    private fun layout(bytes: ByteArray): List<Pair<String, Int>> {
        val result = mutableListOf<Pair<String, Int>>()
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val size = ByteIo.readLe32(bytes, offset + 4)
            val total = 8 + size + (size and 1)
            if (size < 0 || offset + total > bytes.size) break
            result.add(String(bytes, offset, 4) to total)
            offset += total
        }
        return result
    }

    private fun infoText(
        bytes: ByteArray,
        id: String,
    ): String? {
        val text = String(bytes, Charsets.ISO_8859_1)
        val at = text.indexOf(id, text.indexOf("INFO"))
        if (at < 0) return null
        val size = ByteIo.readLe32(bytes, at + 4)
        return String(bytes, at + 8, size - 1, Charsets.UTF_8)
    }

    @Test
    fun theInfoChunkSitsAfterFmtAndTheAudioIsUntouched() {
        val result = WavTagWriter.rewrite(wav(fmt, audio), fields())

        assertEquals(listOf("fmt ", "LIST", "data"), layout(result).map { it.first })
        assertEquals("New", infoText(result, "INAM"))
        assertEquals(result.size - 8, ByteIo.readLe32(result, 4))
        assertTrue(String(result, Charsets.ISO_8859_1).contains(String(audio, Charsets.ISO_8859_1)))
    }

    @Test
    fun anOldInfoChunkIsReplacedAndEntriesWithNoFieldAreKept() {
        val old = wav(fmt, info(sub("INAM", "Old"), sub("ICMT", "a comment"), sub("ISFT", "Tool")), audio)

        val result = WavTagWriter.rewrite(old, fields())

        assertEquals(listOf("fmt ", "LIST", "data"), layout(result).map { it.first })
        assertEquals("New", infoText(result, "INAM"))
        assertEquals("a comment", infoText(result, "ICMT"))
        assertEquals("Tool", infoText(result, "ISFT"))
        assertEquals(1, Regex("INAM").findAll(String(result, Charsets.ISO_8859_1)).count())
    }

    @Test
    fun theTrackNumberIsWrittenWhenThereIsOneAndKeptWhenThereIsNot() {
        val old = wav(fmt, info(sub("ITRK", "7")), audio)

        assertEquals("3", infoText(WavTagWriter.rewrite(old, fields(trackNumber = 3)), "ITRK"))
        assertEquals("7", infoText(WavTagWriter.rewrite(old, fields(trackNumber = 0)), "ITRK"))
    }

    @Test
    fun aBlankFieldClearsItsEntryAndAnEmptyInfoChunkIsLeftOut() {
        val old = wav(fmt, info(sub("INAM", "Old")), audio)

        val result = WavTagWriter.rewrite(old, fields(title = ""))

        assertEquals(listOf("fmt ", "data"), layout(result).map { it.first })
    }

    @Test
    fun aDataChunkThatRunsPastTheEndOfTheFileIsKeptAsItIs() {
        // A streamed WAV: the data size says 0xFFFFFFFF but the file simply ends.
        val streamed = "data".toByteArray() + le32(0xFFFFFFFFL) + ByteArray(33) { 5 }
        val cutOff = "data".toByteArray() + le32(1000) + ByteArray(10) { 6 }

        listOf(streamed, cutOff).forEach { tail ->
            val result = WavTagWriter.rewrite(wav(fmt, tail), fields())

            assertArrayEquals(tail, result.copyOfRange(result.size - tail.size, result.size))
            assertEquals(listOf("fmt ", "LIST"), layout(result).take(2).map { it.first })
        }
    }

    @Test
    fun anOddSizedChunkKeepsItsPadByte() {
        val odd = chunk("junk", byteArrayOf(1, 2, 3))

        val result = WavTagWriter.rewrite(wav(fmt, odd, audio), fields())

        assertEquals(listOf("fmt ", "LIST", "junk", "data"), layout(result).map { it.first })
        assertEquals(8 + 4, layout(result).first { it.first == "junk" }.second)
    }

    @Test
    fun aFileWithoutFmtGetsTheInfoChunkFirst() {
        val result = WavTagWriter.rewrite(wav(audio), fields())

        assertEquals(listOf("LIST", "data"), layout(result).map { it.first })
    }

    @Test
    fun aFileThatIsNotAWavIsRejected() {
        try {
            WavTagWriter.rewrite(ByteArray(40), fields())
            fail("expected a rejection")
        } catch (e: IllegalArgumentException) {
            assertNull(e.cause)
        }
    }

    @Test
    fun theTrackNumberIsRemovedOnlyWhenThePersonClearedIt() {
        val old = wav(fmt, info(sub("ITRK", "7")), audio)

        assertNull(infoText(WavTagWriter.rewrite(old, testFields(clearTrackNumber = true)), "ITRK"))
    }
}
