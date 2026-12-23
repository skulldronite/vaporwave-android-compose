package com.vui.vaporwave.ui.app

import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.model.LibraryTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackActionsTest {
    private fun state(
        destination: AppDestination = AppDestination.LIBRARY,
        libraryTab: LibraryTab = LibraryTab.TRACKS,
        nowPlaying: Boolean = false,
        search: Boolean = false,
        libraryDetail: Boolean = false,
        trackDetails: Boolean = false,
        metadataEditor: Boolean = false,
        returnToFrom: AppDestination? = null,
        searchParked: Boolean = false,
    ) = BackState(
        destination,
        libraryTab,
        nowPlaying,
        search,
        libraryDetail,
        trackDetails,
        metadataEditor,
        returnToFrom,
        searchParked,
    )

    @Test
    fun onTheTracksTabWithNothingOpenBackIsLeftToTheSystem() {
        assertNull(resolveBackAction(state()))
    }

    @Test
    fun nowPlayingIsClosedBeforeAnythingUnderIt() {
        assertEquals(
            BackAction.CollapseNowPlaying,
            resolveBackAction(state(nowPlaying = true, search = true, libraryDetail = true)),
        )
    }

    @Test
    fun searchIsClosedBeforeTheLibraryPageUnderIt() {
        assertEquals(BackAction.CloseSearch, resolveBackAction(state(search = true, libraryTab = LibraryTab.ALBUMS)))
    }

    @Test
    fun aPageOpenedOverSearchIsClosedBeforeSearch() {
        assertEquals(BackAction.CloseLibraryDetail, resolveBackAction(state(search = true, libraryDetail = true)))
    }

    @Test
    fun trackDetailsAndTheEditorSitAboveTheLibraryPage() {
        assertEquals(BackAction.CloseTrackDetails, resolveBackAction(state(libraryDetail = true, trackDetails = true)))
        assertEquals(
            BackAction.CloseMetadataEditor,
            resolveBackAction(state(libraryDetail = true, trackDetails = true, metadataEditor = true)),
        )
    }

    @Test
    fun otherLibraryTabsGoBackToTracks() {
        assertEquals(BackAction.JumpToTracksTab, resolveBackAction(state(libraryTab = LibraryTab.ARTISTS)))
    }

    @Test
    fun peerPagesGoBackToTheLibrary() {
        assertEquals(BackAction.GoToLibraryTracks, resolveBackAction(state(destination = AppDestination.FILES)))
        assertEquals(BackAction.GoToLibraryTracks, resolveBackAction(state(destination = AppDestination.SETTINGS)))
    }

    @Test
    fun aPageOpenedFromNowPlayingGoesBackToNowPlaying() {
        val fromNowPlaying = state(destination = AppDestination.EFFECTS, returnToFrom = AppDestination.EFFECTS)
        assertEquals(BackAction.ReturnToNowPlayingFromPage, resolveBackAction(fromNowPlaying))
    }

    @Test
    fun searchKeptOpenUnderThatPageOnlyAllowsTheReturnWhenParked() {
        val open = state(destination = AppDestination.EFFECTS, returnToFrom = AppDestination.EFFECTS, search = true)
        assertEquals(BackAction.CloseSearch, resolveBackAction(open))
        assertEquals(BackAction.ReturnToNowPlayingFromPage, resolveBackAction(open.copy(searchParked = true)))
    }

    @Test
    fun theReturnOnlyAppliesWhileThatPageIsOnScreen() {
        val elsewhere = state(destination = AppDestination.LIBRARY, returnToFrom = AppDestination.EFFECTS)
        assertNull(resolveBackAction(elsewhere))
    }

    @Test
    fun trackDetailsAndTheEditorUnderNowPlayingWaitUntilItIsCollapsed() {
        assertEquals(
            BackAction.CollapseNowPlaying,
            resolveBackAction(state(nowPlaying = true, libraryDetail = true, trackDetails = true)),
        )
        assertEquals(
            BackAction.CollapseNowPlaying,
            resolveBackAction(state(nowPlaying = true, trackDetails = true, metadataEditor = true)),
        )
    }

    @Test
    fun searchOpenOverAPeerPageIsClosedBeforeLeavingThePage() {
        assertEquals(
            BackAction.CloseSearch,
            resolveBackAction(state(destination = AppDestination.FILES, search = true)),
        )
    }

    @Test
    fun aLibraryPageUnderNowPlayingIsNotClosedFirst() {
        assertEquals(BackAction.CollapseNowPlaying, resolveBackAction(state(nowPlaying = true, libraryDetail = true)))
    }
}
