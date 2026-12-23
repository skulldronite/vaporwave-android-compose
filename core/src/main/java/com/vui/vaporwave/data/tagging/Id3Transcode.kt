package com.vui.vaporwave.data.tagging

import java.io.ByteArrayOutputStream

/**
 * ID3v2.3 has only two Unicode text encodings (UTF-16 with a byte order mark, and Latin-1), while
 * v2.4 added UTF-16BE and UTF-8. A v2.4 frame carried into a v2.3 tag as-is would show garbage in
 * strict readers, so frames that use the v2.4-only encodings are converted to UTF-16 here.
 */
internal object Id3Transcode {
    private const val ENC_UTF16 = 1
    private const val ENC_UTF16BE = 2
    private const val ENC_UTF8 = 3

    // Bytes between the encoding byte and the description: the three-letter language of COMM/USLT.
    private const val LANGUAGE_BYTES = 3
    private const val UTF16_LE_BOM_FIRST = 0xFF
    private const val UTF16_LE_BOM_SECOND = 0xFE

    /** [body] of the frame [id] in a form a v2.3 reader understands, or null if it is too short to convert. */
    fun toVersion23(
        id: String,
        body: ByteArray,
    ): ByteArray? =
        when (body.firstOrNull()?.toInt()) {
            ENC_UTF16BE -> convert(id, body, ENC_UTF16BE)
            ENC_UTF8 -> convert(id, body, ENC_UTF8)
            else -> body
        }

    private fun convert(
        id: String,
        body: ByteArray,
        encoding: Int,
    ): ByteArray? =
        when {
            id == "APIC" -> convertPicture(body, encoding)
            id == "COMM" || id == "USLT" -> convertWithDescription(body, encoding, 1 + LANGUAGE_BYTES)
            id == "TXXX" -> convertWithDescription(body, encoding, 1)
            id.startsWith("T") -> convertText(body, encoding)
            else -> body
        }

    private fun charsetOf(encoding: Int) = if (encoding == ENC_UTF16BE) Charsets.UTF_16BE else Charsets.UTF_8

    // v2.4 separates several values with a NUL; v2.3 readers expect them joined with "/".
    private fun convertText(
        body: ByteArray,
        encoding: Int,
    ): ByteArray {
        val text =
            String(body, 1, body.size - 1, charsetOf(encoding))
                .split('\u0000')
                .filter {
                    it.isNotEmpty()
                }.joinToString("/")
        val out = ByteArrayOutputStream()
        out.write(ENC_UTF16)
        writeUtf16(out, text)
        return out.toByteArray()
    }

    private fun convertWithDescription(
        body: ByteArray,
        encoding: Int,
        textStart: Int,
    ): ByteArray? {
        if (body.size < textStart) return null
        val terminator = terminatorAt(body, textStart, encoding)
        val charset = charsetOf(encoding)
        val description = String(body, textStart, terminator - textStart, charset)
        val value =
            if (terminator + terminatorLength(encoding) <= body.size) {
                String(
                    body,
                    terminator + terminatorLength(encoding),
                    body.size - terminator - terminatorLength(encoding),
                    charset,
                ).trimEnd('\u0000')
            } else {
                ""
            }
        val out = ByteArrayOutputStream()
        out.write(ENC_UTF16)
        out.write(body, 1, textStart - 1)
        writeUtf16(out, description)
        out.write(0)
        out.write(0)
        writeUtf16(out, value)
        return out.toByteArray()
    }

    // Picture: encoding, MIME type (Latin-1, NUL-ended), picture type, description, image data.
    private fun convertPicture(
        body: ByteArray,
        encoding: Int,
    ): ByteArray? {
        val mimeEnd = body.indexOfByte(0, from = 1)
        val descriptionStart = mimeEnd + 2
        if (mimeEnd < 0 || descriptionStart > body.size) return null
        val terminator = terminatorAt(body, descriptionStart, encoding)
        val dataStart = (terminator + terminatorLength(encoding)).coerceAtMost(body.size)
        val description = String(body, descriptionStart, terminator - descriptionStart, charsetOf(encoding))
        val out = ByteArrayOutputStream()
        out.write(ENC_UTF16)
        out.write(body, 1, descriptionStart - 1)
        writeUtf16(out, description)
        out.write(0)
        out.write(0)
        out.write(body, dataStart, body.size - dataStart)
        return out.toByteArray()
    }

    private fun terminatorLength(encoding: Int) = if (encoding == ENC_UTF16BE) 2 else 1

    /** Where the NUL that ends the string starting at [from] sits (the end of [body] if there is none). */
    private fun terminatorAt(
        body: ByteArray,
        from: Int,
        encoding: Int,
    ): Int {
        val wide = encoding == ENC_UTF16BE
        val stride = if (wide) 2 else 1
        val end = if (wide) body.size - 1 else body.size
        var i = from
        while (i < end) {
            if (body[i].toInt() == 0 && (!wide || body[i + 1].toInt() == 0)) return i
            i += stride
        }
        return body.size
    }

    private fun ByteArray.indexOfByte(
        value: Int,
        from: Int,
    ): Int {
        for (i in from until size) if (this[i].toInt() == value) return i
        return -1
    }

    private fun writeUtf16(
        out: ByteArrayOutputStream,
        text: String,
    ) {
        out.write(UTF16_LE_BOM_FIRST)
        out.write(UTF16_LE_BOM_SECOND)
        out.write(text.toByteArray(Charsets.UTF_16LE))
    }
}
