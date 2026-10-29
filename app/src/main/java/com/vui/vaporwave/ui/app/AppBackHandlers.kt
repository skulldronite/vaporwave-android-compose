package com.vui.vaporwave.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.AppDestination
import com.vui.vaporwave.ui.LibraryTab
import com.vui.vaporwave.ui.MusicViewModel

/**
 * Every back-press rule in one place, registered in priority order (later handlers win while
 * their [BackHandler.enabled] holds): Now Playing, then search, then a library detail overlay,
 * then Track Details / the metadata editor, then the peer-page rules. [onJumpToTracks] asks the
 * Library to scroll back to its Tracks tab.
 *
 * State is collected here, not in the caller, so a change only re-evaluates these handlers.
 */
@Composable
fun AppBackHandlers(
    viewModel: MusicViewModel,
    handoff: NowPlayingHandoff,
    onJumpToTracks: () -> Unit
) {
    val destination by viewModel.navigation.currentDestination.collectAsStateWithLifecycle()
    val currentLibraryTab by viewModel.navigation.currentLibraryTab.collectAsStateWithLifecycle()
    val isNowPlayingExpanded by viewModel.navigation.isNowPlayingExpanded.collectAsStateWithLifecycle()
    val isSearchOpen by viewModel.navigation.isSearchOpen.collectAsStateWithLifecycle()
    val libraryDetailStack by viewModel.navigation.libraryDetailStack.collectAsStateWithLifecycle()
    val trackDetailsTarget by viewModel.navigation.trackDetailsTarget.collectAsStateWithLifecycle()
    val metadataEditTarget by viewModel.metadata.metadataEditTarget.collectAsStateWithLifecycle()
    val searchKeyboardController = LocalSoftwareKeyboardController.current

    BackHandler(enabled = isNowPlayingExpanded) {
        viewModel.navigation.setNowPlayingExpanded(false)
    }

    // Search closes before Now Playing does, so back never has to be pressed twice to
    // dismiss whichever is on top.
    BackHandler(enabled = isSearchOpen && !isNowPlayingExpanded) {
        // Hidden explicitly here rather than left to view teardown -- otherwise the IME
        // lingers through the whole exit-slide animation instead of closing immediately.
        searchKeyboardController?.hide()
        viewModel.navigation.closeSearch()
    }

    // Same priority chain for a library detail overlay (album/artist/playlist/spotlight):
    // it closes before Now Playing or search, since it can only ever be underneath them.
    // closeLibraryDetail() pops just the top of the stack, so back steps out one level at a
    // time -- e.g. from an album opened out of an artist's Albums tab, back first returns to
    // that artist (at the same tab) before a second press closes the overlay outright.
    // Also gated on trackDetailsTarget/metadataEditTarget being closed, since both of those
    // render on top of this overlay -- without the guard, back would skip straight past them
    // to the library detail beneath instead of closing the one actually on screen.
    BackHandler(
        // Not gated on search being closed: an album/artist/genre page opened from Now Playing
        // while search was open sits *above* it, so back has to close that page first.
        enabled = libraryDetailStack.isNotEmpty() && !isNowPlayingExpanded &&
            trackDetailsTarget == null && metadataEditTarget == null
    ) {
        val returnDepth = handoff.returnDetailDepth
        val sizeAfterClose = libraryDetailStack.size - 1
        viewModel.navigation.closeLibraryDetail()
        if (returnDepth != null && sizeAfterClose <= returnDepth) {
            handoff.returnDetailDepth = null
            viewModel.navigation.setNowPlayingExpanded(true)
        }
    }

    // Track Details and the Metadata Editor both draw on top of the library detail overlay
    // (and everything below it), so they need their own back handling -- without these, back
    // had no registered callback for them at all and fell through to the system default,
    // which finishes the Activity instead of closing the overlay.
    BackHandler(enabled = metadataEditTarget != null && !isNowPlayingExpanded) {
        viewModel.metadata.closeMetadataEditor()
    }
    BackHandler(enabled = trackDetailsTarget != null && metadataEditTarget == null && !isNowPlayingExpanded) {
        viewModel.navigation.closeTrackDetails()
        if (handoff.returnFromTrackDetails) {
            handoff.returnFromTrackDetails = false
            viewModel.navigation.setNowPlayingExpanded(true)
        }
    }

    // Any Library tab other than Tracks is a peer tab, not a screen pushed on top of
    // anything -- back here jumps to Tracks instead of falling through to the system
    // default and exiting the app. Only fires once every overlay above is closed, same
    // gating as the handlers above. Asks the Library to scroll rather than calling
    // viewModel.navigation.setCurrentLibraryTab directly -- LibraryScreen stays mounted across this (it
    // isn't a destination switch), so the title needs to slide through each tab in between
    // as the pager actually animates there, not jump straight to "Tracks" the instant this
    // fires while the visible page is still wherever it started.
    BackHandler(
        enabled = destination == AppDestination.LIBRARY && currentLibraryTab != LibraryTab.TRACKS &&
            !isSearchOpen && !isNowPlayingExpanded && libraryDetailStack.isEmpty() &&
            trackDetailsTarget == null && metadataEditTarget == null
    ) {
        onJumpToTracks()
    }

    // Files/FX Studio/Settings are peers of Library, not screens pushed on top of it -- back
    // from any of them returns to Library's Tracks tab specifically (not just whatever tab
    // Library was last showing), rather than falling through and exiting the app. Tracks
    // itself is deliberately left with no handler at all here: back on Tracks has nothing
    // left to do but fall through to the system default and exit, same as landing on any
    // top-level page in a normal Android app.
    BackHandler(
        enabled = destination != AppDestination.LIBRARY &&
            !isSearchOpen && !isNowPlayingExpanded && libraryDetailStack.isEmpty() &&
            trackDetailsTarget == null && metadataEditTarget == null
    ) {
        viewModel.navigation.setDestination(AppDestination.LIBRARY)
        viewModel.navigation.setCurrentLibraryTab(LibraryTab.TRACKS)
    }

    // Registered after the generic peer-page handler above so it wins while it applies.
    BackHandler(
        enabled = handoff.returnToFrom != null && destination == handoff.returnToFrom &&
            (!isSearchOpen || handoff.searchParked) && !isNowPlayingExpanded && libraryDetailStack.isEmpty() &&
            trackDetailsTarget == null && metadataEditTarget == null
    ) {
        handoff.returnToFrom = null
        viewModel.navigation.setDestination(handoff.destinationBefore)
        viewModel.navigation.setLibraryDetailStack(handoff.parkedDetailStack)
        handoff.parkedDetailStack = emptyList()
        handoff.unparkSearch()
        viewModel.navigation.setNowPlayingExpanded(true)
    }
}
