package com.vui.vaporwave.ui.state

import com.vui.vaporwave.model.Playlist
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PlaylistEditsTest {
    private val a = Playlist(id = 5L, name = "Chill", trackIds = persistentListOf(1L, 2L), artworkTrackId = 2L)
    private val b = Playlist(id = 9L, name = "Gym", trackIds = persistentListOf(3L))

    @Test
    fun nextIdIsAboveEveryExistingId() {
        assertEquals(10L, listOf(a, b).nextId())
        assertEquals(1L, emptyList<Playlist>().nextId())
    }

    @Test
    fun nextIdStaysPositiveAndUnusedWhenTheLargestIdCannotBeIncremented() {
        val playlists = listOf(a.copy(id = Long.MAX_VALUE), b.copy(id = 1L))
        assertEquals(2L, playlists.nextId())
        assertEquals(1L, listOf(a.copy(id = -2L)).nextId())
    }

    @Test
    fun namedIgnoresCaseAndTheExcludedPlaylist() {
        assertEquals(a, listOf(a, b).named(" CHILL "))
        assertNull(listOf(a, b).named("chill", exceptId = 5L))
    }

    @Test
    fun removingTheArtworkTrackClearsTheArtworkChoice() {
        val result = listOf(a, b).withTrackRemoved(5L, 2L)

        assertEquals(listOf(1L), result.first().trackIds)
        assertNull(result.first().artworkTrackId)
        assertEquals(b, result.last())
    }

    @Test
    fun removingAnotherTrackKeepsTheArtworkChoice() {
        assertEquals(2L, listOf(a).withTrackRemoved(5L, 1L).single().artworkTrackId)
    }

    @Test
    fun renameRejectsBlankAndTakenNames() {
        val list = listOf(a, b)

        assertSame(list, list.withRename(5L, "   "))
        assertSame(list, list.withRename(5L, "gym"))
        assertEquals("chill", list.withRename(5L, "chill").first().name)
        assertEquals("Study", list.withRename(5L, " Study ").first().name)
    }

    @Test
    fun withoutDropsOnlyThatPlaylist() {
        assertEquals(listOf(b), listOf(a, b).without(5L))
    }
}
