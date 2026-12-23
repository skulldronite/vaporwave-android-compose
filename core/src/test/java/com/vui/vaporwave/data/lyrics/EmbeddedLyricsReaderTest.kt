package com.vui.vaporwave.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddedLyricsReaderTest {
    // ---------------------------------------------------------------- MP3

    private fun id3(
        vararg frames: ByteArray,
        padding: Int = 0,
    ): ByteArray {
        val body = frames.fold(ByteArray(0)) { all, frame -> all + frame } + ByteArray(padding)
        return "ID3".toByteArray() + byteArrayOf(3, 0, 0) + synchsafe(body.size) + body
    }

    private fun frame(
        id: String,
        body: ByteArray,
    ) = id.toByteArray() + be32(body.size) + byteArrayOf(0, 0) + body

    private fun uslt(text: String) =
        frame(
            "USLT",
            byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + text.toByteArray(Charsets.ISO_8859_1),
        )

    @Test
    fun mp3_findsTheLyricsFrameAfterOtherFrames() {
        val tag = id3(frame("TIT2", byteArrayOf(0, 65)), uslt("la la la"))
        assertEquals("la la la", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_stopsAtPaddingInsteadOfReadingItAsFrames() {
        val tag = id3(frame("TIT2", byteArrayOf(0, 65)), padding = 40)
        assertNull(readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_readsOnlyTheTagNotTheAudioAfterIt() {
        val tag = id3(uslt("hello"))
        var largestRead = 0
        val source =
            object : LyricsSource {
                private val inner = ByteArraySource(tag + ByteArray(5_000_000))
                override val size get() = inner.size

                override fun read(
                    position: Long,
                    length: Int,
                ): ByteArray? {
                    largestRead = maxOf(largestRead, length)
                    return inner.read(position, length)
                }
            }
        assertEquals("hello", EmbeddedLyricsReader.read(source, "MP3"))
        assertTrue(largestRead <= tag.size)
    }

    @Test
    fun mp3_versionTwoTagsReadAsNoLyrics() {
        val tag = "ID3".toByteArray() + byteArrayOf(2, 0, 0) + synchsafe(20) + ByteArray(20)
        assertNull(readLyrics(tag, "MP3"))
    }

    private fun usltUtf16(text: String) =
        frame(
            "USLT",
            byteArrayOf(1) + "eng".toByteArray() + byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0, 0) +
                byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE),
        )

    @Test
    fun mp3_readsUtf16Lyrics() {
        assertEquals("héllo", readLyrics(id3(usltUtf16("héllo")) + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_neverReadsTheCoverArtThatSitsBeforeTheLyrics() {
        val cover = frame("APIC", ByteArray(2_000_000))
        val tag = id3(cover, uslt("after the cover"))
        var largestRead = 0
        val source =
            object : LyricsSource {
                private val inner = ByteArraySource(tag + ByteArray(64))
                override val size get() = inner.size

                override fun read(
                    position: Long,
                    length: Int,
                ): ByteArray? {
                    largestRead = maxOf(largestRead, length)
                    return inner.read(position, length)
                }
            }
        assertEquals("after the cover", EmbeddedLyricsReader.read(source, "MP3"))
        assertTrue("read $largestRead bytes at once", largestRead < 1_000)
    }

    @Test
    fun mp3_readsLyricsFromAnUnsynchronisedTag() {
        val lyricsFrame = uslt("aÿb")
        val unsynchronised =
            java.io
                .ByteArrayOutputStream()
                .apply {
                    lyricsFrame.forEachIndexed { i, b ->
                        write(b.toInt())
                        val next = lyricsFrame.getOrNull(i + 1)?.toInt()?.and(0xFF)
                        val needsEscape = next == null || next == 0 || next >= 0xE0
                        if (b == 0xFF.toByte() && needsEscape) write(0)
                    }
                }.toByteArray()
        val tag =
            "ID3".toByteArray() + byteArrayOf(3, 0, 0x80.toByte()) + synchsafe(unsynchronised.size) + unsynchronised
        assertEquals("aÿb", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_readsLyricsFromAVersionTwoTag() {
        val body = byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "old tag lyrics".toByteArray()
        // v2.2 names the lyrics frame USL and gives it a 3-byte size.
        val usl = "USL".toByteArray() + byteArrayOf(0, 0, body.size.toByte()) + body
        val tag = "ID3".toByteArray() + byteArrayOf(2, 0, 0) + synchsafe(usl.size) + usl
        assertEquals("old tag lyrics", readLyrics(tag + ByteArray(64), "MP3"))
    }

    private fun id3v24(vararg frames: ByteArray): ByteArray {
        val body = frames.fold(ByteArray(0)) { all, frame -> all + frame }
        return "ID3".toByteArray() + byteArrayOf(4, 0, 0) + synchsafe(body.size) + body
    }

    private fun frame24(
        id: String,
        flags: Int,
        body: ByteArray,
    ) = id.toByteArray() + synchsafe(body.size) + byteArrayOf(0, flags.toByte()) + body

    private val usltBody = byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "with indicator".toByteArray()

    @Test
    fun mp3_skipsTheDataLengthIndicatorOfAVersionFourFrame() {
        val tag = id3v24(frame24("USLT", 0x01, synchsafe(usltBody.size) + usltBody))
        assertEquals("with indicator", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_undoesTheUnsynchronisationOfAVersionFourFrame() {
        val plain = byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "aÿb".toByteArray(Charsets.ISO_8859_1)
        val unsynced =
            java.io
                .ByteArrayOutputStream()
                .apply {
                    plain.forEach {
                        write(it.toInt())
                        if (it == 0xFF.toByte()) write(0)
                    }
                }.toByteArray()
        val tag = id3v24(frame24("USLT", 0x03, synchsafe(plain.size) + unsynced))
        assertEquals("aÿb", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_dropsAStrayNulAfterTheText() {
        val tag =
            id3(
                frame(
                    "USLT",
                    byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "end".toByteArray() + byteArrayOf(0),
                ),
            )
        assertEquals("end", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_readsUtf8TextLabelledAsLatin1() {
        val tag =
            id3(
                frame(
                    "USLT",
                    byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "café 日本".toByteArray(Charsets.UTF_8),
                ),
            )
        assertEquals("café 日本", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_stillReadsRealLatin1Text() {
        // 0xE9 alone is not valid UTF-8, so this is Latin-1.
        val tag =
            id3(
                frame(
                    "USLT",
                    byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) +
                        byteArrayOf('c'.code.toByte(), 'a'.code.toByte(), 'f'.code.toByte(), 0xE9.toByte()),
                ),
            )
        assertEquals("café", readLyrics(tag + ByteArray(64), "MP3"))
    }

    @Test
    fun mp3_readsUtf16LyricsWithAnEmptyBomDescription() {
        val bom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
        val body =
            byteArrayOf(1) + "eng".toByteArray() + bom + byteArrayOf(0, 0) + bom + "hi".toByteArray(Charsets.UTF_16LE)
        assertEquals("hi", readLyrics(id3(frame("USLT", body)) + ByteArray(64), "MP3"))
    }

    @Test
    fun otherFormatsHaveNoEmbeddedLyrics() {
        assertNull(readLyrics(ByteArray(100), "WAV"))
    }
}
