package com.vui.vaporwave.data.tagging

internal class Id3FrameHeader(
    val id: String,
    val flags: Int,
    val bodyStart: Int,
    val bodyEnd: Int,
)

/** Parses one ID3v2.2, v2.3 or v2.4 frame header inside a tag's content. */
internal object Id3FrameHeaders {
    private const val VERSION_22 = 2
    private const val VERSION_23 = 3
    private const val HEADER_SIZE = 10
    private const val ID_SIZE = 4
    private const val SIZE_OFFSET = 4
    private const val FLAGS_OFFSET = 9
    private const val LEGACY_ID_SIZE = 3
    private const val LEGACY_HEADER_SIZE = 6
    private const val BYTE_MASK = 0xFF

    /** The header at [pos], or null at the padding or where the data stops making sense. */
    fun read(
        content: ByteArray,
        pos: Int,
        version: Int,
    ): Id3FrameHeader? {
        val idLength = if (version == VERSION_22) LEGACY_ID_SIZE else ID_SIZE
        val headerLength = if (version == VERSION_22) LEGACY_HEADER_SIZE else HEADER_SIZE
        val present = content.size - pos >= headerLength && content[pos].toInt() != 0
        val id =
            if (present) {
                String(content, pos, idLength, Charsets.US_ASCII)
                    .takeIf { name -> name.all { it in 'A'..'Z' || it in '0'..'9' } }
            } else {
                null
            }
        return id?.let { header(content, pos, version, it) }
    }

    private fun header(
        content: ByteArray,
        pos: Int,
        version: Int,
        id: String,
    ): Id3FrameHeader? {
        val size =
            when (version) {
                VERSION_22 -> ByteIo.readBe24(content, pos + LEGACY_ID_SIZE)
                VERSION_23 -> ByteIo.readBe32(content, pos + SIZE_OFFSET)
                else -> Id3Sync.unsynchsafe(content, pos + SIZE_OFFSET)
            }
        val flags = if (version == VERSION_22) 0 else content[pos + FLAGS_OFFSET].toInt() and BYTE_MASK
        val bodyStart = pos + if (version == VERSION_22) LEGACY_HEADER_SIZE else HEADER_SIZE
        return if (size < 0 || size > content.size - bodyStart) {
            null
        } else {
            Id3FrameHeader(id, flags, bodyStart, bodyStart + size)
        }
    }
}
