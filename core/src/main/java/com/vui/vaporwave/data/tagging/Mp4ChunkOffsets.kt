package com.vui.vaporwave.data.tagging

/** Patches absolute sample offsets after replacing moov metadata. */
internal object Mp4ChunkOffsets {
    // Version, flags and the entry count.
    private const val TABLE_HEADER_BYTES = 2 * Int.SIZE_BYTES
    private val SAMPLE_TABLE_CONTAINERS = setOf("trak", "mdia", "minf", "stbl")

    /**
     * Finds every stco/co64 box nested under moov and rewrites any entry whose original absolute
     * offset fell at or after the old end of moov, i.e. anything living in the region that just
     * shifted by [delta].
     */
    fun patch(
        moovRest: ByteArray,
        original: ByteArray,
        moov: Mp4Box,
        udta: Mp4Box?,
        delta: Int,
    ) {
        if (delta == 0) return
        val tables = mutableListOf<Mp4Box>()
        collectSampleTables(original, moov.contentStart, moov.contentEnd, tables)
        for (table in tables) {
            val localStart = translateToMoovRest(table.contentStart, moov, udta)
            val length = table.contentEnd - table.contentStart
            when (table.type) {
                "stco" -> {
                    patchStco(
                        moovRest,
                        localStart,
                        entryCount(moovRest, localStart, length, Int.SIZE_BYTES),
                        moov,
                        delta,
                    )
                }

                "co64" -> {
                    patchCo64(
                        moovRest,
                        localStart,
                        entryCount(moovRest, localStart, length, Long.SIZE_BYTES),
                        moov,
                        delta,
                    )
                }
            }
        }
    }

    private fun collectSampleTables(
        original: ByteArray,
        start: Int,
        end: Int,
        out: MutableList<Mp4Box>,
    ) {
        for (child in Mp4Boxes.parse(original, start, end)) {
            if (child.type == "stco" || child.type == "co64") {
                out.add(child)
            } else if (child.type in SAMPLE_TABLE_CONTAINERS) {
                collectSampleTables(original, child.contentStart, child.contentEnd, out)
            }
        }
    }

    /**
     * Maps an absolute offset in the original file that falls inside moov's content to its
     * position in the spliced buffer built in [rewrite] (moov's content with udta cut out). Never
     * called for an offset inside udta itself, since udta can't contain a sample table.
     */
    private fun translateToMoovRest(
        originalAbsoluteOffset: Int,
        moov: Mp4Box,
        udta: Mp4Box?,
    ): Int {
        if (udta == null || originalAbsoluteOffset < udta.totalStart) {
            return originalAbsoluteOffset - moov.contentStart
        }
        return originalAbsoluteOffset - udta.totalEnd + (udta.totalStart - moov.contentStart)
    }

    /** The number of entries in a sample table, checked against the room the table actually has for them. */
    private fun entryCount(
        buffer: ByteArray,
        contentStart: Int,
        length: Int,
        entryBytes: Int,
    ): Int {
        check(length >= TABLE_HEADER_BYTES) { "Damaged MP4 sample table" }
        val count = ByteIo.readBe32(buffer, contentStart + Int.SIZE_BYTES)
        check(count in 0..(length - TABLE_HEADER_BYTES) / entryBytes) { "Damaged MP4 sample table" }
        return count
    }

    private fun patchStco(
        buffer: ByteArray,
        contentStart: Int,
        entries: Int,
        moov: Mp4Box,
        delta: Int,
    ) {
        var pos = contentStart + TABLE_HEADER_BYTES
        repeat(entries) {
            val value = ByteIo.readBe32(buffer, pos)
            if (value >= moov.totalEnd) ByteIo.writeBe32At(buffer, pos, value + delta)
            pos += Int.SIZE_BYTES
        }
    }

    private fun patchCo64(
        buffer: ByteArray,
        contentStart: Int,
        entries: Int,
        moov: Mp4Box,
        delta: Int,
    ) {
        var pos = contentStart + TABLE_HEADER_BYTES
        repeat(entries) {
            val value = ByteIo.readBe64(buffer, pos)
            if (value >= moov.totalEnd) ByteIo.writeBe64At(buffer, pos, value + delta)
            pos += Long.SIZE_BYTES
        }
    }
}
