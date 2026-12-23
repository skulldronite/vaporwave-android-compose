package com.vui.vaporwave.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.ui.state.NavigationState

/**
 * Bookkeeping for "hand-offs" from Now Playing to another page (FX Studio, Settings, an album or
 * artist page, Track Details), so that back returns to Now Playing -- and to the page that was
 * underneath it -- instead of going to the Library's Tracks tab like a normal peer-page back.
 * Every field is cleared as soon as the user ends up anywhere else, so each can only ever apply
 * to that one hand-off.
 */
@Stable
class NowPlayingHandoff {
    /** The full page Now Playing handed off to (FX Studio / Settings), if back should return there. */
    var returnToFrom by mutableStateOf<AppDestination?>(null)

    /** The destination that was showing before a full-page hand-off. */
    var destinationBefore by mutableStateOf(AppDestination.LIBRARY)

    /** Album/Artist/Genre: the library-detail stack depth when Now Playing handed off. */
    var returnDetailDepth by mutableStateOf<Int?>(null)

    /** Track Details: back out of it returns to Now Playing. */
    var returnFromTrackDetails by mutableStateOf(false)

    /**
     * Search stays open (query and all) while FX Studio / Settings are shown from Now Playing, but
     * hidden -- otherwise those pages would appear underneath its full-screen card.
     */
    var searchParked by mutableStateOf(false)

    /**
     * Bringing the parked search back re-creates its card, which would normally grab focus (and
     * raise the keyboard) the way a freshly opened search does -- not wanted on the way back.
     */
    var searchSkipAutoFocus by mutableStateOf(false)

    /**
     * FX Studio / Settings opened from Now Playing while an album/artist/playlist page is open
     * would otherwise appear *underneath* that page's full-screen overlay. The stack is parked
     * here while they're shown and put back when going back to Now Playing.
     */
    var parkedDetailStack by mutableStateOf<List<LibraryDetail>>(emptyList())

    fun unparkSearch() {
        if (searchParked) {
            searchSkipAutoFocus = true
            searchParked = false
        }
    }

    /** Once Now Playing is open again (by any route) none of those hand-offs is pending. */
    fun clearPendingReturns() {
        returnToFrom = null
        returnDetailDepth = null
        returnFromTrackDetails = false
        parkedDetailStack = emptyList()
    }

    /** Now Playing -> FX Studio / Settings. */
    fun openFullPage(
        navigation: NavigationState,
        target: AppDestination,
    ) {
        destinationBefore = navigation.currentDestination.value
        returnToFrom = target
        if (navigation.isSearchOpen.value) searchParked = true
        parkedDetailStack = navigation.libraryDetailStack.value
        navigation.overlays.setLibraryDetailStack(emptyList())
        navigation.overlays.closeTrackDetails()
        navigation.setNowPlayingExpanded(false)
        navigation.setDestination(target)
    }

    /** Now Playing -> album / artist / genre page; back returns here. */
    fun openDetail(
        navigation: NavigationState,
        detail: LibraryDetail,
    ) {
        returnDetailDepth = navigation.libraryDetailStack.value.size
        navigation.setNowPlayingExpanded(false)
        navigation.overlays.openLibraryDetail(detail)
    }

    /** Now Playing -> Track Details; back returns here. */
    fun openTrackDetails(
        navigation: NavigationState,
        track: AudioTrack,
    ) {
        returnFromTrackDetails = true
        navigation.setNowPlayingExpanded(false)
        navigation.overlays.openTrackDetails(track)
    }
}

@Composable
fun HandoffEffects(
    navigation: NavigationState,
    handoff: NowPlayingHandoff,
) {
    val destination by navigation.currentDestination.collectAsStateWithLifecycle()
    val isSearchOpen by navigation.isSearchOpen.collectAsStateWithLifecycle()
    val isNowPlayingExpanded by navigation.isNowPlayingExpanded.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(isSearchOpen) { if (!isSearchOpen) handoff.searchSkipAutoFocus = false }
    LaunchedEffect(isNowPlayingExpanded) {
        if (isNowPlayingExpanded) {
            // Opening Now Playing from search (e.g. right after tapping a recent search) would
            // otherwise leave the keyboard up over it.
            keyboardController?.hide()
            focusManager.clearFocus()
            handoff.clearPendingReturns()
        }
    }
    LaunchedEffect(destination) {
        if (handoff.returnToFrom != null && destination != handoff.returnToFrom) {
            handoff.returnToFrom = null
            // Nothing will go back to the album page that was parked for it.
            handoff.parkedDetailStack = emptyList()
        }
        // Search can only have been opened from the Library, so being back there ends the parking.
        if (destination == AppDestination.LIBRARY) handoff.unparkSearch()
    }
}
