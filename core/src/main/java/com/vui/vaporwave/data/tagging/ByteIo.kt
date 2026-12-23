package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream

/** Integer reads and writes (big- and little-endian) shared by the container-level tag writers. */
internal object ByteIo {
    private const val UNSIGNED_BYTE_MASK = 0xFF
    private const val THIRD_BYTE_SHIFT = 3 * Byte.SIZE_BITS
    private const val LAST_INT_BYTE = Int.SIZE_BYTES - 1

    fun readBe24(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        ((bytes[offset].toInt() and UNSIGNED_BYTE_MASK) shl Short.SIZE_BITS) or
            ((bytes[offset + 1].toInt() and UNSIGNED_BYTE_MASK) shl Byte.SIZE_BITS) or
            (bytes[offset + 2].toInt() and UNSIGNED_BYTE_MASK)

    fun encodeBe24(value: Int): ByteArray =
        byteArrayOf(
            (value ushr Short.SIZE_BITS).toByte(),
            (value ushr Byte.SIZE_BITS).toByte(),
            value.toByte(),
        )

    fun readBe32(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        ((bytes[offset].toInt() and UNSIGNED_BYTE_MASK) shl THIRD_BYTE_SHIFT) or
            ((bytes[offset + 1].toInt() and UNSIGNED_BYTE_MASK) shl Short.SIZE_BITS) or
            ((bytes[offset + 2].toInt() and UNSIGNED_BYTE_MASK) shl Byte.SIZE_BITS) or
            (bytes[offset + LAST_INT_BYTE].toInt() and UNSIGNED_BYTE_MASK)

    fun readLe32(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        (bytes[offset].toInt() and UNSIGNED_BYTE_MASK) or
            ((bytes[offset + 1].toInt() and UNSIGNED_BYTE_MASK) shl Byte.SIZE_BITS) or
            ((bytes[offset + 2].toInt() and UNSIGNED_BYTE_MASK) shl Short.SIZE_BITS) or
            ((bytes[offset + LAST_INT_BYTE].toInt() and UNSIGNED_BYTE_MASK) shl THIRD_BYTE_SHIFT)

    fun readBe64(
        bytes: ByteArray,
        offset: Int,
    ): Long {
        var value = 0L
        for (i in 0 until Long.SIZE_BYTES) {
            value = (value shl Byte.SIZE_BITS) or (bytes[offset + i].toLong() and UNSIGNED_BYTE_MASK.toLong())
        }
        return value
    }

    fun writeBe32(
        out: ByteArrayOutputStream,
        n: Int,
    ) {
        out.write((n ushr THIRD_BYTE_SHIFT) and UNSIGNED_BYTE_MASK)
        out.write((n ushr Short.SIZE_BITS) and UNSIGNED_BYTE_MASK)
        out.write((n ushr Byte.SIZE_BITS) and UNSIGNED_BYTE_MASK)
        out.write(n and UNSIGNED_BYTE_MASK)
    }

    fun writeLe32(
        out: ByteArrayOutputStream,
        n: Int,
    ) {
        out.write(n and UNSIGNED_BYTE_MASK)
        out.write((n ushr Byte.SIZE_BITS) and UNSIGNED_BYTE_MASK)
        out.write((n ushr Short.SIZE_BITS) and UNSIGNED_BYTE_MASK)
        out.write((n ushr THIRD_BYTE_SHIFT) and UNSIGNED_BYTE_MASK)
    }

    fun writeLe32At(
        bytes: ByteArray,
        offset: Int,
        n: Int,
    ) {
        bytes[offset] = (n and UNSIGNED_BYTE_MASK).toByte()
        bytes[offset + 1] = ((n ushr Byte.SIZE_BITS) and UNSIGNED_BYTE_MASK).toByte()
        bytes[offset + 2] = ((n ushr Short.SIZE_BITS) and UNSIGNED_BYTE_MASK).toByte()
        bytes[offset + LAST_INT_BYTE] = ((n ushr THIRD_BYTE_SHIFT) and UNSIGNED_BYTE_MASK).toByte()
    }

    fun writeBe32At(
        bytes: ByteArray,
        offset: Int,
        n: Int,
    ) {
        bytes[offset] = ((n ushr THIRD_BYTE_SHIFT) and UNSIGNED_BYTE_MASK).toByte()
        bytes[offset + 1] = ((n ushr Short.SIZE_BITS) and UNSIGNED_BYTE_MASK).toByte()
        bytes[offset + 2] = ((n ushr Byte.SIZE_BITS) and UNSIGNED_BYTE_MASK).toByte()
        bytes[offset + LAST_INT_BYTE] = (n and UNSIGNED_BYTE_MASK).toByte()
    }

    fun writeBe64At(
        bytes: ByteArray,
        offset: Int,
        n: Long,
    ) {
        for (i in 0 until Long.SIZE_BYTES) {
            bytes[offset + i] =
                ((n ushr (Byte.SIZE_BITS * (Long.SIZE_BYTES - 1 - i))) and UNSIGNED_BYTE_MASK.toLong()).toByte()
        }
    }
}
