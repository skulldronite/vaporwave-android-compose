package com.vui.vaporwave.data.tagging

internal class RawFrame(
    val id: String,
    val body: ByteArray,
)

/** Where the audio starts, and the frames of the old tag that can be carried over (as v2.3 ids). */
internal class ExistingTag(
    val audioStart: Int,
    val frames: List<RawFrame>,
    /** False for a tag in a layout this reader cannot take apart, so nothing of it could be carried over. */
    val readable: Boolean = true,
)

/**
 * Reads the frames of an existing ID3v2.2, v2.3 or v2.4 tag so they can be written back into a
 * v2.3 tag. Handles whole-tag unsynchronisation, the extended header, the v2.4 footer and v2.2's
 * three-letter ids. Frames that are compressed, encrypted or grouped are left behind; a v2.4 data length
 * indicator is skipped.
 */
internal object Id3Reader {
    private const val HEADER_SIZE = 10
    private const val VERSION_22 = 2
    private const val VERSION_23 = 3
    private const val VERSION_24 = 4
    private const val VERSION_OFFSET = 3
    private const val FLAGS_OFFSET = 5
    private const val SIZE_OFFSET = 6
    private const val BYTE_MASK = 0xFF
    internal const val FLAG_UNSYNC = 0x80
    private const val FLAG_EXTENDED_OR_COMPRESSED = 0x40
    private const val FLAG_FOOTER = 0x10

    // Frame format flags that cannot be carried over as-is.
    private const val V23_UNSUPPORTED = 0xE0
    private const val V24_UNSUPPORTED = 0x4C
    internal const val V24_FRAME_UNSYNC = 0x02
    internal const val V24_DATA_LENGTH_INDICATOR = 0x01

    /** Whole tag size, including header, padding and any v2.4 footer; null without a 10-byte ID3 [header]. */
    fun tagLength(header: ByteArray): Int? {
        if (!isId3(header)) return null
        val hasFooter =
            header[VERSION_OFFSET].toInt() == VERSION_24 && (header[FLAGS_OFFSET].toInt() and FLAG_FOOTER) != 0
        return HEADER_SIZE + Id3Sync.unsynchsafe(header, SIZE_OFFSET) + if (hasFooter) HEADER_SIZE else 0
    }

    /** Whether a frame with these format flags can be read as-is (not compressed, encrypted or grouped). */
    fun canCarryOver(
        version: Int,
        formatFlags: Int,
    ): Boolean =
        when (version) {
            VERSION_24 -> (formatFlags and V24_UNSUPPORTED) == 0
            VERSION_23 -> (formatFlags and V23_UNSUPPORTED) == 0
            else -> true
        }

    private fun isId3(bytes: ByteArray) =
        bytes.size >= HEADER_SIZE &&
            bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()

    /**
     * Reads the tag in [bytes]. With [wanted] set, only frames with those (v2.3) ids are kept, and
     * the bodies of the others are never copied -- a cover image is often most of a tag.
     */
    fun read(
        bytes: ByteArray,
        wanted: Set<String>? = null,
    ): ExistingTag = if (isId3(bytes)) readTag(bytes, wanted) else ExistingTag(0, emptyList())

    private fun readTag(
        bytes: ByteArray,
        wanted: Set<String>?,
    ): ExistingTag {
        val version = bytes[VERSION_OFFSET].toInt()
        val flags = bytes[FLAGS_OFFSET].toInt() and BYTE_MASK
        val tagEnd = (HEADER_SIZE + Id3Sync.unsynchsafe(bytes, SIZE_OFFSET)).coerceAtMost(bytes.size)
        val hasFooter = version == VERSION_24 && (flags and FLAG_FOOTER) != 0
        val audioStart = if (hasFooter) (tagEnd + HEADER_SIZE).coerceAtMost(bytes.size) else tagEnd
        val compressed = version == VERSION_22 && (flags and FLAG_EXTENDED_OR_COMPRESSED) != 0
        val frames =
            if (version in VERSION_22..VERSION_24 && !compressed) {
                framesOf(bytes.copyOfRange(HEADER_SIZE, tagEnd), version, flags, wanted)
            } else {
                null
            }
        return ExistingTag(audioStart, frames.orEmpty(), readable = frames != null)
    }

    private fun framesOf(
        raw: ByteArray,
        version: Int,
        flags: Int,
        wanted: Set<String>?,
    ): List<RawFrame>? {
        // v2.2 and v2.3 unsynchronise the whole tag; v2.4 does it frame by frame.
        val wholeTagUnsync = (flags and FLAG_UNSYNC) != 0
        val content = if (wholeTagUnsync && version < VERSION_24) Id3Sync.removeUnsynchronisation(raw) else raw
        val extended = version >= VERSION_23 && (flags and FLAG_EXTENDED_OR_COMPRESSED) != 0
        val start = if (extended) extendedHeaderEnd(content, version) else 0
        return start?.let { parseFrames(content, it, version, wholeTagUnsync && version == VERSION_24, wanted) }
    }

    private fun parseFrames(
        content: ByteArray,
        start: Int,
        version: Int,
        allFramesUnsync: Boolean,
        wanted: Set<String>?,
    ): List<RawFrame> {
        val frames = mutableListOf<RawFrame>()
        var pos = start
        while (pos < content.size) {
            val header = Id3FrameHeaders.read(content, pos, version) ?: break
            decodeFrame(content, header, version, allFramesUnsync, wanted)?.let(frames::add)
            pos = header.bodyEnd
        }
        return frames
    }

    private fun decodeFrame(
        content: ByteArray,
        header: Id3FrameHeader,
        version: Int,
        allFramesUnsync: Boolean,
        wanted: Set<String>?,
    ): RawFrame? {
        val unwanted = wanted != null && version >= VERSION_23 && header.id !in wanted
        val body =
            if (unwanted || !canCarryOver(version, header.flags)) {
                null
            } else {
                val raw = content.copyOfRange(header.bodyStart, header.bodyEnd)
                frameBody(version, header.flags, raw, allFramesUnsync)
            }
        return body
            ?.let { if (version == VERSION_22) Id3V22.upgrade(header.id, it) else RawFrame(header.id, it) }
            ?.takeIf { wanted == null || it.id in wanted }
    }

    /**
     * A frame's data given its [raw] bytes in the tag: for v2.4, without the 4-byte data length
     * indicator some frames start with, and with unsynchronisation undone. Null if the frame is too
     * short to hold the indicator.
     */
    fun frameBody(
        version: Int,
        formatFlags: Int,
        raw: ByteArray,
        allFramesUnsync: Boolean = false,
    ): ByteArray? {
        val indicated = (formatFlags and V24_DATA_LENGTH_INDICATOR) != 0
        val unsynchronised = allFramesUnsync || (formatFlags and V24_FRAME_UNSYNC) != 0
        return when {
            version != VERSION_24 -> {
                raw
            }

            indicated && raw.size < Int.SIZE_BYTES -> {
                null
            }

            else -> {
                val body = if (indicated) raw.copyOfRange(Int.SIZE_BYTES, raw.size) else raw
                if (unsynchronised) Id3Sync.removeUnsynchronisation(body) else body
            }
        }
    }

    /** Where the frames start after an extended header, or null if the header makes no sense. */
    private fun extendedHeaderEnd(
        content: ByteArray,
        version: Int,
    ): Int? {
        if (content.size < Int.SIZE_BYTES) return null
        // v2.3 stores the size without the size field itself, v2.4 (synchsafe) with it.
        val end =
            if (version ==
                VERSION_23
            ) {
                Int.SIZE_BYTES + ByteIo.readBe32(content, 0)
            } else {
                Id3Sync.unsynchsafe(content, 0)
            }
        return end.takeIf { it in Int.SIZE_BYTES..content.size }
    }
}
