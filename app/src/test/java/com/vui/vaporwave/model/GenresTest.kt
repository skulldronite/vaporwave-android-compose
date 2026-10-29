package com.vui.vaporwave.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenresTest {

    @Test
    fun parseGenres_blankAndUnknownTagsBecomeUnknown() {
        assertEquals(listOf(UNKNOWN_GENRE), parseGenres(null))
        assertEquals(listOf(UNKNOWN_GENRE), parseGenres("  "))
        assertEquals(listOf(UNKNOWN_GENRE), parseGenres("Unknown"))
        assertEquals(listOf(UNKNOWN_GENRE), parseGenres("<unknown>"))
        assertEquals(listOf(UNKNOWN_GENRE), parseGenres("unknown; <UNKNOWN>"))
    }

    @Test
    fun parseGenres_singleGenreIsKeptAsIs() {
        assertEquals(listOf("Rock"), parseGenres(" Rock "))
    }

    @Test
    fun parseGenres_multipleGenresYieldEachPartPlusTheCombinedTag() {
        assertEquals(listOf("Rock", "Metal", "Rock; Metal"), parseGenres("Rock; Metal"))
        assertEquals(listOf("Rock", "Metal", "Rock; Metal"), parseGenres("Rock\u0000Metal"))
    }

    @Test
    fun parseGenres_slashIsNotASeparator() {
        assertEquals(listOf("R&B/Soul"), parseGenres("R&B/Soul"))
    }

    @Test
    fun parseGenres_dropsDuplicatesIgnoringCase() {
        val genres = parseGenres("Rock; rock")
        assertEquals(1, genres.count { it.equals("rock", ignoreCase = true) })
    }

    @Test
    fun isInGenre_matchesIgnoringCase() {
        val rock = track(1, genres = listOf("Rock"))
        assertTrue(rock.isInGenre("rock"))
        assertFalse(rock.isInGenre("Jazz"))
    }

    @Test
    fun buildGenreSummaries_groupsCaseInsensitivelyUsingMostCommonSpelling() {
        val tracks = listOf(
            track(1, genres = listOf("rock"), dateAddedMs = 3),
            track(2, genres = listOf("Rock"), dateAddedMs = 9),
            track(3, genres = listOf("Rock"), dateAddedMs = 1),
            track(4, genres = listOf("Jazz"))
        )
        val summaries = buildGenreSummaries(tracks, emptyMap())
        assertEquals(listOf("Jazz", "Rock"), summaries.map { it.name })
        val rock = summaries.last()
        assertEquals(3, rock.trackCount)
        assertEquals(9L, rock.latestDateAddedMs)
    }
}
