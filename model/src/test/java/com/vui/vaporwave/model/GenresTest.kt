package com.vui.vaporwave.model

import android.net.Uri
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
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
        val tracks =
            listOf(
                track(1, genres = listOf("rock"), dateAddedMs = 3),
                track(2, genres = listOf("Rock"), dateAddedMs = 9),
                track(3, genres = listOf("Rock"), dateAddedMs = 1),
                track(4, genres = listOf("Jazz")),
            )
        val summaries = buildGenreSummaries(tracks, emptyMap())
        assertEquals(listOf("Jazz", "Rock"), summaries.map { it.name })
        val rock = summaries.last()
        assertEquals(3, rock.trackCount)
        assertEquals(9L, rock.latestDateAddedMs)
    }

    @Test
    fun parseGenres_treatsANullCharacterAsASeparatorAndNullAsUnknown() {
        assertEquals(listOf("Rock", "Metal", "Rock; Metal"), parseGenres("Rock\u0000Metal"))
        assertEquals(listOf(UNKNOWN_GENRE), parseGenres(null))
    }

    private fun withArt(
        id: Long,
        art: Uri,
    ) = track(id, genres = listOf("Jazz")).copy(artworkUri = art)

    @Test
    fun buildGenreSummaries_theMostPlayedTracksCoverWins() {
        val art = mapOf(1L to mockk<Uri>(name = "art1"), 2L to mockk<Uri>(name = "art2"))
        val tracks = art.map { (id, uri) -> withArt(id, uri) }
        val stats = mapOf(2L to PlayStat(trackId = 2, playCount = 3, lastPlayedAt = 1))

        assertSame(art.getValue(2L), buildGenreSummaries(tracks, stats).single().artworkUri)
    }

    @Test
    fun buildGenreSummaries_theUnplayedCoverDoesNotDependOnLibraryOrderOrOtherTracks() {
        val tracks = (1L..6L).map { withArt(it, mockk<Uri>(name = "art$it")) }
        val first = buildGenreSummaries(tracks, emptyMap()).single().artworkUri

        assertSame(first, buildGenreSummaries(tracks.reversed(), emptyMap()).single().artworkUri)
        assertSame(
            first,
            buildGenreSummaries(tracks + track(99, genres = listOf("Jazz")), emptyMap()).single().artworkUri,
        )
    }

    @Test
    fun isInGenre_usesTheSameKeyAsGrouping() {
        assertTrue(track(1, genres = listOf("R&B/Soul")).isInGenre("r&b/SOUL"))
    }
}
