package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlacTagWriterTest {
    private val audio = ByteArray(16) { (0xFF - it).toByte() }
    private val oldPicture = byteArrayOf(1, 2, 3, 4)

    private fun le32(n: Int) = byteArrayOf(n.toByte(), (n ushr 8).toByte(), (n ushr 16).toByte(), (n ushr 24).toByte())

    private fun block(
        type: Int,
        isLast: Boolean,
        data: ByteArray,
    ) = byteArrayOf(
        (type or if (isLast) 0x80 else 0).toByte(),
        (data.size ushr 16).toByte(),
        (data.size ushr 8).toByte(),
        data.size.toByte(),
    ) + data

    private fun comments(vararg entries: String): ByteArray {
        val vendor = "old-vendor".toByteArray()
        return entries.fold(le32(vendor.size) + vendor + le32(entries.size)) { all, entry ->
            all + le32(entry.toByteArray().size) + entry.toByteArray()
        }
    }

    private fun sampleFile() =
        "fLaC".toByteArray() +
            block(0, false, ByteArray(34)) +
            block(4, false, comments("TITLE=Old", "COMMENT=keep me", "TRACKNUMBER=1", "REPLAYGAIN_TRACK_GAIN=-6 dB")) +
            block(6, true, oldPicture) +
            audio

    private fun fields(
        artwork: ByteArray? = null,
        artist: String = "",
        albumArtist: String = "",
        trackNumber: Int = 2,
    ) = testFields(artist = artist, albumArtist = albumArtist, trackNumber = trackNumber, artwork = artwork)

    /** Block type to (isLast, data) for every metadata block of [bytes]. */
    private fun blocks(bytes: ByteArray): List<Triple<Int, Boolean, ByteArray>> {
        val result = mutableListOf<Triple<Int, Boolean, ByteArray>>()
        var pos = 4
        while (true) {
            val header = bytes[pos].toInt() and 0xFF
            val length =
                ((bytes[pos + 1].toInt() and 0xFF) shl 16) or ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                    (bytes[pos + 3].toInt() and 0xFF)
            result.add(Triple(header and 0x7F, header and 0x80 != 0, bytes.copyOfRange(pos + 4, pos + 4 + length)))
            pos += 4 + length
            if (header and 0x80 != 0) return result
        }
    }

    private fun commentText(block: ByteArray) = String(block, Charsets.UTF_8)

    @Test
    fun `keeps comments it has no field for and rewrites the ones it owns`() {
        val text = commentText(blocks(FlacTagWriter.rewrite(sampleFile(), fields())).single { it.first == 4 }.third)

        assertTrue("COMMENT=keep me" in text)
        assertTrue("REPLAYGAIN_TRACK_GAIN=-6 dB" in text)
        assertTrue("TITLE=New title" in text)
        assertTrue("TRACKNUMBER=2" in text)
        assertTrue("TITLE=Old" !in text)
        assertTrue("TRACKNUMBER=1" !in text)
        assertTrue("old-vendor" in text)
    }

    @Test
    fun `keeps the existing picture when no new artwork is given`() {
        val pictures = blocks(FlacTagWriter.rewrite(sampleFile(), fields())).filter { it.first == 6 }

        assertEquals(1, pictures.size)
        assertArrayEquals(oldPicture, pictures.single().third)
    }

    @Test
    fun `replaces the picture when new artwork is given`() {
        val pictures =
            blocks(FlacTagWriter.rewrite(sampleFile(), fields(artwork = byteArrayOf(5, 6)))).filter {
                it.first ==
                    6
            }

        assertEquals(1, pictures.size)
        assertArrayEquals(
            byteArrayOf(5, 6),
            pictures
                .single()
                .third
                .takeLast(2)
                .toByteArray(),
        )
    }

    @Test
    fun `flags only the last block and copies the audio through untouched`() {
        val result = FlacTagWriter.rewrite(sampleFile(), fields())
        val all = blocks(result)

        assertEquals(listOf(false, false, true), all.map { it.second })
        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }

    private fun fileWith(vararg entries: String) =
        "fLaC".toByteArray() +
            block(0, false, ByteArray(34)) +
            block(4, true, comments(*entries)) +
            audio

    private fun rewrittenComments(
        file: ByteArray,
        fields: MetadataFields,
    ) = commentText(
        blocks(FlacTagWriter.rewrite(file, fields))
            .single {
                it.first ==
                    4
            }.third,
    )

    @Test
    fun `keeps every value of a multi-value field the user did not change`() {
        val text = rewrittenComments(fileWith("ARTIST=First", "ARTIST=Second"), fields(artist = "First"))

        assertTrue("ARTIST=First" in text)
        assertTrue("ARTIST=Second" in text)
    }

    @Test
    fun `replaces every value of a field the user changed`() {
        val text = rewrittenComments(fileWith("ARTIST=First", "ARTIST=Second"), fields(artist = "Other"))

        assertTrue("ARTIST=Other" in text)
        assertTrue("ARTIST=First" !in text)
        assertTrue("ARTIST=Second" !in text)
    }

    @Test
    fun `treats ALBUM ARTIST as the album artist field`() {
        val text = rewrittenComments(fileWith("ALBUM ARTIST=Old"), fields(albumArtist = "New"))

        assertTrue("ALBUMARTIST=New" in text)
        assertTrue("ALBUM ARTIST" !in text)
    }

    @Test
    fun `keeps the track total when the track number is unchanged`() {
        val text = rewrittenComments(fileWith("TRACKNUMBER=3/12"), fields(trackNumber = 3))

        assertTrue("TRACKNUMBER=3/12" in text)
    }

    @Test(expected = IllegalArgumentException::class)
    fun oversizedCommentCannotTruncateTheMetadataLengthField() {
        FlacTagWriter.rewrite(sampleFile(), testFields(title = "x".repeat(0x100_0000)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aMissingLastBlockFlagIsRejected() {
        val file = "fLaC".toByteArray() + block(0, false, ByteArray(34))
        FlacTagWriter.rewrite(file, fields())
    }

    @Test
    fun changingBlockFlagsKeepsTheInputUnmodified() {
        val file = sampleFile()
        val before = file.copyOf()
        FlacTagWriter.rewrite(file, fields())
        assertArrayEquals(before, file)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses artwork too large for a picture block`() {
        FlacTagWriter.rewrite(sampleFile(), fields(artwork = ByteArray(0x100_0000)))
    }

    @Test
    fun `writes non-ASCII text as UTF-8`() {
        val file = fileWith("TITLE=Old")
        val text = rewrittenComments(file, testFields(title = "Café ☕"))

        assertTrue("TITLE=Café ☕" in text)
    }

    @Test
    fun `adds a comment block to a file that has none`() {
        val file = "fLaC".toByteArray() + block(0, true, ByteArray(34)) + audio
        val result = FlacTagWriter.rewrite(file, fields())
        val all = blocks(result)

        assertEquals(listOf(0, 4), all.map { it.first })
        assertTrue("TITLE=New title" in commentText(all.last().third))
        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }

    @Test
    fun `edits a file that has an ID3v2 tag in front of the stream and keeps that tag`() {
        val id3 = "ID3".toByteArray() + byteArrayOf(3, 0, 0, 0, 0, 0, 6) + ByteArray(6) { 9 }
        val result = FlacTagWriter.rewrite(id3 + sampleFile(), fields())

        assertArrayEquals(id3, result.copyOfRange(0, id3.size))
        assertEquals("fLaC", String(result, id3.size, 4))
        assertArrayEquals(audio, result.copyOfRange(result.size - audio.size, result.size))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses a file that is not FLAC`() {
        FlacTagWriter.rewrite(ByteArray(64), fields())
    }

    @Test
    fun `keeps the track number when there is none to write and drops it when cleared`() {
        val kept = blocks(FlacTagWriter.rewrite(sampleFile(), fields(trackNumber = 0))).first { it.first == 4 }.third
        val cleared =
            blocks(FlacTagWriter.rewrite(sampleFile(), testFields(clearTrackNumber = true)))
                .first {
                    it.first ==
                        4
                }.third

        assertTrue(String(kept).contains("TRACKNUMBER=1"))
        assertTrue(!String(cleared).contains("TRACKNUMBER"))
    }
}
