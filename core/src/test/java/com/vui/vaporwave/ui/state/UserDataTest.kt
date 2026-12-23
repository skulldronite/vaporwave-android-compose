package com.vui.vaporwave.ui.state

import android.net.Uri
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.track
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UserDataTest {
    private val repository = mockk<MusicRepository>(relaxed = true)
    private val scope = CoroutineScope(UnconfinedTestDispatcher())
    private lateinit var userData: UserData

    @Before
    fun setUp() {
        coEvery { repository.library.loadFavouriteIds() } returns emptySet()
        coEvery { repository.library.loadPlaylists() } returns emptyList()
        coEvery { repository.library.loadPlayStats() } returns emptyMap()
        coEvery { repository.library.loadRecentlyOpenedFiles() } returns emptyList()
        userData = UserData(scope, repository)
        runBlocking { userData.loadPersisted() }
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private suspend fun loadPlaylists(vararg playlists: Playlist) {
        coEvery { repository.library.loadPlaylists() } returns playlists.toList()
        userData.loadPersisted()
    }

    @Test
    fun toggleFavouriteAddsThenRemovesAndPersists() {
        userData.toggleFavourite(7L)
        assertEquals(setOf(7L), userData.favouriteTrackIds.value)
        coVerify { repository.library.saveFavouriteIds(setOf(7L)) }

        userData.toggleFavourite(7L)
        assertTrue(userData.favouriteTrackIds.value.isEmpty())
    }

    @Test
    fun recordPlayCountsEachPlay() {
        userData.recordPlay(3L)
        userData.recordPlay(3L)
        userData.recordPlay(4L)

        assertEquals(
            2,
            userData.playStats.value
                .getValue(3L)
                .playCount,
        )
        assertEquals(
            1,
            userData.playStats.value
                .getValue(4L)
                .playCount,
        )
    }

    @Test
    fun createPlaylistAddsThePendingTrackAndClosesThePicker() {
        userData.openPlaylistPicker(track(1L))
        userData.playlistActions.createPlaylistAndAddTrack("  Road trip ")

        val created = userData.playlists.value.single()
        assertEquals("Road trip", created.name)
        assertEquals(listOf(1L), created.trackIds)
        assertNull(userData.playlistPickerTarget.value)
    }

    @Test
    fun blankPlaylistNameFallsBackToNewPlaylist() {
        userData.openPlaylistPicker(track(1L))
        userData.playlistActions.createPlaylistAndAddTrack("   ")

        assertEquals(
            "New Playlist",
            userData.playlists.value
                .single()
                .name,
        )
    }

    @Test
    fun duplicatePlaylistNameAddsToTheExistingOneIgnoringCase() =
        runTest {
            loadPlaylists(Playlist(id = 10L, name = "Chill", trackIds = persistentListOf(1L)))
            userData.openPlaylistPicker(track(2L))
            userData.playlistActions.createPlaylistAndAddTrack("CHILL")

            val only = userData.playlists.value.single()
            assertEquals(10L, only.id)
            assertEquals(listOf(1L, 2L), only.trackIds)
        }

    @Test
    fun createPlaylistWithoutAPendingTrackDoesNothing() {
        userData.playlistActions.createPlaylistAndAddTrack("Orphan")

        assertTrue(userData.playlists.value.isEmpty())
    }

    @Test
    fun addTrackToPlaylistNeverDuplicatesATrack() =
        runTest {
            loadPlaylists(Playlist(id = 10L, name = "Chill", trackIds = persistentListOf(1L)))
            userData.openPlaylistPicker(track(1L))
            userData.playlistActions.addTrackToPlaylist(10L)

            assertEquals(
                listOf(1L),
                userData.playlists.value
                    .single()
                    .trackIds,
            )
            assertNull(userData.playlistPickerTarget.value)
        }

    @Test
    fun setPlaylistArtworkOnlyTouchesThatPlaylist() =
        runTest {
            loadPlaylists(Playlist(id = 10L, name = "A"), Playlist(id = 11L, name = "B"))
            userData.openArtworkPicker(10L)
            userData.playlistActions.setPlaylistArtwork(10L, trackId = 5L)

            assertEquals(
                5L,
                userData.playlists.value
                    .first { it.id == 10L }
                    .artworkTrackId,
            )
            assertNull(
                userData.playlists.value
                    .first { it.id == 11L }
                    .artworkTrackId,
            )
            assertNull(userData.artworkPickerPlaylistId.value)
        }

    @Test
    fun playlistIdsNeverCollide() {
        userData.openPlaylistPicker(track(1L))
        userData.playlistActions.createPlaylistAndAddTrack("One")
        userData.openPlaylistPicker(track(2L))
        userData.playlistActions.createPlaylistAndAddTrack("Two")

        assertEquals(
            2,
            userData.playlists.value
                .map { it.id }
                .distinct()
                .size,
        )
    }

    @Test
    fun renameAndDeleteTouchOnlyThatPlaylist() =
        runTest {
            loadPlaylists(Playlist(id = 10L, name = "A"), Playlist(id = 11L, name = "B"))
            userData.playlistActions.renamePlaylist(10L, "  Road trip ")
            userData.playlistActions.deletePlaylist(11L)

            assertEquals(listOf("Road trip"), userData.playlists.value.map { it.name })
            coVerify { repository.library.savePlaylists(match { it.size == 1 }) }
        }

    @Test
    fun removeTrackFromPlaylistKeepsTheOthers() =
        runTest {
            loadPlaylists(Playlist(id = 10L, name = "A", trackIds = persistentListOf(1L, 2L, 3L)))
            userData.playlistActions.removeTrackFromPlaylist(10L, 2L)

            assertEquals(
                listOf(1L, 3L),
                userData.playlists.value
                    .single()
                    .trackIds,
            )
        }

    @Test
    fun deletingThePlaylistBeingPickedForArtworkClosesThePicker() =
        runTest {
            loadPlaylists(Playlist(id = 10L, name = "A"))
            userData.openArtworkPicker(10L)
            userData.playlistActions.deletePlaylist(10L)

            assertNull(userData.artworkPickerPlaylistId.value)
        }

    @Test
    fun savesLandInTheOrderTheyWereRequested() =
        runTest {
            val saved = mutableListOf<Set<Long>>()
            coEvery { repository.library.saveFavouriteIds(any()) } coAnswers {
                val ids = firstArg<Set<Long>>()
                if (ids.size == 1) delay(100)
                saved += ids
            }
            val data = UserData(this, repository)
            data.loadPersisted()

            data.toggleFavourite(1L)
            data.toggleFavourite(2L)
            advanceUntilIdle()

            assertEquals(listOf(setOf(1L), setOf(1L, 2L)), saved)
        }

    @Test
    fun aChangeBeforeTheLoadFinishesIsAppliedOnTopOfWhatWasStored() =
        runTest {
            coEvery { repository.library.loadFavouriteIds() } coAnswers {
                delay(50)
                setOf(1L)
            }
            val saved = mutableListOf<Set<Long>>()
            coEvery { repository.library.saveFavouriteIds(any()) } coAnswers { saved += firstArg<Set<Long>>() }
            val data = UserData(this, repository)
            launch { data.loadPersisted() }

            data.toggleFavourite(2L)
            advanceUntilIdle()

            assertEquals(setOf(1L, 2L), data.favouriteTrackIds.value)
            // Never the half-empty set that would have replaced what was stored.
            assertEquals(listOf(setOf(1L, 2L)), saved)
        }

    @Test
    fun filesLeavingTheRecentListAreReportedSoTheirAccessCanBeGivenBack() {
        val dropped = mutableListOf<Uri>()
        val tracking = UserData(scope, repository) { dropped += it }
        runBlocking { tracking.loadPersisted() }

        val uris = (0..20).map { mockk<Uri>(name = "uri$it") }
        uris.forEach { tracking.recordRecentlyOpenedFile(it, "t", null, 1L) }
        assertEquals(listOf(uris.first()), dropped)

        tracking.recordRecentlyOpenedFile(uris.last(), "t", null, 1L)
        assertEquals(listOf(uris.first()), dropped)

        tracking.removeRecentlyOpenedFile(uris[5])
        assertEquals(listOf(uris.first(), uris[5]), dropped)
    }
}
