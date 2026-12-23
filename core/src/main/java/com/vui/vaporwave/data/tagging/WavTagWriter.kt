package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream

/**
 * Rewrites a WAV file's RIFF "LIST/INFO" chunk (title, artist, album, genre, date, track number).
 * Every other chunk (fmt, data, and anything else) is copied through byte-for-byte in its original
 * order, and the new INFO chunk is placed right after the `fmt ` chunk. INFO entries this editor
 * has no field for (comment, software, copyright, ...) are carried over.
 *
 * A chunk whose size runs past the end of the file (a cut-off file, or a streamed WAV that left
 * 0xFFFFFFFF as the `data` size) is the last one: it is copied as it is, never dropped.
 *
 * Disc number and embedded artwork have no widely supported slot in a plain RIFF WAVE file, so they
 * are left untouched rather than written into a nonstandard chunk that most software never reads.
 */
object WavTagWriter {
    private const val RIFF_HEADER_BYTES = 12
    private const val CHUNK_HEADER_BYTES = 8
    private const val ID_BYTES = 4
    private const val WAVE_ID_OFFSET = 8
    private const val UNSIGNED_SIZE_MASK = 0xFFFF_FFFFL

    // Written from the editor's fields, so an old entry of the same id is replaced. ITRK is only
    // replaced when there is a track number to write or the person removed it.
    private val EDITED_IDS = setOf("INAM", "IART", "IPRD", "IGNR", "ICRD")
    private const val TRACK_ID = "ITRK"

    /** [start] up to [end] in the original file, header and padding included. */
    private class Chunk(
        val id: String,
        val start: Int,
        val end: Int,
    )

    fun rewrite(
        original: ByteArray,
        fields: MetadataFields,
    ): ByteArray {
        require(
            original.size >= RIFF_HEADER_BYTES &&
                ascii(original, 0) == "RIFF" &&
                ascii(original, WAVE_ID_OFFSET) == "WAVE",
        ) { "Not a WAV file" }

        val chunks = chunksOf(original)
        val oldInfo = chunks.filter { isInfoList(original, it) }
        val others = chunks - oldInfo.toSet()
        val info = buildInfoChunk(fields, original, oldInfo)

        // After `fmt `, but never after the last chunk, which may be cut off.
        val fmtIndex = others.indexOfFirst { it.id == "fmt " }
        val infoAt = if (fmtIndex in 0 until others.lastIndex) fmtIndex + 1 else 0

        val total = RIFF_HEADER_BYTES.toLong() + others.sumOf { (it.end - it.start).toLong() } + (info?.size ?: 0)
        if (total > Int.MAX_VALUE) throw UnsupportedOperationException("file is too large to edit")
        val out = ByteArray(total.toInt())
        System.arraycopy(original, 0, out, 0, ID_BYTES)
        ByteIo.writeLe32At(out, ID_BYTES, out.size - CHUNK_HEADER_BYTES)
        System.arraycopy(original, WAVE_ID_OFFSET, out, WAVE_ID_OFFSET, ID_BYTES)
        var position = RIFF_HEADER_BYTES

        fun put(
            source: ByteArray,
            from: Int,
            to: Int,
        ) {
            System.arraycopy(source, from, out, position, to - from)
            position += to - from
        }
        others.forEachIndexed { index, chunk ->
            if (index == infoAt && info != null) put(info, 0, info.size)
            put(original, chunk.start, chunk.end)
        }
        if (infoAt == others.size && info != null) put(info, 0, info.size)
        return out
    }

    private fun chunksOf(original: ByteArray): List<Chunk> {
        val chunks = mutableListOf<Chunk>()
        var offset = RIFF_HEADER_BYTES.toLong()
        while (offset + CHUNK_HEADER_BYTES <= original.size) {
            val start = offset.toInt()
            val dataSize = ByteIo.readLe32(original, start + ID_BYTES).toLong() and UNSIGNED_SIZE_MASK
            val end = offset + CHUNK_HEADER_BYTES + dataSize + (dataSize and 1)
            if (end > original.size) {
                chunks.add(Chunk(ascii(original, start), start, original.size))
                break
            }
            chunks.add(Chunk(ascii(original, start), start, end.toInt()))
            offset = end
        }
        return chunks
    }

    private fun isInfoList(
        original: ByteArray,
        chunk: Chunk,
    ) = chunk.id == "LIST" &&
        chunk.start + RIFF_HEADER_BYTES <= chunk.end &&
        ascii(original, chunk.start + CHUNK_HEADER_BYTES) == "INFO"

    private fun buildInfoChunk(
        fields: MetadataFields,
        original: ByteArray,
        oldInfo: List<Chunk>,
    ): ByteArray? {
        val subChunks = ByteArrayOutputStream()

        fun addSub(
            id: String,
            value: String,
        ) {
            if (value.isBlank()) return
            val bytes = value.toByteArray(Charsets.UTF_8) + byteArrayOf(0) // null-terminated
            subChunks.write(id.toByteArray(Charsets.US_ASCII))
            ByteIo.writeLe32(subChunks, bytes.size)
            subChunks.write(bytes)
            if (bytes.size and 1 == 1) subChunks.write(0) // pad to even
        }
        addSub("INAM", fields.title)
        addSub("IART", fields.artist)
        addSub("IPRD", fields.album)
        addSub("IGNR", fields.genre)
        addSub("ICRD", fields.recordingDate)
        if (fields.trackNumber > 0) addSub(TRACK_ID, fields.trackNumber.toString())

        val replaced = if (fields.trackNumber > 0 || fields.clearTrackNumber) EDITED_IDS + TRACK_ID else EDITED_IDS
        oldInfo.forEach { chunk -> carryOver(original, chunk, replaced, subChunks) }

        if (subChunks.size() == 0) return null
        val subBytes = subChunks.toByteArray()
        val listContentSize = ID_BYTES + subBytes.size // "INFO" + sub-chunks
        val out = ByteArrayOutputStream(CHUNK_HEADER_BYTES + listContentSize)
        out.write("LIST".toByteArray(Charsets.US_ASCII))
        ByteIo.writeLe32(out, listContentSize)
        out.write("INFO".toByteArray(Charsets.US_ASCII))
        out.write(subBytes)
        return out.toByteArray()
    }

    /** Copies the entries of an old INFO chunk whose id is not in [replaced] into [out]. */
    private fun carryOver(
        original: ByteArray,
        chunk: Chunk,
        replaced: Set<String>,
        out: ByteArrayOutputStream,
    ) {
        var offset = chunk.start.toLong() + RIFF_HEADER_BYTES
        while (offset + CHUNK_HEADER_BYTES <= chunk.end) {
            val start = offset.toInt()
            val dataSize = ByteIo.readLe32(original, start + ID_BYTES).toLong() and UNSIGNED_SIZE_MASK
            val end = minOf(offset + CHUNK_HEADER_BYTES + dataSize + (dataSize and 1), chunk.end.toLong()).toInt()
            if (ascii(original, start) !in replaced) out.write(original, start, end - start)
            offset = end.toLong()
        }
    }

    private fun ascii(
        bytes: ByteArray,
        offset: Int,
    ) = String(bytes, offset, ID_BYTES, Charsets.US_ASCII)
}
