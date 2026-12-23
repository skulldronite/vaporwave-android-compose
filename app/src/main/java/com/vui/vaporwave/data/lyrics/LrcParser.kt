package com.vui.vaporwave.data.lyrics

import com.vui.vaporwave.model.LyricLine

/**
 * Parses standard .lrc synced-lyrics text: lines of `[mm:ss.xx]lyric text`, optionally with
 * multiple leading time tags sharing one line of text (e.g. a repeated chorus). An `[offset:ms]`
 * tag shifts every line (a positive offset makes the lyrics appear sooner); other non-time
 * metadata tags (`[ti:...]`, `[ar:...]`, etc.) are ignored since they never match the digit-only
 * time-tag pattern.
 */
object LrcParser {
    private val timeTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetTagRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(text: String): List<LyricLine> {
        val offsetMs =
            offsetTagRegex
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.toLongOrNull() ?: 0L
        val lines = mutableListOf<LyricLine>()
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trimStart()
            val matches = leadingTimeTags(line)
            if (matches.isEmpty()) return@forEach

            val lyricText = line.substring(matches.last().range.last + 1).trim()
            if (lyricText.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fraction = match.groupValues[3]
                val fractionMs =
                    when (fraction.length) {
                        0 -> 0L
                        1 -> fraction.toLong() * 100L
                        2 -> fraction.toLong() * 10L
                        else -> fraction.take(3).toLong()
                    }
                val unshifted = minutes * 60_000L + seconds * 1000L + fractionMs
                val timestampMs =
                    if (offsetMs < 0 && unshifted > Long.MAX_VALUE + offsetMs) {
                        Long.MAX_VALUE
                    } else {
                        (unshifted - offsetMs).coerceAtLeast(0L)
                    }
                lines.add(LyricLine(timestampMs = timestampMs, text = lyricText))
            }
        }
        return lines.sortedBy { it.timestampMs }
    }

    private fun leadingTimeTags(line: String): List<MatchResult> =
        buildList {
            var position = 0
            while (true) {
                val match = timeTagRegex.matchAt(line, position) ?: break
                add(match)
                position = match.range.last + 1
            }
        }
}
