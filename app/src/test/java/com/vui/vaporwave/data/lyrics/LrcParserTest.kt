package com.vui.vaporwave.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parse_readsTimestampsInMilliseconds() {
        val lines = LrcParser.parse("[01:02.50]Hello\n[00:05]World")
        assertEquals(listOf(5_000L, 62_500L), lines.map { it.timestampMs })
        assertEquals(listOf("World", "Hello"), lines.map { it.text })
    }

    @Test
    fun parse_scalesFractionByItsLength() {
        assertEquals(500L, LrcParser.parse("[00:00.5]a").single().timestampMs)
        assertEquals(550L, LrcParser.parse("[00:00.55]a").single().timestampMs)
        assertEquals(555L, LrcParser.parse("[00:00.555]a").single().timestampMs)
    }

    @Test
    fun parse_repeatsALineForEveryLeadingTimeTag() {
        val lines = LrcParser.parse("[00:10.00][00:30.00]Chorus")
        assertEquals(listOf(10_000L, 30_000L), lines.map { it.timestampMs })
        assertTrue(lines.all { it.text == "Chorus" })
    }

    @Test
    fun parse_ignoresMetadataTagsBlankLinesAndEmptyLyrics() {
        val text = "[ti:Song]\n[ar:Artist]\n\n[00:01.00]\n[00:02.00]  Real  "
        val lines = LrcParser.parse(text)
        assertEquals(1, lines.size)
        assertEquals("Real", lines.single().text)
    }

    @Test
    fun parse_emptyInputGivesNoLines() {
        assertTrue(LrcParser.parse("").isEmpty())
    }
}
