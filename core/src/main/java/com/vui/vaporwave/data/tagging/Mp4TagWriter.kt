package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream

/**
 * Rewrites the iTunes-style metadata (moov/udta/meta/ilst) in an M4A/MP4 container.
 *
 * The tricky part isn't the tags themselves -- it's that replacing them changes the size of the
 * `moov` box, and every track's sample table (`stco`/`co64`) stores *absolute* file offsets into
 * `mdat`. If `mdat` sits after `moov` (the common case for these files), growing or shrinking moov
 * shifts every sample in the file, so every offset that pointed past the old end of moov has to be
 * adjusted by the same delta or every track would immediately desync/corrupt on playback. Offsets
 * that already pointed *before* moov (mdat-before-moov layouts) are left untouched since nothing
 * before moov moves.
 *
 * Only a conservative subset of MP4 is handled: a single top-level `moov`, standard 32-bit chunk
 * offsets or 64-bit `co64`, and non-fragmented files (fragmented/streaming-style MP4 using
 * `moof`/`trun` instead of a sample table isn't supported and is rejected rather than risked).
 * Items this editor has no field for (lyrics, composer, comments, ...) are copied through, and the
 * existing cover art is kept unless new artwork is supplied.
 */
object Mp4TagWriter {
    // Only descending through the containers that can lead to a sample table keeps an opaque box
    // (stsd's codec-specific data, say) from ever being misread as a box tree.
    private val REPLACED_ITEMS = setOf("©nam", "©ART", "aART", "©alb", "©gen", "gnre", "©day", "trkn", "disk")
    private const val COVER_ITEM = "covr"
    private const val DATA_HEADER_BYTES = 2 * Int.SIZE_BYTES
    private const val NUMBER_PAYLOAD_BYTES = 3 * Short.SIZE_BYTES
    private const val NUMBER_TOTAL_OFFSET = 2 * Short.SIZE_BYTES
    private const val BYTE_MASK = 0xFF
    private const val BITS_PER_BYTE = 8
    private const val JPEG_DATA_TYPE = 13
    private const val HANDLER_RESERVED_BYTES = 12

    fun rewrite(
        original: ByteArray,
        fields: MetadataFields,
    ): ByteArray {
        val topBoxes = Mp4Boxes.parse(original, 0, original.size)
        val moov =
            topBoxes.find { it.type == "moov" }
                ?: throw IllegalStateException("No moov atom found")
        if (topBoxes.any { it.type == "moof" }) {
            throw UnsupportedOperationException("Fragmented MP4 files aren't supported")
        }

        val moovChildren = Mp4Boxes.parse(original, moov.contentStart, moov.contentEnd)
        val udta = moovChildren.find { it.type == "udta" }

        val newUdtaBytes = buildUdta(original, udta, fields)

        // moov's content minus the old udta box (if any); a fresh array we can patch offsets in.
        val moovRest =
            if (udta != null) {
                original.copyOfRange(moov.contentStart, udta.totalStart) +
                    original.copyOfRange(udta.totalEnd, moov.contentEnd)
            } else {
                original.copyOfRange(moov.contentStart, moov.contentEnd)
            }

        // Measured over the whole box: the new moov always has the short header, even if the old one did not.
        val delta = Mp4Boxes.HEADER_BYTES + moovRest.size + newUdtaBytes.size - (moov.totalEnd - moov.totalStart)
        Mp4ChunkOffsets.patch(moovRest, original, moov, udta, delta)

        val newMoovBox = Mp4Boxes.build("moov", moovRest + newUdtaBytes)

        val out = ByteArrayOutputStream(original.size + delta.coerceAtLeast(0))
        out.write(original, 0, moov.totalStart)
        out.write(newMoovBox)
        out.write(original, moov.totalEnd, original.size - moov.totalEnd)
        return out.toByteArray()
    }

    private fun buildUdta(
        original: ByteArray,
        udta: Mp4Box?,
        fields: MetadataFields,
    ): ByteArray {
        val udtaChildren =
            if (udta !=
                null
            ) {
                Mp4Boxes.parseAll(original, udta.contentStart, udta.contentEnd)
            } else {
                emptyList()
            }
        val meta = udtaChildren.find { it.type == "meta" }

        val content = ByteArrayOutputStream()
        udtaChildren.filter { it.type != "meta" }.forEach {
            content.write(
                original,
                it.totalStart,
                it.totalEnd - it.totalStart,
            )
        }
        content.write(buildMeta(original, meta, fields))
        return Mp4Boxes.build("udta", content.toByteArray())
    }

    private fun buildMeta(
        original: ByteArray,
        meta: Mp4Box?,
        fields: MetadataFields,
    ): ByteArray {
        // 'meta' is a FullBox: 4 bytes of version/flags precede its children.
        val metaChildren =
            if (meta !=
                null
            ) {
                Mp4Boxes.parseAll(original, meta.contentStart + Int.SIZE_BYTES, meta.contentEnd)
            } else {
                emptyList()
            }
        val ilst = metaChildren.find { it.type == "ilst" }

        val content = ByteArrayOutputStream()
        content.write(byteArrayOf(0, 0, 0, 0)) // version/flags
        val hdlr = metaChildren.find { it.type == "hdlr" }
        if (hdlr !=
            null
        ) {
            content.write(original, hdlr.totalStart, hdlr.totalEnd - hdlr.totalStart)
        } else {
            content.write(defaultHdlr())
        }
        metaChildren
            .filter { it.type != "hdlr" && it.type != "ilst" }
            .forEach { content.write(original, it.totalStart, it.totalEnd - it.totalStart) }
        content.write(buildIlst(original, ilst, fields))
        return Mp4Boxes.build("meta", content.toByteArray())
    }

    private fun buildIlst(
        original: ByteArray,
        ilst: Mp4Box?,
        fields: MetadataFields,
    ): ByteArray {
        val existingItems =
            if (ilst !=
                null
            ) {
                Mp4Boxes.parseAll(original, ilst.contentStart, ilst.contentEnd)
            } else {
                emptyList()
            }
        // The old cover art survives unless this save brings a replacement.
        var replaced = if (fields.artworkJpeg != null) REPLACED_ITEMS + COVER_ITEM else REPLACED_ITEMS
        // A number is only replaced when there is one to write or the person removed it.
        if (fields.trackNumber <= 0 && !fields.clearTrackNumber) replaced = replaced - "trkn"
        if (fields.discNumber <= 0 && !fields.clearDiscNumber) replaced = replaced - "disk"

        val content = ByteArrayOutputStream()
        existingItems
            .filter { it.type !in replaced }
            .forEach { content.write(original, it.totalStart, it.totalEnd - it.totalStart) }
        writeTextItem(content, "©nam", fields.title)
        writeTextItem(content, "©ART", fields.artist)
        writeTextItem(content, "aART", fields.albumArtist)
        writeTextItem(content, "©alb", fields.album)
        writeTextItem(content, "©gen", fields.genre)
        writeTextItem(content, "©day", fields.recordingDate)
        if (fields.trackNumber >
            0
        ) {
            writeNumberItem(
                content,
                "trkn",
                fields.trackNumber,
                existingTotal(original, existingItems, "trkn"),
                padding = 2,
            )
        }
        if (fields.discNumber >
            0
        ) {
            writeNumberItem(
                content,
                "disk",
                fields.discNumber,
                existingTotal(original, existingItems, "disk"),
                padding = 0,
            )
        }
        fields.artworkJpeg?.let { writeCoverItem(content, it) }

        return Mp4Boxes.build("ilst", content.toByteArray())
    }

    /**
     * The "of N" half of an existing track/disc number item, so saving "3" over "3/12" keeps the 12.
     * The payload is 2 reserved bytes, the number (2), the total (2) and, for tracks, 2 more reserved.
     */
    private fun existingTotal(
        original: ByteArray,
        items: List<Mp4Box>,
        type: String,
    ): Int {
        val data =
            items
                .find { it.type == type }
                ?.let { item ->
                    Mp4Boxes.parse(original, item.contentStart, item.contentEnd).find { it.type == "data" }
                }
        // The payload follows the data type and locale.
        val payload =
            data
                ?.takeIf { it.contentEnd - (it.contentStart + DATA_HEADER_BYTES) >= NUMBER_PAYLOAD_BYTES }
                ?.let { it.contentStart + DATA_HEADER_BYTES }
        return payload?.let {
            ((original[it + NUMBER_TOTAL_OFFSET].toInt() and BYTE_MASK) shl BITS_PER_BYTE) or
                (original[it + NUMBER_TOTAL_OFFSET + 1].toInt() and BYTE_MASK)
        } ?: 0
    }

    private fun dataBox(
        type: Int,
        payload: ByteArray,
    ): ByteArray {
        val data = ByteArrayOutputStream()
        ByteIo.writeBe32(data, type)
        ByteIo.writeBe32(data, 0) // locale
        data.write(payload)
        return Mp4Boxes.build("data", data.toByteArray())
    }

    private fun writeTextItem(
        out: ByteArrayOutputStream,
        type: String,
        value: String,
    ) {
        if (value.isBlank()) return
        out.write(Mp4Boxes.build(type, dataBox(1, value.toByteArray(Charsets.UTF_8)))) // data type 1: UTF-8
    }

    private fun writeNumberItem(
        out: ByteArrayOutputStream,
        type: String,
        number: Int,
        total: Int,
        padding: Int,
    ) {
        val payload =
            byteArrayOf(
                0,
                0,
                ((number ushr BITS_PER_BYTE) and BYTE_MASK).toByte(),
                (number and BYTE_MASK).toByte(),
                ((total ushr BITS_PER_BYTE) and BYTE_MASK).toByte(),
                (total and BYTE_MASK).toByte(),
            ) + ByteArray(padding)
        out.write(Mp4Boxes.build(type, dataBox(0, payload)))
    }

    private fun writeCoverItem(
        out: ByteArrayOutputStream,
        jpeg: ByteArray,
    ) {
        out.write(Mp4Boxes.build(COVER_ITEM, dataBox(JPEG_DATA_TYPE, jpeg))) // data type 13: JPEG
    }

    private fun defaultHdlr(): ByteArray {
        val content = ByteArrayOutputStream()
        ByteIo.writeBe32(content, 0) // version/flags
        ByteIo.writeBe32(content, 0) // predefined
        content.write("mdir".toByteArray(Charsets.US_ASCII)) // handler type
        content.write(ByteArray(HANDLER_RESERVED_BYTES)) // reserved
        content.write(0) // empty name (pascal/c-string terminator)
        return Mp4Boxes.build("hdlr", content.toByteArray())
    }
}
