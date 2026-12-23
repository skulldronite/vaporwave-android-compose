package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream

/**
 * Rewrites an MP3's ID3v2 tag as ID3v2.3. The frames this editor has fields for are rebuilt; every
 * other frame of the existing tag (lyrics, comments, composer, ...) and the existing cover art are
 * carried over (see [Id3Reader] for which tags can be read, [Id3Transcode] for the v2.4 text
 * encodings that are converted on the way), and every byte after the old tag (the actual MPEG
 * audio frames) is copied through untouched, so this can never touch the audio itself. Cover art
 * is only replaced when new artwork is supplied.
 */
object Mp3TagWriter {
    private val REPLACED_FRAMES = setOf("TIT2", "TPE1", "TALB", "TPE2", "TCON", "TYER", "TDRC", "TDAT")
    private const val COVER_FRAME = "APIC"
    private const val FRONT_COVER_TYPE = 0x03
    private const val SYNCHSAFE_MASK = 0x7F
    private const val SYNCHSAFE_BITS = 7
    private const val SYNCHSAFE_HIGH_SHIFT = 3 * SYNCHSAFE_BITS
    private const val SYNCHSAFE_MID_SHIFT = 2 * SYNCHSAFE_BITS

    fun rewrite(
        original: ByteArray,
        fields: MetadataFields,
    ): ByteArray {
        val existing = Id3Reader.read(original)
        require(existing.readable) { "The file's existing tag can't be read, so saving would erase it" }
        val frames = ByteArrayOutputStream()

        writeTextFrame(frames, "TIT2", fields.title)
        writeTextFrame(frames, "TPE1", fields.artist)
        writeTextFrame(frames, "TALB", fields.album)
        writeTextFrame(frames, "TPE2", fields.albumArtist)
        writeTextFrame(frames, "TCON", fields.genre)
        writeTextFrame(frames, "TYER", fields.recordingDate)
        if (fields.trackNumber >
            0
        ) {
            writeTextFrame(frames, "TRCK", withTotal(fields.trackNumber, existing.textOf("TRCK")))
        }
        if (fields.discNumber > 0) writeTextFrame(frames, "TPOS", withTotal(fields.discNumber, existing.textOf("TPOS")))
        fields.artworkJpeg?.let { writeApicFrame(frames, it) }
        carryExistingFrames(frames, existing, fields)

        val frameBytes = frames.toByteArray()
        val header =
            "ID3".toByteArray(Charsets.US_ASCII) +
                byteArrayOf(
                    0x03,
                    0x00, // version 2.3.0
                    0x00, // flags
                ) + synchsafe(frameBytes.size)

        // One exactly-sized array, filled directly: going through a ByteArrayOutputStream would hold
        // a second full copy of the file (tens of MB for a long track) while it is built.
        val audioLength = original.size - existing.audioStart
        val result = ByteArray(header.size + frameBytes.size + audioLength)
        header.copyInto(result)
        frameBytes.copyInto(result, header.size)
        original.copyInto(result, header.size + frameBytes.size, existing.audioStart, original.size)
        return result
    }

    private fun carryExistingFrames(
        frames: ByteArrayOutputStream,
        existing: ExistingTag,
        fields: MetadataFields,
    ) {
        // A number is only replaced when there is one to write or the person removed it.
        val replacesTrack = fields.trackNumber > 0 || fields.clearTrackNumber
        val replacesDisc = fields.discNumber > 0 || fields.clearDiscNumber
        for (frame in existing.frames) {
            val replaced =
                when (frame.id) {
                    COVER_FRAME -> fields.artworkJpeg != null
                    "TRCK" -> replacesTrack
                    "TPOS" -> replacesDisc
                    else -> frame.id in REPLACED_FRAMES
                }
            if (!replaced) {
                Id3Transcode.toVersion23(frame.id, frame.body)?.let { body ->
                    writeFrameHeader(frames, frame.id, body.size)
                    frames.write(body)
                }
            }
        }
    }

    private fun ExistingTag.textOf(id: String): String? = frames.find { it.id == id }?.let { decodeText(it.body) }

    private fun decodeText(body: ByteArray): String {
        if (body.size < 2) return ""
        val charset =
            when (body[0].toInt()) {
                1 -> Charsets.UTF_16
                2 -> Charsets.UTF_16BE
                3 -> Charsets.UTF_8
                else -> Charsets.ISO_8859_1
            }
        return String(body, 1, body.size - 1, charset).trimEnd('\u0000')
    }

    /** [number] with the "/total" of the existing value kept, so saving "3" over "3/12" keeps the 12. */
    private fun withTotal(
        number: Int,
        existing: String?,
    ): String {
        val total = existing?.substringAfter('/', "")?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        return if (total != null) "$number/$total" else number.toString()
    }

    private fun writeTextFrame(
        out: ByteArrayOutputStream,
        id: String,
        value: String,
    ) {
        if (value.isBlank()) return
        val encoded = value.toByteArray(Charsets.UTF_16LE)
        // Encoding byte 0x01 = UTF-16 with BOM -- ID3v2.3 has no native UTF-8 frame encoding
        // (that arrived in 2.4), and this is the only 2.3 encoding that safely round-trips
        // non-Latin1 text (accented names, non-English genres, etc).
        val content = byteArrayOf(0x01, 0xFF.toByte(), 0xFE.toByte()) + encoded
        writeFrameHeader(out, id, content.size)
        out.write(content)
    }

    private fun writeApicFrame(
        out: ByteArrayOutputStream,
        jpeg: ByteArray,
    ) {
        val mime = "image/jpeg".toByteArray(Charsets.ISO_8859_1)
        val content = ByteArrayOutputStream()
        content.write(0x00) // text encoding: ISO-8859-1 (mime/description are ASCII-safe)
        content.write(mime)
        content.write(0x00) // mime type terminator
        content.write(FRONT_COVER_TYPE) // picture type: front cover
        content.write(0x00) // empty description, terminator only
        content.write(jpeg)
        val contentBytes = content.toByteArray()
        writeFrameHeader(out, COVER_FRAME, contentBytes.size)
        out.write(contentBytes)
    }

    private fun writeFrameHeader(
        out: ByteArrayOutputStream,
        id: String,
        size: Int,
    ) {
        out.write(id.toByteArray(Charsets.US_ASCII))
        // Plain 32-bit big-endian size in v2.3 (synchsafe sizes are a v2.4-only change).
        ByteIo.writeBe32(out, size)
        out.write(0x00) // flags byte 1
        out.write(0x00) // flags byte 2
    }

    private fun synchsafe(size: Int): ByteArray =
        byteArrayOf(
            ((size ushr SYNCHSAFE_HIGH_SHIFT) and SYNCHSAFE_MASK).toByte(),
            ((size ushr SYNCHSAFE_MID_SHIFT) and SYNCHSAFE_MASK).toByte(),
            ((size ushr SYNCHSAFE_BITS) and SYNCHSAFE_MASK).toByte(),
            (size and SYNCHSAFE_MASK).toByte(),
        )
}
