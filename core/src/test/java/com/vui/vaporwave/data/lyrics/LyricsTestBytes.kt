package com.vui.vaporwave.data.lyrics

internal fun be32(n: Int) = byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())

internal fun synchsafe(size: Int) =
    byteArrayOf(
        ((size ushr 21) and 0x7F).toByte(),
        ((size ushr 14) and 0x7F).toByte(),
        ((size ushr 7) and 0x7F).toByte(),
        (size and 0x7F).toByte(),
    )

internal fun readLyrics(
    bytes: ByteArray,
    badge: String,
) = EmbeddedLyricsReader.read(ByteArraySource(bytes), badge)
