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
        val text = """[ti:Song]
[ar:Artist]

[00:01.00]
[00:02.00]  Real  """
        val lines = LrcParser.parse(text)
        assertEquals(1, lines.size)
        assertEquals("Real", lines.single().text)
    }

    @Test
    fun parse_emptyInputGivesNoLines() {
        assertTrue(LrcParser.parse("").isEmpty())
    }

    @Test
    fun parse_acceptsOneAndThreeDigitMinutes() {
        val lines = LrcParser.parse("[1:05.00]short\n[100:00.00]long")
        assertEquals(listOf(65_000L, 6_000_000L), lines.map { it.timestampMs })
    }

    @Test
    fun parse_appliesTheOffsetTag() {
        // A positive offset makes the lyrics appear sooner; nothing goes below zero.
        val lines = LrcParser.parse("[offset:+500]\n[00:01.00]a\n[00:00.20]b")
        assertEquals(listOf(0L, 500L), lines.map { it.timestampMs })
    }

    @Test
    fun parse_preservesTimeTagsInsideLyricText() {
        val lines = LrcParser.parse("  [00:01]Look at [01:23] on the clock")

        assertEquals(1_000L, lines.single().timestampMs)
        assertEquals("Look at [01:23] on the clock", lines.single().text)
    }

    @Test
    fun parse_saturatesAnOffsetThatWouldOverflow() {
        val lines = LrcParser.parse("[offset:${Long.MIN_VALUE}]\n[00:01]Later")

        assertEquals(Long.MAX_VALUE, lines.single().timestampMs)
    }
}
