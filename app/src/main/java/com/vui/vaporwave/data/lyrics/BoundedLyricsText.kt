package com.vui.vaporwave.data.lyrics

import java.io.Reader

// Sidecar lyrics are text, not audio: reject an accidental or hostile enormous file before parsing.
private const val MAX_LYRICS_CHARACTERS = 1_048_576
private const val READ_BUFFER_CHARACTERS = 4_096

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
