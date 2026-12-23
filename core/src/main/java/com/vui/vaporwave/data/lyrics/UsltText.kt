package com.vui.vaporwave.data.lyrics

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** Decodes the body of an ID3v2 `USLT` frame: an encoding byte, a language, a description, then the lyrics. */
internal object UsltText {
    private const val BYTE_MASK = 0xFF
    private const val TEXT_OFFSET = 4
    private const val MIN_BYTES = 5
    private const val UTF_16_WITH_BOM = 1
    private const val UTF_16_BIG_ENDIAN = 2
    private const val UTF_8 = 3

    fun parse(body: ByteArray): String? {
        if (body.size < MIN_BYTES) return null
        val encoding = body[0].toInt() and BYTE_MASK
        // 3-byte language code follows the encoding byte, then a (possibly empty) description
        // string terminated by null (or double-null for the UTF-16 encodings) before the lyrics.
        val terminatorWidth = if (encoding == UTF_16_WITH_BOM || encoding == UTF_16_BIG_ENDIAN) 2 else 1
        val lyricsStart = skipTerminatedString(body, TEXT_OFFSET, terminatorWidth)
        // A stray NUL after the text is not whitespace to trim().
        return decode(body, lyricsStart, encoding)
            .trim { it.isWhitespace() || it == '\u0000' }
            .takeIf { it.isNotEmpty() }
    }

    private fun skipTerminatedString(
        bytes: ByteArray,
        start: Int,
        terminatorWidth: Int,
    ): Int {
        var pos = start
        while (pos + terminatorWidth <= bytes.size) {
            val terminates =
                bytes[pos] == 0.toByte() &&
                    (terminatorWidth == 1 || bytes[pos + 1] == 0.toByte())
            if (terminates) return pos + terminatorWidth
            pos += terminatorWidth
        }
        return bytes.size
    }

    private fun decode(
        bytes: ByteArray,
        start: Int,
        encoding: Int,
    ): String {
        val length = (bytes.size - start).coerceAtLeast(0)
        return when {
            length == 0 -> ""

            // Charsets.UTF_16 reads the byte-order mark itself.
            encoding == UTF_16_WITH_BOM -> String(bytes, start, length, Charsets.UTF_16)

            encoding == UTF_16_BIG_ENDIAN -> String(bytes, start, length, Charsets.UTF_16BE)

            encoding == UTF_8 -> String(bytes, start, length, Charsets.UTF_8)

            else -> latin1OrUtf8(bytes, start)
        }
    }

    // Many taggers write UTF-8 text but label it ISO-8859-1. Text that is valid UTF-8 and has
    // non-ASCII bytes is almost certainly that (genuine Latin-1 text is very rarely valid UTF-8).
    private fun latin1OrUtf8(
        bytes: ByteArray,
        start: Int,
    ): String {
        val utf8 =
            try {
                Charsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, start, bytes.size - start))
                    .toString()
            } catch (_: CharacterCodingException) {
                null
            }
        return utf8 ?: String(bytes, start, bytes.size - start, Charsets.ISO_8859_1)
    }
}
