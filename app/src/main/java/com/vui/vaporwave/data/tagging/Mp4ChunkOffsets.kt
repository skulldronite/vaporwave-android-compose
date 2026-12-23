package com.vui.vaporwave.data.tagging

/** Patches absolute sample offsets after replacing moov metadata. */
internal object Mp4ChunkOffsets {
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
            when (table.type) {
                "stco" -> patchStco(moovRest, localStart, moov.totalEnd, delta)
                "co64" -> patchCo64(moovRest, localStart, moov.totalEnd, delta)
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

    private fun patchStco(
        buffer: ByteArray,
        contentStart: Int,
        moovOriginalEnd: Int,
        delta: Int,
    ) {
        val entryCount = ByteIo.readBe32(buffer, contentStart + Int.SIZE_BYTES)
        var pos = contentStart + 2 * Int.SIZE_BYTES
        repeat(entryCount) {
            val value = ByteIo.readBe32(buffer, pos)
            if (value >= moovOriginalEnd) ByteIo.writeBe32At(buffer, pos, value + delta)
            pos += Int.SIZE_BYTES
        }
    }

    private fun patchCo64(
        buffer: ByteArray,
        contentStart: Int,
        moovOriginalEnd: Int,
        delta: Int,
    ) {
        val entryCount = ByteIo.readBe32(buffer, contentStart + Int.SIZE_BYTES)
        var pos = contentStart + 2 * Int.SIZE_BYTES
        repeat(entryCount) {
            val value = ByteIo.readBe64(buffer, pos)
            if (value >= moovOriginalEnd) ByteIo.writeBe64At(buffer, pos, value + delta)
            pos += Long.SIZE_BYTES
        }
    }
}
