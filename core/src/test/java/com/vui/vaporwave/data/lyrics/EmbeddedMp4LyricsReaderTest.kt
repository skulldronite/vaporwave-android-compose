package com.vui.vaporwave.data.lyrics

import com.vui.vaporwave.data.tagging.Mp4Boxes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmbeddedMp4LyricsReaderTest {
    private fun be32(n: Int) = byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())

    private fun read(
        bytes: ByteArray,
        badge: String,
    ) = EmbeddedLyricsReader.read(ByteArraySource(bytes), badge)

    // ---------------------------------------------------------------- M4A

    private fun box(
        type: String,
        vararg parts: ByteArray,
    ) = Mp4Boxes.build(
        type,
        parts.fold(ByteArray(0)) {
            all,
            part,
            ->
            all +
                part
        },
    )

    private fun moovWithLyrics(text: String): ByteArray {
        val data = box("data", be32(1), be32(0), text.toByteArray())
        val ilst = box("ilst", box("©lyr", data))
        return box("moov", box("udta", box("meta", be32(0), box("hdlr", ByteArray(24)), ilst)))
    }

    @Test
    fun m4a_findsTheCopyrightLyricsAtom() {
        val file = box("ftyp", "M4A ".toByteArray(), be32(0)) + moovWithLyrics("verse one")
        assertEquals("verse one", read(file, "M4A"))
    }

    @Test
    fun m4a_findsMoovAfterALargeMediaBox() {
        val file =
            box("ftyp", "M4A ".toByteArray(), be32(0)) + box("mdat", ByteArray(100_000)) + moovWithLyrics("at the end")
        assertEquals("at the end", read(file, "M4A"))
    }

    @Test
    fun m4a_withoutLyricsReadsAsNone() {
        val file =
            box("ftyp", "M4A ".toByteArray(), be32(0)) + box("moov", box("udta", box("meta", be32(0), box("ilst"))))
        assertNull(read(file, "M4A"))
    }
}
