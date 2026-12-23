package com.vui.vaporwave.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsDecodingTest {
    private fun decode(bytes: ByteArray) = bytes.inputStream().readLyricsText()

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `a UTF-8 mark is not part of the first line`() {
        assertEquals("[00:01]a", decode(bytes(0xEF, 0xBB, 0xBF) + "[00:01]a".toByteArray()))
    }

    @Test
    fun `UTF-16 files are decoded by their mark`() {
        assertEquals("ab", decode(bytes(0xFF, 0xFE) + "ab".toByteArray(Charsets.UTF_16LE)))
        assertEquals("ab", decode(bytes(0xFE, 0xFF) + "ab".toByteArray(Charsets.UTF_16BE)))
    }

    @Test
    fun `text without a mark is kept whole, however short`() {
        assertEquals("a", decode("a".toByteArray()))
        assertEquals("", decode(ByteArray(0)))
        assertEquals("words", decode("words".toByteArray()))
    }

    @Test
    fun `word times of enhanced LRC are not shown`() {
        val line = LrcParser.parse("[00:01.00]<00:01.00>Hello <00:01.50>world").single()
        assertEquals("Hello world", line.text)
    }

    @Test
    fun `a leading mark does not lose the first line`() {
        assertEquals(1, LrcParser.parse("\uFEFF[00:01.00]a").size)
    }
}
