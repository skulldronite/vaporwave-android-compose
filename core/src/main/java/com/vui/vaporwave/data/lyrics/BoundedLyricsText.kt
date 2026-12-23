package com.vui.vaporwave.data.lyrics

import java.io.InputStream
import java.io.PushbackInputStream
import java.io.Reader

// Sidecar lyrics are text, not audio: reject an accidental or hostile enormous file before parsing.
private const val MAX_LYRICS_CHARACTERS = 1_048_576
private const val READ_BUFFER_CHARACTERS = 4_096
private const val BOM_BYTES = 3
private val BYTE_ORDER_MARKS =
    listOf(
        listOf(0xEF, 0xBB, 0xBF).map(Int::toByte) to Charsets.UTF_8,
        listOf(0xFF, 0xFE).map(Int::toByte) to Charsets.UTF_16LE,
        listOf(0xFE, 0xFF).map(Int::toByte) to Charsets.UTF_16BE,
    )

/** Decodes a lyrics file as its byte-order mark says (UTF-8 when it has none) and drops the mark. */
internal fun InputStream.readLyricsText(): String? {
    val input = PushbackInputStream(this, BOM_BYTES)
    val start = ByteArray(BOM_BYTES)
    var read = 0
    while (read < BOM_BYTES) {
        val count = input.read(start, read, BOM_BYTES - read)
        if (count < 0) break
        read += count
    }
    val mark = BYTE_ORDER_MARKS.firstOrNull { (bytes, _) -> start.take(minOf(read, bytes.size)) == bytes }
    val skipped = mark?.first?.size ?: 0
    input.unread(start, skipped, read - skipped)
    return input.reader(mark?.second ?: Charsets.UTF_8).readLyricsText()
}

internal fun Reader.readLyricsText(maxCharacters: Int = MAX_LYRICS_CHARACTERS): String? {
    require(maxCharacters >= 0)
    val text = StringBuilder()
    val buffer = CharArray(READ_BUFFER_CHARACTERS)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size.toLong(), maxCharacters.toLong() - text.length + 1).toInt())
        if (count < 0) return text.toString()
        if (count > maxCharacters - text.length) return null
        text.append(buffer, 0, count)
    }
}
