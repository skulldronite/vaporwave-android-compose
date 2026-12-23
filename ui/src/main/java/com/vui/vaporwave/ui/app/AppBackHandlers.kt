package com.vui.vaporwave.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.model.LibraryTab
import com.vui.vaporwave.model.MetadataSaveState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState

/**
 * The back-press rules, in one handler: [resolveBackAction] decides what back does for the current
 * state, and this carries it out. [onJumpToTracks] asks the Library to scroll back to its Tracks tab
 * (it animates through the tabs in between, so the title follows).
 *
 * State is collected here, not in the caller, so a change only re-evaluates this handler.
 */
@Composable
fun AppBackHandlers(
    navigation: NavigationState,
    metadata: MetadataEditing,
    handoff: NowPlayingHandoff,
    onJumpToTracks: () -> Unit,
) {
    val destination by navigation.currentDestination.collectAsStateWithLifecycle()
    val currentLibraryTab by navigation.currentLibraryTab.collectAsStateWithLifecycle()
    val isNowPlayingExpanded by navigation.isNowPlayingExpanded.collectAsStateWithLifecycle()
    val isSearchOpen by navigation.isSearchOpen.collectAsStateWithLifecycle()
    val libraryDetailStack by navigation.libraryDetailStack.collectAsStateWithLifecycle()
    val trackDetailsTarget by navigation.trackDetailsTarget.collectAsStateWithLifecycle()
    val metadataEditTarget by metadata.metadataEditTarget.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current

    val action =
        resolveBackAction(
            BackState(
                destination = destination,
                libraryTab = currentLibraryTab,
                isNowPlayingExpanded = isNowPlayingExpanded,
                isSearchOpen = isSearchOpen,
                hasLibraryDetail = libraryDetailStack.isNotEmpty(),
                hasTrackDetails = trackDetailsTarget != null,
                hasMetadataEditor = metadataEditTarget != null,
                returnToFrom = handoff.returnToFrom,
                searchParked = handoff.searchParked,
            ),
        )

    BackHandler(enabled = action != null) {
        performBackAction(action, navigation, metadata, handoff, onJumpToTracks) { keyboardController?.hide() }
    }
}

private fun performBackAction(
    action: BackAction?,
    navigation: NavigationState,
    metadata: MetadataEditing,
    handoff: NowPlayingHandoff,
    onJumpToTracks: () -> Unit,
    hideKeyboard: () -> Unit,
) {
    when (action) {
        BackAction.CollapseNowPlaying -> {
            navigation.setNowPlayingExpanded(false)
        }

        BackAction.CloseSearch -> {
            // Hidden explicitly here rather than left to view teardown -- otherwise the IME
            // lingers through the whole exit-slide animation instead of closing immediately.
            hideKeyboard()
            navigation.closeSearch()
        }

        // closeLibraryDetail() pops just the top of the stack, so back steps out one level at a
        // time -- e.g. from an album opened out of an artist's Albums tab, back first returns to
        // that artist (at the same tab) before a second press closes the overlay outright.
        BackAction.CloseLibraryDetail -> {
            val returnDepth = handoff.returnDetailDepth
            val sizeAfterClose = navigation.libraryDetailStack.value.size - 1
            navigation.overlays.closeLibraryDetail()
            if (returnDepth != null && sizeAfterClose <= returnDepth) {
                handoff.returnDetailDepth = null
                navigation.setNowPlayingExpanded(true)
            }
        }

        BackAction.CloseMetadataEditor -> {
            // Ignored while a save is writing, the same as the editor's Close button.
            if (metadata.metadataSaveState.value !is MetadataSaveState.Saving) metadata.closeMetadataEditor()
        }

        BackAction.CloseTrackDetails -> {
            navigation.overlays.closeTrackDetails()
            if (handoff.returnFromTrackDetails) {
                handoff.returnFromTrackDetails = false
                navigation.setNowPlayingExpanded(true)
            }
        }

        // Any Library tab other than Tracks is a peer tab, not a screen pushed on top of anything.
        BackAction.JumpToTracksTab -> {
            onJumpToTracks()
        }

        // Files / FX Studio / Settings are peers of Library: back returns to Library's Tracks tab
        // specifically (not whatever tab it was last on). Tracks itself has no action, so back
        // there falls through to the system and exits, like any top-level page.
        BackAction.GoToLibraryTracks -> {
            navigation.setDestination(AppDestination.LIBRARY)
            navigation.setCurrentLibraryTab(LibraryTab.TRACKS)
        }

        BackAction.ReturnToNowPlayingFromPage -> {
            handoff.returnToFrom = null
            navigation.setDestination(handoff.destinationBefore)
            navigation.overlays.setLibraryDetailStack(handoff.parkedDetailStack)
            handoff.parkedDetailStack = emptyList()
            handoff.unparkSearch()
            navigation.setNowPlayingExpanded(true)
        }

        null -> {}
    }
}
