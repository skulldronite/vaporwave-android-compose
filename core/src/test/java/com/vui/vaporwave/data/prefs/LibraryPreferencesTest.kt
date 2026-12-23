package com.vui.vaporwave.data.prefs

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryPreferencesTest {
    private val stored = FakePrefs()
    private val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns stored }
    private val preferences = LibraryPreferences(context)

    @Test
    fun oneBrokenPlaylistEntryDoesNotCostTheOthers() =
        runTest {
            stored
                .edit()
                .putString(
                    "playlists_json",
                    """[
                    {"id":1,"name":"Good","trackIds":[5,6]},
                    {"name":"No id","trackIds":[]},
                    {"id":3,"name":"Also good","trackIds":[]}
                ]""",
                ).apply()

            assertEquals(listOf("Good", "Also good"), preferences.loadPlaylists().map { it.name })
        }

    @Test
    fun aBrokenPlayStatKeepsTheRest() =
        runTest {
            stored
                .edit()
                .putString(
                    "play_stats_json",
                    """[{"id":1,"count":2,"last":9},{"id":2},{"id":3,"count":1,"last":4}]""",
                ).apply()

            assertEquals(setOf(1L, 3L), preferences.loadPlayStats().keys)
        }

    @Test
    fun unreadableDataIsKeptInABackupInsteadOfBeingLeftToBeOverwritten() =
        runTest {
            stored.edit().putString("playlists_json", "[{not json").apply()

            assertEquals(emptyList<Any>(), preferences.loadPlaylists())
            assertEquals("[{not json", stored.getString("playlists_json_unreadable", null))
            assertNull(stored.getString("playlists_json", null))
        }

    @Test
    fun savedPlaylistsComeBackUnchanged() =
        runTest {
            val playlist =
                com.vui.vaporwave.model.Playlist(
                    id = 7L,
                    name = "Road trip",
                    trackIds = persistentListOf(1L, 2L),
                    artworkTrackId = 2L,
                )
            preferences.savePlaylists(listOf(playlist))

            assertEquals(listOf(playlist), preferences.loadPlaylists())
        }
}
