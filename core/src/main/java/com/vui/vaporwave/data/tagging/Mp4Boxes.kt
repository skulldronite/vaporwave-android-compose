package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream

internal data class Mp4Box(
    val type: String,
    val headerSize: Int,
    val contentStart: Int,
    val contentEnd: Int,
) {
    val totalStart get() = contentStart - headerSize
    val totalEnd get() = contentEnd
}

/** Reading and building the ISO base media file format boxes an M4A is made of. */
internal object Mp4Boxes {
    const val TYPE_BYTES = Int.SIZE_BYTES
    const val HEADER_BYTES = 2 * Int.SIZE_BYTES
    const val EXTENDED_HEADER_BYTES = HEADER_BYTES + Long.SIZE_BYTES
    const val UNSIGNED_INT_MASK = 0xFFFF_FFFFL

    // Box types are four bytes, not four ASCII characters: iTunes tags such as "©nam" start with
    // 0xA9, which only Latin-1 maps to and from a char one-to-one.
    private val TYPE_CHARSET = Charsets.ISO_8859_1

    /**
     * Flat list of immediate child boxes in [start, end). Recurses no further -- callers descend
     * into a specific known-container child themselves via another call, so an opaque leaf (codec
     * data, raw samples) is never walked as if it were boxes. Stops at the first malformed box.
     */
    fun parse(
        bytes: ByteArray,
        start: Int,
        end: Int,
    ): List<Mp4Box> {
        require(start in 0..end && end <= bytes.size) { "Invalid MP4 box bounds" }
        val boxes = mutableListOf<Mp4Box>()
        var offset = start
        while (end - offset >= HEADER_BYTES) {
            val box = readBox(bytes, offset, end) ?: break
            boxes.add(box)
            offset = box.totalEnd
        }
        return boxes
    }

    /** [parse] for a box about to be rebuilt from its children, where anything left unread would be lost. */
    fun parseAll(
        bytes: ByteArray,
        start: Int,
        end: Int,
    ): List<Mp4Box> {
        val boxes = parse(bytes, start, end)
        val parsedEnd = boxes.lastOrNull()?.totalEnd ?: start
        check(end - parsedEnd < HEADER_BYTES) { "The file's tags are damaged" }
        return boxes
    }

    private fun readBox(
        bytes: ByteArray,
        offset: Int,
        end: Int,
    ): Mp4Box? {
        var size = ByteIo.readBe32(bytes, offset).toLong() and UNSIGNED_INT_MASK
        val type = String(bytes, offset + TYPE_BYTES, TYPE_BYTES, TYPE_CHARSET)
        var headerSize = HEADER_BYTES
        if (size == 1L) {
            if (end - offset < EXTENDED_HEADER_BYTES) return null
            size = ByteIo.readBe64(bytes, offset + HEADER_BYTES)
            headerSize = EXTENDED_HEADER_BYTES
        } else if (size == 0L) {
            size = (end - offset).toLong()
        }
        // Compare before narrowing so corrupt 64-bit sizes cannot wrap.
        return if (size < headerSize || size > end - offset) {
            null
        } else {
            Mp4Box(type, headerSize, offset + headerSize, offset + size.toInt())
        }
    }

    fun build(
        type: String,
        content: ByteArray,
    ): ByteArray {
        val encodedType = type.toByteArray(TYPE_CHARSET)
        require(encodedType.size == TYPE_BYTES) { "MP4 box types must contain exactly four bytes" }
        require(content.size <= Int.MAX_VALUE - HEADER_BYTES) { "MP4 box is too large" }
        val out = ByteArrayOutputStream(HEADER_BYTES + content.size)
        ByteIo.writeBe32(out, HEADER_BYTES + content.size)
        out.write(encodedType)
        out.write(content)
        return out.toByteArray()
    }
}
