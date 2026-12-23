package com.vui.vaporwave.ui.state

import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.prefs.LibraryPreferences
import com.vui.vaporwave.data.prefs.ThemePreferences
import com.vui.vaporwave.model.LibraryDetail
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NavigationStateTest {
    private val theme = mockk<ThemePreferences>(relaxed = true)
    private val library = mockk<LibraryPreferences>(relaxed = true)
    private val repository =
        mockk<MusicRepository> {
            every { this@mockk.theme } returns this@NavigationStateTest.theme
            every { this@mockk.library } returns this@NavigationStateTest.library
        }
    private val scope = CoroutineScope(UnconfinedTestDispatcher())
    private lateinit var navigation: NavigationState

    @Before
    fun setUp() {
        navigation = NavigationState(scope, repository)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun search(query: String) {
        navigation.openSearch()
        navigation.setSearchQuery(query)
        navigation.closeSearch()
    }

    @Test
    fun closeSearchClearsQueryAndClosesCard() {
        navigation.openSearch()
        navigation.setSearchQuery("daft")
        navigation.closeSearch()

        assertFalse(navigation.isSearchOpen.value)
        assertEquals("", navigation.searchQuery.value)
    }

    @Test
    fun closeSearchCommitsTrimmedQueryMostRecentFirst() {
        search("  first ")
        search("second")

        assertEquals(listOf("second", "first"), navigation.searchHistory.value)
    }

    @Test
    fun blankQueryIsNotCommittedToHistory() {
        search("   ")

        assertTrue(navigation.searchHistory.value.isEmpty())
    }

    @Test
    fun repeatedSearchIgnoresCaseAndBumpsToTop() {
        search("Daft Punk")
        search("Justice")
        search("daft punk")

        assertEquals(listOf("daft punk", "Justice"), navigation.searchHistory.value)
    }

    @Test
    fun historyIsCappedAtTwentyEntries() {
        repeat(25) { search("query $it") }

        assertEquals(20, navigation.searchHistory.value.size)
        assertEquals("query 24", navigation.searchHistory.value.first())
    }

    @Test
    fun removeAndClearUpdateHistoryAndPersistIt() {
        search("a")
        search("b")
        navigation.removeSearchHistoryEntry("a")
        assertEquals(listOf("b"), navigation.searchHistory.value)

        navigation.clearSearchHistory()
        assertTrue(navigation.searchHistory.value.isEmpty())
        coVerify { library.saveSearchHistory(emptyList()) }
    }

    @Test
    fun openSearchBumpsTheSequenceEveryTime() {
        navigation.openSearch()
        navigation.openSearch()

        assertEquals(2, navigation.searchOpenSequence.value)
    }

    @Test
    fun detailStackPushesAndPopsOneAtATime() {
        val artist = LibraryDetail.Artist("Artist")
        val album = LibraryDetail.Album("Album")
        navigation.overlays.openLibraryDetail(artist)
        navigation.overlays.openLibraryDetail(album)
        assertEquals(listOf(artist, album), navigation.libraryDetailStack.value)

        navigation.overlays.closeLibraryDetail()
        assertEquals(listOf(artist), navigation.libraryDetailStack.value)

        navigation.overlays.closeLibraryDetail()
        navigation.overlays.closeLibraryDetail()
        assertTrue(navigation.libraryDetailStack.value.isEmpty())
    }

    @Test
    fun setLibraryDetailStackReplacesTheWholeStack() {
        navigation.overlays.openLibraryDetail(LibraryDetail.Genre("Rock"))
        val restored = listOf(LibraryDetail.Artist("A"), LibraryDetail.Album("B"))
        navigation.overlays.setLibraryDetailStack(restored)

        assertEquals(restored, navigation.libraryDetailStack.value)
    }

    @Test
    fun swipeHintShowsUntilSeenAndIsSavedOnlyOnce() =
        runTest {
            coEvery { theme.hasSeenSwipeHint() } returns false
            navigation.loadPersisted()
            assertTrue(navigation.showSwipeHint.value)

            navigation.dismissSwipeHint()
            navigation.dismissSwipeHint()

            assertFalse(navigation.showSwipeHint.value)
            coVerify(exactly = 1) { theme.setSeenSwipeHint() }
        }

    @Test
    fun swipeHintStaysHiddenWhenAlreadySeen() =
        runTest {
            coEvery { theme.hasSeenSwipeHint() } returns true
            navigation.loadPersisted()

            assertFalse(navigation.showSwipeHint.value)
        }
}
