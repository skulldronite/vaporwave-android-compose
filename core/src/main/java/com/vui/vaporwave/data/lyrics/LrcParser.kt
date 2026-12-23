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
    private const val MILLIS_DIGITS = 3
    private val timeTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetTagRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    // The per-word times of "enhanced" LRC, which are not part of the words.
    private val wordTimeTagRegex = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")

    fun parse(text: String): List<LyricLine> {
        val offsetMs =
            offsetTagRegex
                .find(text)
                ?.groupValues
                ?.get(1)
                ?.toLongOrNull() ?: 0L
        val lines = mutableListOf<LyricLine>()
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trimStart { it.isWhitespace() || it == '\uFEFF' }
            val matches = leadingTimeTags(line)
            if (matches.isEmpty()) return@forEach

            val lyricText =
                line
                    .substring(matches.last().range.last + 1)
                    .replace(wordTimeTagRegex, "")
                    .trim()
            if (lyricText.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fractionMs = fractionMillis(match.groupValues[3])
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

    // The digits after the seconds are tenths, hundredths or thousandths, going by how many there are.
    private fun fractionMillis(fraction: String): Long =
        fraction.padEnd(MILLIS_DIGITS, '0').take(MILLIS_DIGITS).toLong()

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
