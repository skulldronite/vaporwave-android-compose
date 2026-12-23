package com.vui.vaporwave.data.tagging

/** The two ways ID3v2 avoids byte patterns that look like MPEG sync: synchsafe sizes and unsynchronisation. */
internal object Id3Sync {
    private const val BYTE_MASK = 0xFF
    private const val SYNCHSAFE_MASK = 0x7F
    private const val SYNCHSAFE_BITS = 7
    private const val SYNCHSAFE_HIGH_SHIFT = 3 * SYNCHSAFE_BITS
    private const val SYNCHSAFE_MID_SHIFT = 2 * SYNCHSAFE_BITS

    /** Undoes unsynchronisation: every FF 00 pair stands for a single FF. */
    fun removeUnsynchronisation(bytes: ByteArray): ByteArray {
        val out = ByteArray(bytes.size)
        var length = 0
        var i = 0
        while (i < bytes.size) {
            out[length++] = bytes[i]
            if (bytes[i] == BYTE_MASK.toByte() && i + 1 < bytes.size && bytes[i + 1].toInt() == 0) i++
            i++
        }
        return out.copyOf(length)
    }

    fun unsynchsafe(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        ((bytes[offset].toInt() and SYNCHSAFE_MASK) shl SYNCHSAFE_HIGH_SHIFT) or
            ((bytes[offset + 1].toInt() and SYNCHSAFE_MASK) shl SYNCHSAFE_MID_SHIFT) or
            ((bytes[offset + 2].toInt() and SYNCHSAFE_MASK) shl SYNCHSAFE_BITS) or
            (bytes[offset + Int.SIZE_BYTES - 1].toInt() and SYNCHSAFE_MASK)
}
