package com.vui.vaporwave.data.tagging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Mp4TagWriterTest {
    private fun be32(n: Int) = byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())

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

    private fun item(
        type: String,
        dataType: Int,
        payload: ByteArray,
    ) = box(type, box("data", be32(dataType), be32(0), payload))

    // ftyp, a moov holding one sample table (stco -> mdat) and the tags, then mdat: the common layout.
    private fun buildFile(chunkOffset: Int): ByteArray {
        val ilst =
            box(
                "ilst",
                item("©nam", 1, "Old".toByteArray()),
                item("©lyr", 1, "la la".toByteArray()),
                item("covr", 13, byteArrayOf(1, 2, 3)),
                item("trkn", 0, byteArrayOf(0, 0, 0, 3, 0, 12, 0, 0)),
            )
        val udta = box("udta", box("meta", be32(0), box("hdlr", ByteArray(24)), ilst))
        val stco = box("stco", be32(0), be32(1), be32(chunkOffset))
        val trak = box("trak", box("mdia", box("minf", box("stbl", stco))))
        val moov = box("moov", trak, udta)
        return box("ftyp", "M4A ".toByteArray(), be32(0)) + moov + box("mdat", ByteArray(10) { it.toByte() })
    }

    private fun sampleFile(): ByteArray {
        val probe = buildFile(0)
        val mdat = Mp4Boxes.parse(probe, 0, probe.size).first { it.type == "mdat" }
        return buildFile(mdat.contentStart)
    }

    private fun fields(artwork: ByteArray? = null) =
        MetadataFields(
            title = "New title",
            artist = "Someone",
            album = "",
            albumArtist = "",
            genre = "",
            recordingDate = "",
            trackNumber = 3,
            discNumber = 0,
            artworkJpeg = artwork,
        )

    /** The box reached by following [path] of box types from the top of the file (meta's 4 flag bytes skipped). */
    private fun find(
        bytes: ByteArray,
        vararg path: String,
    ): Mp4Box? {
        var boxes = Mp4Boxes.parse(bytes, 0, bytes.size)
        var found: Mp4Box? = null
        for (type in path) {
            found = boxes.find { it.type == type } ?: return null
            val skip = if (type == "meta") 4 else 0
            boxes = Mp4Boxes.parse(bytes, found.contentStart + skip, found.contentEnd)
        }
        return found
    }

    private fun ilstItems(bytes: ByteArray): Map<String, Mp4Box> {
        val ilst = find(bytes, "moov", "udta", "meta", "ilst")!!
        return Mp4Boxes
            .parse(bytes, ilst.contentStart, ilst.contentEnd)
            .groupBy {
                it.type
            }.mapValues { it.value.single() }
    }

    private fun payload(
        bytes: ByteArray,
        item: Mp4Box,
    ): ByteArray {
        val data = Mp4Boxes.parse(bytes, item.contentStart, item.contentEnd).single { it.type == "data" }
        return bytes.copyOfRange(data.contentStart + 8, data.contentEnd)
    }

    @Test
    fun `keeps the existing artwork and items it has no field for when no new artwork is given`() {
        val result = Mp4TagWriter.rewrite(sampleFile(), fields())
        val items = ilstItems(result)

        assertArrayEquals(byteArrayOf(1, 2, 3), payload(result, items.getValue("covr")))
        assertEquals("la la", String(payload(result, items.getValue("©lyr"))))
        assertEquals("New title", String(payload(result, items.getValue("©nam"))))
    }

    @Test
    fun `replaces the artwork when new artwork is given`() {
        val result = Mp4TagWriter.rewrite(sampleFile(), fields(artwork = byteArrayOf(9, 9)))

        assertArrayEquals(byteArrayOf(9, 9), payload(result, ilstItems(result).getValue("covr")))
    }

    @Test
    fun `writes copyright item types as their real bytes, not question marks`() {
        val result = Mp4TagWriter.rewrite(sampleFile(), fields())

        assertNotNull(ilstItems(result)["©ART"])
        assertNull(ilstItems(result)["?ART"])
    }

    @Test
    fun `keeps the track total when saving the track number`() {
        val result = Mp4TagWriter.rewrite(sampleFile(), fields())
        val trkn = payload(result, ilstItems(result).getValue("trkn"))

        assertEquals(3, trkn[3].toInt())
        assertEquals(12, trkn[5].toInt())
    }

    @Test
    fun `moves the chunk offsets with the media data when the tags change size`() {
        val original = sampleFile()
        val result = Mp4TagWriter.rewrite(original, fields())

        val mdatStart = find(result, "mdat")!!.contentStart
        val stco = find(result, "moov", "trak", "mdia", "minf", "stbl", "stco")!!
        assertEquals(mdatStart, ByteIo.readBe32(result, stco.contentStart + 8))
        assertEquals(true, mdatStart != find(original, "mdat")!!.contentStart)
    }
}
