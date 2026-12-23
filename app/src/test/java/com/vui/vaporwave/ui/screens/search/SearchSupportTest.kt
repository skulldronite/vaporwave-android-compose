package com.vui.vaporwave.ui.screens.search

import com.vui.vaporwave.model.track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSupportTest {
    private fun closest(
        query: String,
        vararg tracks: com.vui.vaporwave.model.AudioTrack,
    ) = findClosestMatch(tracks.toList(), query)?.id

    @Test
    fun anExactTitleBeatsAPrefixWhichBeatsAContainsWhichBeatsAnArtistMatch() {
        val artistOnly = track(1, title = "Other", artist = "Echo")
        val contains = track(2, title = "The Echo")
        val prefix = track(3, title = "Echo Park")
        val exact = track(4, title = "echo")

        assertEquals(4L, closest("Echo", artistOnly, contains, prefix, exact))
        assertEquals(3L, closest("Echo", artistOnly, contains, prefix))
        assertEquals(2L, closest("Echo", artistOnly, contains))
        assertEquals(1L, closest("Echo", artistOnly))
    }

    @Test
    fun tiesKeepTheFirstTrack() {
        assertEquals(7L, closest("love", track(7, title = "Love A"), track(8, title = "Love B")))
    }

    @Test
    fun accentsAndCaseAreIgnored() {
        assertEquals(1L, closest("ECLAIR", track(1, title = "\u00c9clair")))
    }

    @Test
    fun aBlankQueryOrAMatchOnTheFormatAloneHighlightsNothing() {
        assertNull(closest("  ", track(1)))
        assertNull(closest("mp3", track(1, mimeType = "audio/mpeg")))
        assertNull(closest("zzz", track(1)))
    }

    @Test
    fun everyPlaceholderHintFitsTheField() {
        assertTrue(searchPlaceholderHints.all { it.length <= MAX_HINT_LENGTH })
    }

    @Test
    fun aHintIsNeverTheSameTwiceInARow() {
        var previous = pickPlaceholderHint()
        repeat(200) {
            val next = pickPlaceholderHint()
            assertNotEquals(previous, next)
            previous = next
        }
    }
}
